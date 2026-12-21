package dev.modvoxel.network.server;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.action.BreakResult;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.ChunkCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.WireBlockState;

import java.util.List;
import java.util.function.Supplier;

/**
 * 刻-线程拥有的权威方块编辑处理：序列重复数据删除、到达/边界/状态验证、通过引擎 {@link BlockActions} 中断/放置执行、库存同步和方块-更改广播。
 */
final class BlockEditService {

    private final DedicatedServer server;
    private boolean suppressBlockEventBroadcast;

    BlockEditService(DedicatedServer server) {
        this.server = server;
    }

    boolean isBroadcastSuppressed() {
        return suppressBlockEventBroadcast;
    }

    private <T> T withBroadcastSuppressed(Supplier<T> action) {
        boolean previous = suppressBlockEventBroadcast;
        suppressBlockEventBroadcast = true;
        try {
            return action.get();
        } finally {
            suppressBlockEventBroadcast = previous;
        }
    }

    void handleEdit(ClientSession session, Packet.BlockEditRequest request) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        World world = current.world();
        long sequenceId = request.sequenceId();
        boolean duplicate = !session.recentEditSequences.add(sequenceId);
        if (duplicate) {
            rejectEdit(session, sequenceId, "Duplicate sequence id",
                    ServerGeometry.loadedStateOrNull(world, request.target()));
            return;
        }
        if (session.recentEditSequences.size() > Protocol.MAX_RECENT_EDIT_SEQUENCES) {
            java.util.Iterator<Long> iterator = session.recentEditSequences.iterator();
            if (iterator.hasNext()) {
                iterator.next();
                iterator.remove();
            }
        }
        BlockPos target = request.target();
        if (session.dead) {
            rejectEdit(session, sequenceId, "Player is dead",
                    ServerGeometry.loadedStateOrNull(world, target));
            return;
        }
        if (!ServerGeometry.withinCoordinates(target) || !world.containsY(target.y())) {
            rejectEdit(session, sequenceId, "Target is outside world bounds", null);
            return;
        }
        if (!ServerGeometry.withinReach(session, target)) {
            rejectEdit(session, sequenceId, "Target is out of reach",
                    ServerGeometry.loadedStateOrNull(world, target));
            return;
        }
        BlockState currentState = world.getBlockState(target);
        if (request.expectedState() != null) {
            BlockState expected;
            try {
                expected = ChunkCodec.resolve(
                        world.registries().registry(Registries.BLOCK), request.expectedState());
            } catch (ProtocolException failure) {
                server.playerService.protocolViolation(session,
                        "Invalid expected block state: " + failure.getMessage());
                return;
            }
            if (!expected.equals(currentState)) {
                rejectEdit(session, sequenceId, "Expected block state does not match", currentState);
                return;
            }
        }
        switch (request.action()) {
            case BREAK -> handleBreakEdit(session, request, world, target, currentState);
            case PLACE -> handlePlaceEdit(session, request, world, target, currentState);
        }
    }

    private void handleBreakEdit(
            ClientSession session,
            Packet.BlockEditRequest request,
            World world,
            BlockPos target,
            BlockState current) {
        long sequenceId = request.sequenceId();
        if (!current.block().settings().breakable()) {
            rejectEdit(session, sequenceId, "Block is not breakable", current);
            return;
        }
        List<ItemStack> before = session.inventory.snapshot();
        BreakResult result;
        try {
            result = withBroadcastSuppressed(() -> BlockActions.breakBlock(
                    world, world.events(), session.inventory, request.hotbarSlot(), target));
        } catch (RuntimeException failure) {
            server.log("Block break failed for " + DedicatedServer.remoteName(session) + ": " + failure);
            rejectEdit(session, sequenceId, "Block break failed",
                    world.getLoadedBlockState(target).orElse(current));
            return;
        }
        if (!result.broken()) {
            rejectEdit(session, sequenceId, "Block break was canceled",
                    world.getLoadedBlockState(target).orElse(current));
            return;
        }
        server.containers.closeAt(target, "Block broken");
        if (!result.overflow().isEmpty()) {
            Registry<EntityType> entityTypes = world.registries().registry(Registries.ENTITY_TYPE);
            EntityType itemType = entityTypes.locations().stream()
                    .filter(id -> "item".equals(id.path()))
                    .findFirst()
                    .flatMap(entityTypes::get)
                    .orElse(null);
            if (itemType != null) {
                ItemDrops.spawnAll(world, itemType, target.center(), result.overflow(),
                        ItemDrops.DEFAULT_PICKUP_DELAY_TICKS);
            } else {
                server.log("No item entity type registered for overflow drops at " + target);
            }
        }
        BlockState newState = world.getBlockState(target);
        server.playerService.broadcastBlockChange(target, newState);
        server.playerService.syncInventoryAfterEdit(session, before);
        session.sendPacket(new Packet.BlockEditResult(sequenceId, true, "", null));
    }

    private void handlePlaceEdit(
            ClientSession session,
            Packet.BlockEditRequest request,
            World world,
            BlockPos placement,
            BlockState current) {
        long sequenceId = request.sequenceId();
        Direction direction = Direction.values()[request.face()];
        BlockPos clicked = placement.offset(direction.opposite());
        if (!ServerGeometry.withinCoordinates(clicked) || !world.containsY(clicked.y())) {
            rejectEdit(session, sequenceId, "Support block is outside world bounds", current);
            return;
        }
        if (!BlockActions.canReplaceForPlacement(current)) {
            rejectEdit(session, sequenceId, "Placement position is not replaceable", current);
            return;
        }
        BlockState clickedState = world.getBlockState(clicked);
        if (clickedState.block().settings().replaceable() || clickedState.block().settings().liquid()) {
            rejectEdit(session, sequenceId, "No support block to place against", current);
            return;
        }
        ItemStack held = session.inventory.getStack(request.hotbarSlot());
        if (held.isEmpty()) {
            rejectEdit(session, sequenceId, "Hotbar slot is empty", current);
            return;
        }
        if (held.item().settings().placeableBlock().isEmpty()) {
            rejectEdit(session, sequenceId, "Held item cannot be placed", current);
            return;
        }
        if (ServerGeometry.intersectsPlayer(session, placement)) {
            rejectEdit(session, sequenceId, "Placement intersects player", current);
            return;
        }
        List<ItemStack> before = session.inventory.snapshot();
        boolean placed;
        try {
            placed = withBroadcastSuppressed(() -> BlockActions.tryPlace(
                    world, world.events(), session.inventory, request.hotbarSlot(), placement));
        } catch (RuntimeException failure) {
            server.log("Block placement failed for " + DedicatedServer.remoteName(session) + ": " + failure);
            rejectEdit(session, sequenceId, "Block placement failed",
                    world.getLoadedBlockState(placement).orElse(current));
            return;
        }
        if (!placed) {
            BlockState now = world.getLoadedBlockState(placement).orElse(current);
            String reason;
            if (!BlockActions.canReplaceForPlacement(now)) {
                reason = "Placement position is not replaceable";
            } else if (session.inventory.getStack(request.hotbarSlot()).isEmpty()) {
                reason = "Hotbar slot is empty";
            } else {
                reason = "Block placement was canceled";
            }
            rejectEdit(session, sequenceId, reason, now);
            return;
        }
        BlockState newState = world.getBlockState(placement);
        server.playerService.broadcastBlockChange(placement, newState);
        server.playerService.syncInventoryAfterEdit(session, before);
        session.sendPacket(new Packet.BlockEditResult(sequenceId, true, "", null));
    }

    private void rejectEdit(ClientSession session, long sequenceId, String reason, BlockState state) {
        WireBlockState wire = null;
        GameRuntime current = server.runtime;
        if (state != null && current != null) {
            try {
                wire = ChunkCodec.toWire(current.registries(), state);
            } catch (ProtocolException failure) {
                server.log("Failed to encode corrected block state: " + failure.getMessage());
            }
        }
        session.sendPacket(new Packet.BlockEditResult(sequenceId, false, reason, wire));
    }
}
