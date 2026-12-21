package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.ContainerClickMode;
import dev.modvoxel.network.protocol.InventoryCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.WireSlot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 刻-线程拥有的共享容器会话：打开/关闭、查看器、光标处理、权威修订以及箱子和熔炉的单击语义。
 */
final class ContainerService {

    private final DedicatedServer server;
    private final Map<BlockPos, ContainerHandle> openContainers = new HashMap<>();
    private long nextContainerId = 1;

    ContainerService(DedicatedServer server) {
        this.server = server;
    }

    void clear() {
        openContainers.clear();
    }

    void handleOpen(ClientSession session, Packet.ContainerOpenRequest request) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        World world = current.world();
        BlockPos position = request.position();
        if (!session.dead) {
            server.survival.cancelItemUse(session, "container_opened");
        }
        if (session.dead) {
            rejectOpen(session, position, "Player is dead");
            return;
        }
        if (!ServerGeometry.withinCoordinates(position) || !world.containsY(position.y())) {
            rejectOpen(session, position, "Container is outside world bounds");
            return;
        }
        if (!ServerGeometry.withinReach(session, position)) {
            rejectOpen(session, position, "Container is out of reach");
            return;
        }
        BlockEntity blockEntity = world.getBlockEntity(position).orElse(null);
        if (blockEntity == null) {
            rejectOpen(session, position, "No container at target");
            return;
        }
        Inventory inventory = blockEntity.inventory().orElse(null);
        if (inventory == null) {
            rejectOpen(session, position, "Block entity is not a container");
            return;
        }
        if (inventory.size() > Protocol.MAX_CONTAINER_SLOTS) {
            rejectOpen(session, position, "Container is too large");
            return;
        }
        ResourceLocation typeId = world.registries().registry(Registries.BLOCK_ENTITY_TYPE)
                .keyOf(blockEntity.type()).map(key -> key.location()).orElse(null);
        if (typeId == null) {
            rejectOpen(session, position, "Unregistered block entity type");
            return;
        }
        ContainerHandle existing = openContainers.get(position);
        if (existing != null && existing.blockEntity != blockEntity) {
            removeHandle(existing);
            existing = null;
        }
        if (existing != null && !existing.viewers.contains(session)
                && existing.viewers.size() >= ServerConstants.MAX_CONTAINER_VIEWERS) {
            rejectOpen(session, position, "Container is full");
            return;
        }
        if (session.openContainer != null) {
            closeForPlayer(session, "Opened another container");
        }
        ContainerHandle handle = openContainers.get(position);
        if (handle == null || handle.blockEntity != blockEntity) {
            handle = new ContainerHandle(nextContainerId++, position, blockEntity, typeId, inventory);
            openContainers.put(position, handle);
        }
        handle.viewers.add(session);
        session.openContainer = handle;
        session.containerCursor = ItemStack.EMPTY;
        if (!sendOpen(session, handle)) {
            closeForPlayer(session, "Connection lost");
        }
    }

    private void rejectOpen(ClientSession session, BlockPos position, String reason) {
        session.sendPacket(new Packet.ContainerOpenRejected(position, reason));
    }

    private boolean sendOpen(ClientSession session, ContainerHandle handle) {
        GameRuntime current = server.runtime;
        if (current == null) {
            return false;
        }
        List<WireSlot> slots;
        WireSlot cursor;
        try {
            slots = InventoryCodec.toWire(current.registries(), handle.inventory.snapshot());
            cursor = InventoryCodec.toWire(current.registries(), session.containerCursor);
        } catch (ProtocolException failure) {
            server.log("Failed to encode container open: " + failure.getMessage());
            return false;
        }
        return session.sendPacket(new Packet.ContainerOpen(
                handle.id, handle.blockEntityType, handle.position, handle.inventory.size(),
                handle.revision, slots, cursor));
    }

    private void removeHandle(ContainerHandle handle) {
        openContainers.remove(handle.position, handle);
        for (ClientSession viewer : new ArrayList<>(handle.viewers)) {
            if (viewer.openContainer == handle) {
                viewer.openContainer = null;
                viewer.containerCursor = ItemStack.EMPTY;
            }
        }
        handle.viewers.clear();
    }

    private void returnCursorToInventory(ClientSession session) {
        ItemStack cursor = session.containerCursor;
        if (cursor.isEmpty()) {
            return;
        }
        List<ItemStack> before = session.inventory.snapshot();
        ItemStack remainder = session.inventory.insert(cursor);
        session.containerCursor = ItemStack.EMPTY;
        if (!before.equals(session.inventory.snapshot())) {
            session.inventoryRevision++;
            server.playerService.sendInventorySnapshot(session);
        }
        if (!remainder.isEmpty()) {
            server.log("Discarding " + remainder + " from cursor of "
                    + DedicatedServer.remoteName(session) + " (inventory full)");
        }
    }

    void detachSilently(ClientSession session) {
        ContainerHandle handle = session.openContainer;
        if (!session.containerCursor.isEmpty()) {
            session.inventory.insert(session.containerCursor);
            session.containerCursor = ItemStack.EMPTY;
        }
        if (handle != null) {
            handle.viewers.remove(session);
            session.openContainer = null;
            if (handle.viewers.isEmpty()) {
                openContainers.remove(handle.position, handle);
            }
        }
    }

    void closeForPlayer(ClientSession session, String reason) {
        ContainerHandle handle = session.openContainer;
        if (handle == null) {
            return;
        }
        returnCursorToInventory(session);
        session.openContainer = null;
        handle.viewers.remove(session);
        if (handle.viewers.isEmpty()) {
            openContainers.remove(handle.position, handle);
        }
        session.sendPacket(new Packet.ContainerClose(handle.id, reason));
    }

    void handleCloseRequest(ClientSession session, Packet.ContainerClose close) {
        if (!session.loggedIn) {
            return;
        }
        if (session.openContainer == null || session.openContainer.id != close.containerId()) {
            session.sendPacket(new Packet.ContainerClose(
                    close.containerId(), "Container is not open"));
            return;
        }
        closeForPlayer(session, close.reason().isEmpty() ? "Closed" : close.reason());
    }

    void maintainOpen(World world) {
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            ContainerHandle handle = session.openContainer;
            if (handle == null) {
                continue;
            }
            String reason = null;
            if (session.dead) {
                reason = "Player is dead";
            } else if (!ServerGeometry.withinReach(session, handle.position)) {
                reason = "Container is out of reach";
            } else if (world.getBlockEntity(handle.position).orElse(null) != handle.blockEntity) {
                reason = "Container is no longer available";
            }
            if (reason != null) {
                closeForPlayer(session, reason);
            }
        }
    }

    void handleClick(ClientSession session, Packet.ContainerClick click) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        ContainerHandle handle = session.openContainer;
        if (handle == null || handle.id != click.containerId()) {
            session.sendPacket(new Packet.ContainerReject(
                    click.containerId(), 0L, click.slotIndex(), "Container is not open"));
            return;
        }
        if (session.dead) {
            session.sendPacket(new Packet.ContainerReject(
                    handle.id, handle.revision, click.slotIndex(), "Player is dead"));
            return;
        }
        if (click.revision() != handle.revision) {
            session.sendPacket(new Packet.ContainerReject(
                    handle.id, handle.revision, click.slotIndex(), "Stale container revision"));
            sendOpen(session, handle);
            return;
        }
        World world = current.world();
        if (!ServerGeometry.withinReach(session, handle.position)) {
            session.sendPacket(new Packet.ContainerReject(
                    handle.id, handle.revision, click.slotIndex(), "Container is out of reach"));
            closeForPlayer(session, "Container is out of reach");
            return;
        }
        int totalSlots = handle.inventory.size() + Protocol.PLAYER_INVENTORY_SIZE;
        if (click.slotIndex() < 0 || click.slotIndex() >= totalSlots) {
            session.sendPacket(new Packet.ContainerReject(
                    handle.id, handle.revision, click.slotIndex(), "Slot index out of range"));
            return;
        }
        List<ItemStack> beforeContainer = handle.inventory.snapshot();
        List<ItemStack> beforeInventory = session.inventory.snapshot();
        ItemStack beforeCursor = session.containerCursor;
        String rejection = performClick(
                world, session, handle, click.slotIndex(), click.mode());
        if (rejection != null) {
            session.sendPacket(new Packet.ContainerReject(
                    handle.id, handle.revision, click.slotIndex(), rejection));
            return;
        }
        List<ItemStack> afterContainer = handle.inventory.snapshot();
        List<Integer> changedContainerSlots = new ArrayList<>();
        for (int slot = 0; slot < afterContainer.size(); slot++) {
            if (!beforeContainer.get(slot).equals(afterContainer.get(slot))) {
                changedContainerSlots.add(slot);
            }
        }
        if (!changedContainerSlots.isEmpty()) {
            handle.revision++;
            for (int slot : changedContainerSlots) {
                WireSlot wire;
                try {
                    wire = InventoryCodec.toWire(current.registries(), afterContainer.get(slot));
                } catch (ProtocolException failure) {
                    server.log("Failed to encode container slot: " + failure.getMessage());
                    continue;
                }
                Packet.ContainerSlotUpdate packet = new Packet.ContainerSlotUpdate(
                        handle.id, slot, wire, handle.revision);
                for (ClientSession viewer : new ArrayList<>(handle.viewers)) {
                    viewer.sendPacket(packet);
                }
            }
        }
        if (!session.containerCursor.equals(beforeCursor)) {
            try {
                session.sendPacket(new Packet.ContainerCursorUpdate(
                        handle.id, InventoryCodec.toWire(current.registries(), session.containerCursor)));
            } catch (ProtocolException failure) {
                server.log("Failed to encode cursor update: " + failure.getMessage());
            }
        }
        if (!beforeInventory.equals(session.inventory.snapshot())) {
            session.inventoryRevision++;
            server.playerService.sendInventorySnapshot(session);
        }
    }

    private static ItemStack getSlot(ClientSession session, ContainerHandle handle, int slotIndex) {
        int containerSlots = handle.inventory.size();
        return slotIndex < containerSlots
                ? handle.inventory.getStack(slotIndex)
                : session.inventory.getStack(slotIndex - containerSlots);
    }

    private static void setSlot(
            ClientSession session, ContainerHandle handle, int slotIndex, ItemStack stack) {
        int containerSlots = handle.inventory.size();
        if (slotIndex < containerSlots) {
            handle.inventory.setStack(slotIndex, stack);
        } else {
            session.inventory.setStack(slotIndex - containerSlots, stack);
        }
    }

    private boolean canPlaceInto(World world, ContainerHandle handle, int slotIndex, ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        if (slotIndex >= handle.inventory.size()) {
            return true;
        }
        if (handle.blockEntity instanceof FurnaceBlockEntity) {
            if (slotIndex == FurnaceBlockEntity.SLOT_OUTPUT) {
                return false;
            }
            if (slotIndex == FurnaceBlockEntity.SLOT_FUEL) {
                return stack.item().settings().fuelTicks() > 0;
            }
            if (slotIndex == FurnaceBlockEntity.SLOT_INPUT) {
                return world.recipes().findCooking(stack, CookingMethod.SMELTING).isPresent();
            }
            return false;
        }
        return true;
    }

    private String performClick(
            World world,
            ClientSession session,
            ContainerHandle handle,
            int slotIndex,
            ContainerClickMode mode) {
        ItemStack slotStack = getSlot(session, handle, slotIndex);
        ItemStack cursor = session.containerCursor;
        return switch (mode) {
            case CLICK -> clickLeft(world, session, handle, slotIndex, slotStack, cursor);
            case RIGHT_CLICK -> clickRight(world, session, handle, slotIndex, slotStack, cursor);
            case SHIFT_CLICK -> clickShift(world, session, handle, slotIndex, slotStack);
        };
    }

    private String clickLeft(
            World world,
            ClientSession session,
            ContainerHandle handle,
            int slotIndex,
            ItemStack slotStack,
            ItemStack cursor) {
        if (cursor.isEmpty()) {
            if (slotStack.isEmpty()) {
                return "Slot is empty";
            }
            setSlot(session, handle, slotIndex, ItemStack.EMPTY);
            session.containerCursor = slotStack;
            return null;
        }
        if (slotStack.isEmpty()) {
            if (!canPlaceInto(world, handle, slotIndex, cursor)) {
                return "Slot does not accept this item";
            }
            setSlot(session, handle, slotIndex, cursor);
            session.containerCursor = ItemStack.EMPTY;
            return null;
        }
        if (slotStack.canStackWith(cursor)) {
            if (!canPlaceInto(world, handle, slotIndex, cursor)) {
                return "Slot does not accept this item";
            }
            int space = slotStack.maxStackSize() - slotStack.count();
            if (space <= 0) {
                return "Slot is full";
            }
            int moved = Math.min(space, cursor.count());
            setSlot(session, handle, slotIndex, slotStack.grow(moved));
            session.containerCursor = cursor.shrink(moved);
            return null;
        }
        if (!canPlaceInto(world, handle, slotIndex, cursor)) {
            return "Slot does not accept this item";
        }
        setSlot(session, handle, slotIndex, cursor);
        session.containerCursor = slotStack;
        return null;
    }

    private String clickRight(
            World world,
            ClientSession session,
            ContainerHandle handle,
            int slotIndex,
            ItemStack slotStack,
            ItemStack cursor) {
        if (cursor.isEmpty()) {
            if (slotStack.isEmpty()) {
                return "Slot is empty";
            }
            int take = (slotStack.count() + 1) / 2;
            setSlot(session, handle, slotIndex, slotStack.shrink(take));
            session.containerCursor = slotStack.withCount(take);
            return null;
        }
        if (slotStack.isEmpty()) {
            if (!canPlaceInto(world, handle, slotIndex, cursor)) {
                return "Slot does not accept this item";
            }
            setSlot(session, handle, slotIndex, cursor.withCount(1));
            session.containerCursor = cursor.shrink(1);
            return null;
        }
        if (slotStack.canStackWith(cursor)) {
            if (!canPlaceInto(world, handle, slotIndex, cursor)) {
                return "Slot does not accept this item";
            }
            if (slotStack.count() >= slotStack.maxStackSize()) {
                return "Slot is full";
            }
            setSlot(session, handle, slotIndex, slotStack.grow(1));
            session.containerCursor = cursor.shrink(1);
            return null;
        }
        return "Cannot place item in slot";
    }

    private String clickShift(
            World world,
            ClientSession session,
            ContainerHandle handle,
            int slotIndex,
            ItemStack slotStack) {
        if (slotStack.isEmpty()) {
            return "Slot is empty";
        }
        boolean sourceIsContainer = slotIndex < handle.inventory.size();
        ItemStack remaining = slotStack;
        if (sourceIsContainer) {
            for (int destination = 0;
                    destination < session.inventory.size() && !remaining.isEmpty();
                    destination++) {
                ItemStack existing = session.inventory.getStack(destination);
                if (!existing.isEmpty() && existing.canStackWith(remaining)) {
                    int space = existing.maxStackSize() - existing.count();
                    if (space > 0) {
                        int moved = Math.min(space, remaining.count());
                        session.inventory.setStack(destination, existing.grow(moved));
                        remaining = remaining.shrink(moved);
                    }
                }
            }
            for (int destination = 0;
                    destination < session.inventory.size() && !remaining.isEmpty();
                    destination++) {
                if (session.inventory.getStack(destination).isEmpty()) {
                    int moved = Math.min(remaining.maxStackSize(), remaining.count());
                    session.inventory.setStack(destination, remaining.withCount(moved));
                    remaining = remaining.shrink(moved);
                }
            }
            if (remaining.equals(slotStack)) {
                return "Player inventory is full";
            }
            setSlot(session, handle, slotIndex, remaining);
            return null;
        }
        for (int destination = 0;
                destination < handle.inventory.size() && !remaining.isEmpty();
                destination++) {
            if (!canPlaceInto(world, handle, destination, remaining)) {
                continue;
            }
            ItemStack existing = handle.inventory.getStack(destination);
            if (!existing.isEmpty() && existing.canStackWith(remaining)) {
                int space = existing.maxStackSize() - existing.count();
                if (space > 0) {
                    int moved = Math.min(space, remaining.count());
                    handle.inventory.setStack(destination, existing.grow(moved));
                    remaining = remaining.shrink(moved);
                }
            }
        }
        for (int destination = 0;
                destination < handle.inventory.size() && !remaining.isEmpty();
                destination++) {
            if (!handle.inventory.getStack(destination).isEmpty()) {
                continue;
            }
            if (!canPlaceInto(world, handle, destination, remaining)) {
                continue;
            }
            int moved = Math.min(remaining.maxStackSize(), remaining.count());
            handle.inventory.setStack(destination, remaining.withCount(moved));
            remaining = remaining.shrink(moved);
        }
        if (remaining.equals(slotStack)) {
            return "Container does not accept this item";
        }
        setSlot(session, handle, slotIndex, remaining);
        return null;
    }
}
