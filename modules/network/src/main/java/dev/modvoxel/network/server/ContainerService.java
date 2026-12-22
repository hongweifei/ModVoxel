package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityInventoryHolder;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.experience.Experience;
import dev.modvoxel.engine.menu.ExperienceAccount;
import dev.modvoxel.engine.menu.MenuOpenException;
import dev.modvoxel.engine.menu.MenuSession;
import dev.modvoxel.engine.menu.WorkstationMenu;
import dev.modvoxel.engine.menu.WorkstationType;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.ContainerClickMode;
import dev.modvoxel.network.protocol.InventoryCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.WireSlot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 刻-线程拥有的服务端权威工作站菜单服务。持久容器/熔炉在位置间共享，工作台与各类
 * 工作站菜单按玩家独立创建；每名玩家拥有自己的 {@link MenuSession} 与光标。
 * 所有操作在修改前校验登录、存活、距离、菜单有效性、修订号与槽位范围，并在每次
 * 成功变更后向所有观众广播槽位、向操作者广播光标与玩家库存。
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
        BlockState state = world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
        if (state == null) {
            rejectOpen(session, position, "Target block is not loaded");
            return;
        }
        BlockEntity blockEntity = world.getBlockEntity(position).orElse(null);
        WorkstationMenu menu;
        try {
            menu = WorkstationMenu.open(world, position);
        } catch (MenuOpenException failure) {
            String reason = failure.getMessage();
            if ("Block is not a workstation".equals(reason)) {
                reason = blockEntity == null ? "No container at target" : "Block entity is not a container";
            }
            rejectOpen(session, position, reason);
            return;
        }
        if (menu.inventory().size() > Protocol.MAX_CONTAINER_SLOTS) {
            rejectOpen(session, position, "Container is too large");
            return;
        }
        ResourceLocation menuType = menuTypeId(world, position, menu, blockEntity);
        if (menuType == null) {
            rejectOpen(session, position, "Unregistered menu type");
            return;
        }
        if (session.openTradeId != 0L) {
            server.merchants.closeForPlayer(session, "Opened container");
        }
        if (session.openContainer != null) {
            closeForPlayer(session, "Opened another container");
        }
        ContainerHandle handle;
        if (menu.persistent()) {
            ContainerHandle existing = openContainers.get(position);
            if (existing != null && (!existing.menu.stillValid()
                    || existing.menu.type() != menu.type()
                    || existing.menu.blockEntity() != menu.blockEntity())) {
                closeViewers(existing, "Container changed");
                openContainers.remove(position, existing);
                existing = null;
            }
            if (existing != null) {
                if (!existing.viewers.contains(session)
                        && existing.viewers.size() >= ServerConstants.MAX_CONTAINER_VIEWERS) {
                    rejectOpen(session, position, "Container is full");
                    return;
                }
                handle = existing;
                handle.menu.refresh();
            } else {
                handle = new ContainerHandle(nextContainerId++, position, menu, menuType);
                openContainers.put(position, handle);
            }
        } else {
            handle = new ContainerHandle(nextContainerId++, position, menu, menuType);
        }
        handle.viewers.add(session);
        session.openContainer = handle;
        session.menuSession = new MenuSession(handle.menu, session.inventory, new SessionExperienceAccount(session));
        if (!sendOpen(session, handle)) {
            closeForPlayer(session, "Connection lost");
        }
    }

    void handleOpenEntity(
            ClientSession session, Entity entity, EntityInventoryHolder holder) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null || entity == null || holder == null) {
            return;
        }
        World world = current.world();
        BlockPos position = new BlockPos(
                (int) Math.floor(entity.position().x()),
                (int) Math.floor(entity.position().y()),
                (int) Math.floor(entity.position().z()));
        if (session.dead) {
            rejectOpen(session, position, "Player is dead");
            return;
        }
        if (!holder.hasInventory() || holder.inventory().size() > Protocol.MAX_CONTAINER_SLOTS) {
            rejectOpen(session, position, "Entity container is unavailable");
            return;
        }
        if (!ServerGeometry.withinReach(session, entity.position())) {
            rejectOpen(session, position, "Entity is out of reach");
            return;
        }
        ResourceLocation menuType = world.registries().registry(Registries.ENTITY_TYPE)
                .keyOf(entity.type()).map(key -> key.location()).orElse(null);
        if (menuType == null) {
            rejectOpen(session, position, "Unregistered entity type");
            return;
        }
        if (session.openTradeId != 0L) {
            server.merchants.closeForPlayer(session, "Opened container");
        }
        if (session.openContainer != null) {
            closeForPlayer(session, "Opened another container");
        }
        WorkstationMenu menu;
        try {
            menu = WorkstationMenu.openEntity(world, holder.inventory(), position, entity.id());
        } catch (MenuOpenException failure) {
            rejectOpen(session, position, failure.getMessage());
            return;
        }
        ContainerHandle handle = new ContainerHandle(
                nextContainerId++, position, menu, menuType, entity.id());
        handle.viewers.add(session);
        session.openContainer = handle;
        session.menuSession = new MenuSession(
                handle.menu, session.inventory, new SessionExperienceAccount(session));
        if (!sendOpen(session, handle)) {
            closeForPlayer(session, "Connection lost");
        }
    }

    private ResourceLocation menuTypeId(
            World world,
            BlockPos position,
            WorkstationMenu menu,
            BlockEntity blockEntity) {
        if (blockEntity != null) {
            return world.registries().registry(Registries.BLOCK_ENTITY_TYPE)
                    .keyOf(blockEntity.type())
                    .map(key -> key.location())
                    .orElse(null);
        }
        return world.registries().registry(Registries.BLOCK)
                .keyOf(menu.world().getBlockState(position).block())
                .map(key -> key.location())
                .orElse(null);
    }

    private void rejectOpen(ClientSession session, BlockPos position, String reason) {
        session.sendPacket(new Packet.ContainerOpenRejected(position, reason));
    }

    private boolean sendOpen(ClientSession session, ContainerHandle handle) {
        GameRuntime current = server.runtime;
        if (current == null || session.menuSession == null) {
            return false;
        }
        List<WireSlot> slots;
        WireSlot cursor;
        try {
            slots = InventoryCodec.toWire(current.registries(), handle.menu.inventory().snapshot());
            cursor = InventoryCodec.toWire(current.registries(), session.menuSession.cursor());
        } catch (ProtocolException failure) {
            server.log("Failed to encode container open: " + failure.getMessage());
            return false;
        }
        handle.lastSnapshot = handle.menu.inventory().snapshot();
        boolean sent = session.sendPacket(new Packet.ContainerOpen(
                handle.id, handle.menuType, handle.position, handle.menu.inventory().size(),
                handle.revision, slots, cursor));
        if (sent) {
            sendEnchantOffers(session, handle);
        }
        return sent;
    }

    private void sendEnchantOffers(ClientSession session, ContainerHandle handle) {
        if (handle.menu.type() != WorkstationType.ENCHANTING_TABLE) {
            return;
        }
        List<Packet.ContainerEnchantOffers.OfferEntry> offers = new ArrayList<>();
        for (var offer : handle.menu.enchantingOffers()) {
            offers.add(new Packet.ContainerEnchantOffers.OfferEntry(
                    offer.enchantment(), offer.level(), offer.cost()));
        }
        session.sendPacket(new Packet.ContainerEnchantOffers(
                handle.id, handle.revision, offers, handle.menu.selectedEnchantOffer()));
    }

    private void closeViewers(ContainerHandle handle, String reason) {
        for (ClientSession viewer : new ArrayList<>(handle.viewers)) {
            closeForPlayer(viewer, reason);
        }
    }

    private void removeIfUnused(ContainerHandle handle) {
        if (handle.viewers.isEmpty() && handle.shared()) {
            openContainers.remove(handle.position, handle);
        }
    }

    private void spawnDrops(World world, ClientSession session, List<ItemStack> drops) {
        if (drops.isEmpty()) {
            return;
        }
        EntityType itemType = itemEntityType(world);
        if (itemType == null) {
            server.log("No item entity type registered for menu drops of "
                    + DedicatedServer.remoteName(session));
            return;
        }
        Vec3 dropPosition = new Vec3(session.x, session.y + 0.5, session.z);
        ItemDrops.spawnAll(world, itemType, dropPosition, drops,
                ItemDrops.DEFAULT_PICKUP_DELAY_TICKS);
    }

    private static EntityType itemEntityType(World world) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        for (ResourceLocation id : types.locations()) {
            if ("item".equals(id.path())) {
                return types.get(id).orElse(null);
            }
        }
        return null;
    }

    void detachSilently(ClientSession session) {
        ContainerHandle handle = session.openContainer;
        if (session.menuSession != null) {
            session.menuSession.detach();
            session.menuSession = null;
        }
        if (handle != null) {
            handle.viewers.remove(session);
            session.openContainer = null;
            removeIfUnused(handle);
        }
    }

    void closeForPlayer(ClientSession session, String reason) {
        ContainerHandle handle = session.openContainer;
        if (handle == null) {
            return;
        }
        boolean inventoryChanged = false;
        List<ItemStack> drops = List.of();
        if (session.menuSession != null) {
            List<ItemStack> before = session.inventory.snapshot();
            drops = session.menuSession.closeAndCollectDrops();
            session.menuSession = null;
            inventoryChanged = !before.equals(session.inventory.snapshot());
        }
        session.openContainer = null;
        handle.viewers.remove(session);
        removeIfUnused(handle);
        if (inventoryChanged) {
            session.inventoryRevision++;
            server.playerService.sendInventorySnapshot(session);
            server.playerService.triggerInventoryAdvancements(session);
        }
        GameRuntime current = server.runtime;
        if (current != null && !drops.isEmpty()) {
            spawnDrops(current.world(), session, drops);
        }
        session.sendPacket(new Packet.ContainerClose(handle.id, reason));
    }

    /** 方块被破坏或替换时关闭该位置上的所有菜单并回写玩家光标/临时输入。 */
    void closeAt(BlockPos position, String reason) {
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            ContainerHandle handle = session.openContainer;
            if (handle != null && handle.position.equals(position)) {
                closeForPlayer(session, reason);
            }
        }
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
        Set<ContainerHandle> synced = new HashSet<>();
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            ContainerHandle handle = session.openContainer;
            if (handle == null) {
                continue;
            }
            String reason = null;
            if (session.dead) {
                reason = "Player is dead";
            } else if (handle.entityId >= 0) {
                Entity entity = world.entity(handle.entityId).orElse(null);
                if (entity == null || entity.isDead()
                        || !ServerGeometry.withinReach(session, entity.position())) {
                    reason = "Entity is out of reach";
                }
            } else if (!ServerGeometry.withinReach(session, handle.position)) {
                reason = "Container is out of reach";
            }
            if (reason == null && !handle.menu.stillValid()) {
                reason = "Container is no longer available";
            }
            if (reason != null) {
                closeForPlayer(session, reason);
                continue;
            }
            if (synced.add(handle)) {
                syncExternalChanges(handle);
            }
        }
    }

    private void syncExternalChanges(ContainerHandle handle) {
        handle.menu.refresh();
        List<ItemStack> after = handle.menu.inventory().snapshot();
        if (after.equals(handle.lastSnapshot)) {
            return;
        }
        List<Integer> changed = changedSlots(handle.lastSnapshot, after);
        if (!changed.isEmpty()) {
            handle.revision++;
            GameRuntime current = server.runtime;
            if (current != null) {
                for (int slot : changed) {
                    WireSlot wire;
                    try {
                        wire = InventoryCodec.toWire(current.registries(), after.get(slot));
                    } catch (ProtocolException failure) {
                        server.log("Failed to encode refreshed container slot: " + failure.getMessage());
                        continue;
                    }
                    Packet.ContainerSlotUpdate packet = new Packet.ContainerSlotUpdate(
                            handle.id, slot, wire, handle.revision);
                    for (ClientSession viewer : new ArrayList<>(handle.viewers)) {
                        viewer.sendPacket(packet);
                    }
                }
            }
        }
        handle.lastSnapshot = after;
        if (handle.menu.type() == WorkstationType.ENCHANTING_TABLE) {
            for (ClientSession viewer : new ArrayList<>(handle.viewers)) {
                sendEnchantOffers(viewer, handle);
            }
        }
    }

    private ContainerHandle validateAction(
            ClientSession session, long containerId, long revision, int rejectSlot) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return null;
        }
        ContainerHandle handle = session.openContainer;
        if (handle == null || handle.id != containerId) {
            session.sendPacket(new Packet.ContainerReject(
                    containerId, 0L, clampRejectSlot(rejectSlot), "Container is not open"));
            return null;
        }
        if (session.dead) {
            rejectAction(session, handle, rejectSlot, "Player is dead");
            return null;
        }
        if (revision != handle.revision) {
            rejectAction(session, handle, rejectSlot, "Stale container revision");
            sendOpen(session, handle);
            return null;
        }
        if (!ServerGeometry.withinReach(session, handle.position)) {
            rejectAction(session, handle, rejectSlot, "Container is out of reach");
            closeForPlayer(session, "Container is out of reach");
            return null;
        }
        if (!handle.menu.stillValid()) {
            rejectAction(session, handle, rejectSlot, "Container is no longer available");
            closeForPlayer(session, "Container is no longer available");
            return null;
        }
        if (session.menuSession == null || session.menuSession.menu() != handle.menu) {
            session.menuSession = new MenuSession(handle.menu, session.inventory, new SessionExperienceAccount(session));
        }
        return handle;
    }

    private void rejectAction(ClientSession session, ContainerHandle handle, int slot, String reason) {
        session.sendPacket(new Packet.ContainerReject(
                handle.id, handle.revision, clampRejectSlot(slot), reason));
    }

    private static int clampRejectSlot(int slot) {
        if (slot < 0) {
            return 0;
        }
        return Math.min(slot, Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE - 1);
    }

    private void executeAction(
            ClientSession session,
            ContainerHandle handle,
            int rejectSlot,
            Supplier<MenuSession.Outcome> action) {
        MenuSession menuSession = session.menuSession;
        List<ItemStack> beforeContainer = handle.menu.inventory().snapshot();
        List<ItemStack> beforeInventory = session.inventory.snapshot();
        ItemStack beforeCursor = menuSession.cursor();
        MenuSession.Outcome outcome = action.get();
        if (outcome.rejected()) {
            rejectAction(session, handle, rejectSlot, outcome.rejection());
            return;
        }
        applyOutcome(session, handle, beforeContainer, beforeInventory, beforeCursor, outcome);
    }

    private void applyOutcome(
            ClientSession session,
            ContainerHandle handle,
            List<ItemStack> beforeContainer,
            List<ItemStack> beforeInventory,
            ItemStack beforeCursor,
            MenuSession.Outcome outcome) {
        List<ItemStack> afterContainer = handle.menu.inventory().snapshot();
        List<Integer> changed = changedSlots(beforeContainer, afterContainer);
        if (!changed.isEmpty()) {
            handle.revision++;
            GameRuntime current = server.runtime;
            if (current != null) {
                for (int slot : changed) {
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
        }
        handle.lastSnapshot = afterContainer;
        if (handle.menu.type() == WorkstationType.ENCHANTING_TABLE) {
            for (ClientSession viewer : new ArrayList<>(handle.viewers)) {
                sendEnchantOffers(viewer, handle);
            }
        }
        if (session.menuSession != null
                && !session.menuSession.cursor().equals(beforeCursor)) {
            GameRuntime current = server.runtime;
            if (current != null) {
                try {
                    session.sendPacket(new Packet.ContainerCursorUpdate(
                            handle.id,
                            InventoryCodec.toWire(current.registries(), session.menuSession.cursor())));
                } catch (ProtocolException failure) {
                    server.log("Failed to encode cursor update: " + failure.getMessage());
                }
            }
        }
        if (!beforeInventory.equals(session.inventory.snapshot())) {
            session.inventoryRevision++;
            server.playerService.sendInventorySnapshot(session);
            server.playerService.triggerInventoryAdvancements(session);
        }
        GameRuntime current = server.runtime;
        if (current != null && !outcome.drops().isEmpty()) {
            spawnDrops(current.world(), session, outcome.drops());
        }
    }

    private static List<Integer> changedSlots(List<ItemStack> before, List<ItemStack> after) {
        List<Integer> changed = new ArrayList<>();
        int size = Math.min(before.size(), after.size());
        for (int slot = 0; slot < size; slot++) {
            if (!before.get(slot).equals(after.get(slot))) {
                changed.add(slot);
            }
        }
        return changed;
    }

    void handleClick(ClientSession session, Packet.ContainerClick click) {
        ContainerHandle handle = validateAction(
                session, click.containerId(), click.revision(), click.slotIndex());
        if (handle == null) {
            return;
        }
        executeAction(session, handle, click.slotIndex(), () -> session.menuSession.click(
                click.slotIndex(),
                click.mode() == ContainerClickMode.RIGHT_CLICK,
                click.mode() == ContainerClickMode.SHIFT_CLICK));
    }

    void handleDrag(ClientSession session, Packet.ContainerDrag drag) {
        int rejectSlot = drag.slots().isEmpty() ? 0 : drag.slots().get(0);
        ContainerHandle handle = validateAction(session, drag.containerId(), drag.revision(), rejectSlot);
        if (handle == null) {
            return;
        }
        executeAction(session, handle, rejectSlot,
                () -> session.menuSession.drag(drag.slots(), drag.button() == 1));
    }

    void handleDrop(ClientSession session, Packet.ContainerDrop drop) {
        int rejectSlot = drop.slotIndex() < 0 ? 0 : drop.slotIndex();
        ContainerHandle handle = validateAction(
                session, drop.containerId(), drop.revision(), rejectSlot);
        if (handle == null) {
            return;
        }
        executeAction(session, handle, rejectSlot,
                () -> session.menuSession.drop(drop.slotIndex(), drop.all()));
    }

    void handleSwapHotbar(ClientSession session, Packet.ContainerSwapHotbar swap) {
        ContainerHandle handle = validateAction(
                session, swap.containerId(), swap.revision(), swap.slotIndex());
        if (handle == null) {
            return;
        }
        executeAction(session, handle, swap.slotIndex(),
                () -> session.menuSession.swapHotbar(swap.slotIndex(), swap.hotbarSlot()));
    }

    private final class SessionExperienceAccount implements ExperienceAccount {
        private final ClientSession session;

        SessionExperienceAccount(ClientSession session) {
            this.session = session;
        }

        @Override
        public int level() {
            return Experience.levelForTotal(session.experience);
        }

        @Override
        public boolean spendLevels(int levels) {
            if (!Experience.canSpendLevels(session.experience, levels)) {
                return false;
            }
            session.experience = Experience.spendLevels(session.experience, levels);
            session.experienceRevision++;
            server.experience.broadcastExperience(session);
            return true;
        }
    }

    void handleEnchant(ClientSession session, Packet.ContainerEnchant enchant) {
        ContainerHandle handle = validateAction(
                session, enchant.containerId(), enchant.revision(), 2);
        if (handle == null) {
            return;
        }
        if (handle.menu.type() != WorkstationType.ENCHANTING_TABLE) {
            rejectAction(session, handle, 2, "Menu is not an enchanting table");
            return;
        }
        executeAction(session, handle, 2,
                () -> session.menuSession.selectEnchantOffer(enchant.offerIndex()));
    }

    void handleSelect(ClientSession session, Packet.ContainerSelect select) {
        ContainerHandle handle = validateAction(session, select.containerId(), select.revision(), 1);
        if (handle == null) {
            return;
        }
        executeAction(session, handle, 1, () -> {
            boolean selected = handle.menu.selectStonecuttingResult(select.resultItem());
            if (!selected) {
                return MenuSession.Outcome.reject("Stonecutter result is not available");
            }
            return MenuSession.Outcome.success();
        });
    }
}
