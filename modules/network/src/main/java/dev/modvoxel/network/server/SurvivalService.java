package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.alchemy.PotionRuntime;
import dev.modvoxel.engine.enchant.EnchantmentRuntime;
import dev.modvoxel.engine.entity.Equipment;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.survival.Consumables;
import dev.modvoxel.engine.survival.RespawnPoints;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.InventoryCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.UseItemAction;
import dev.modvoxel.network.protocol.UseItemStatus;
import dev.modvoxel.network.protocol.WireSlot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 刻-线程拥有的生存、伤害、护甲、重生和装备状态在线玩家的过渡。
 */
final class SurvivalService {

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    /** 刻线程拥有的活动消耗品使用。 */
    static final class ActiveItemUse {
        private final long sequenceId;
        private final int hotbarSlot;
        private final Consumables.ConsumableUse use;
        private final boolean potion;
        private final Item potionItem;
        private int potionTicksUsed;

        ActiveItemUse(long sequenceId, int hotbarSlot, Consumables.ConsumableUse use) {
            this.sequenceId = sequenceId;
            this.hotbarSlot = hotbarSlot;
            this.use = use;
            this.potion = false;
            this.potionItem = null;
        }

        ActiveItemUse(long sequenceId, int hotbarSlot, Item potionItem) {
            this.sequenceId = sequenceId;
            this.hotbarSlot = hotbarSlot;
            this.use = null;
            this.potion = true;
            this.potionItem = potionItem;
        }

        long sequenceId() {
            return sequenceId;
        }

        int hotbarSlot() {
            return hotbarSlot;
        }

        Consumables.ConsumableUse use() {
            return use;
        }

        boolean potion() {
            return potion;
        }

        Item potionItem() {
            return potionItem;
        }

        int ticksUsed() {
            return potion ? potionTicksUsed : use.ticksUsed();
        }

        int requiredTicks() {
            return potion ? PotionRuntime.DRINK_TICKS : use.requiredTicks();
        }

        void advancePotion() {
            potionTicksUsed++;
        }

        void cancel() {
            if (use != null) {
                use.cancel();
            }
        }
    }

    private final DedicatedServer server;

    SurvivalService(DedicatedServer server) {
        this.server = server;
    }

    void sendSurvivalUpdate(ClientSession session) {
        session.sendPacket(new Packet.PlayerSurvivalUpdate(
                session.playerId, session.survivalRevision, session.health, session.food,
                session.saturation, session.exhaustion, session.airSupply, session.dead));
    }

    void sendRespawnPointUpdate(ClientSession session) {
        PlayerRespawnPoint point = session.currentRespawnPoint();
        session.sendPacket(new Packet.RespawnPointUpdate(
                session.playerId, session.respawnRevision, point != null,
                point == null ? null : point.dimensionId(),
                point == null ? 0.0 : point.x(),
                point == null ? 0.0 : point.y(),
                point == null ? 0.0 : point.z()));
    }

    private void setRespawnPoint(ClientSession session, PlayerRespawnPoint point) {
        Objects.requireNonNull(point, "point");
        session.hasRespawnPoint = true;
        session.respawnDimension = point.dimensionId();
        session.respawnX = point.x();
        session.respawnY = point.y();
        session.respawnZ = point.z();
        session.respawnRevision++;
        sendRespawnPointUpdate(session);
    }

    private void clearRespawnPoint(ClientSession session) {
        boolean had = session.hasRespawnPoint;
        session.hasRespawnPoint = false;
        session.respawnDimension = null;
        session.respawnX = 0.0;
        session.respawnY = 0.0;
        session.respawnZ = 0.0;
        if (had) {
            session.respawnRevision++;
            sendRespawnPointUpdate(session);
        }
    }

    private void sendItemResult(
            ClientSession session,
            long sequenceId,
            int hotbarSlot,
            UseItemStatus status,
            int ticksUsed,
            int requiredTicks,
            String reason) {
        session.sendPacket(new Packet.UseItemResult(
                session.playerId, sequenceId, hotbarSlot, status, ticksUsed,
                requiredTicks, reason == null ? "" : reason));
    }

    void broadcastSurvival(ClientSession subject, boolean excludeSubject) {
        Packet.PlayerSurvivalUpdate packet = new Packet.PlayerSurvivalUpdate(
                subject.playerId, subject.survivalRevision, subject.health, subject.food,
                subject.saturation, subject.exhaustion, subject.airSupply, subject.dead);
        for (ClientSession viewer : server.players.values()) {
            if (excludeSubject && viewer == subject) {
                continue;
            }
            viewer.sendPacket(packet);
        }
    }

    void updateSurvivalBroadcast(ClientSession session) {
        PlayerSurvival current = session.currentSurvival();
        if (current.equals(session.lastBroadcastSurvival)) {
            return;
        }
        session.lastBroadcastSurvival = current;
        session.survivalRevision++;
        broadcastSurvival(session, false);
    }

    private List<WireSlot> equipmentWire(ClientSession session) throws ProtocolException {
        GameRuntime current = server.runtime;
        if (current == null) {
            throw new ProtocolException("Server is not running");
        }
        List<WireSlot> slots = new ArrayList<>(Protocol.EQUIPMENT_SLOT_COUNT);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            slots.add(InventoryCodec.toWire(
                    current.registries(), session.equipment.getOrDefault(slot, ItemStack.EMPTY)));
        }
        return slots;
    }

    boolean sendEquipmentUpdate(ClientSession session) {
        try {
            return session.sendPacket(new Packet.EquipmentUpdate(
                    session.playerId, session.equipmentRevision, equipmentWire(session)));
        } catch (ProtocolException failure) {
            server.log("Failed to encode equipment update: " + failure.getMessage());
            return false;
        }
    }

    void broadcastEquipmentChanged(ClientSession subject) {
        subject.equipmentRevision++;
        broadcastEquipment(subject, false);
    }

    void broadcastEquipment(ClientSession subject, boolean excludeSubject) {
        List<WireSlot> slots;
        try {
            slots = equipmentWire(subject);
        } catch (ProtocolException failure) {
            server.log("Failed to encode equipment update: " + failure.getMessage());
            return;
        }
        Packet.EquipmentUpdate packet = new Packet.EquipmentUpdate(
                subject.playerId, subject.equipmentRevision, slots);
        for (ClientSession viewer : server.players.values()) {
            if (excludeSubject && viewer == subject) {
                continue;
            }
            viewer.sendPacket(packet);
        }
    }

    private void updateEquipmentBroadcast(ClientSession session) {
        session.equipmentRevision++;
        broadcastEquipment(session, false);
    }

    void applySurvivalState(ClientSession session, PlayerSurvival survival) {
        session.health = survival.health();
        session.food = survival.food();
        session.saturation = survival.saturation();
        session.exhaustion = survival.exhaustion();
        session.airSupply = survival.airSupply();
        session.dead = survival.dead();
        if (session.dead) {
            handleDeath(session);
        } else {
            session.deathHandled = false;
        }
        updateSurvivalBroadcast(session);
    }

    void handleRespawnRequest(ClientSession session) {
        if (!session.loggedIn || server.runtime == null || !session.dead) {
            return;
        }
        respawnSession(server.runtime.world(), session);
    }

    void respawnSession(World world, ClientSession session) {
        clearActiveItemUse(session);
        server.containers.closeForPlayer(session, "Player respawned");
        Vec3 destination = resolveRespawnPoint(world, session);
        session.x = destination.x();
        session.y = destination.y();
        session.z = destination.z();
        session.yaw = 0.0f;
        session.pitch = 0.0f;
        session.health = Protocol.MAX_HEALTH;
        session.food = Protocol.MAX_FOOD;
        session.saturation = 5.0f;
        session.exhaustion = 0.0f;
        session.airSupply = Protocol.MAX_AIR_SUPPLY;
        session.dead = false;
        session.deathHandled = false;
        session.flying = false;
        session.onGround = true;
        session.fallTracker.reset(session.y);
        session.ridingEntityId = 0;
        session.ridingSeat = 0;
        session.mountRevision++;
        session.lastChunk = ServerGeometry.chunkOf(session.x, session.z);
        server.chunks.queueAround(session);
        updateSurvivalBroadcast(session);
        server.playerService.sendInventorySnapshot(session);
        sendEquipmentUpdate(session);
        server.entityInteractions.sendMountUpdate(session);
        server.playerService.broadcast(new Packet.PlayerMove(
                session.playerId, session.x, session.y, session.z, 0.0f, 0.0f), null);
        server.log("Player " + session.username + " (" + session.playerId + ") respawned");
    }

    private Vec3 resolveRespawnPoint(World world, ClientSession session) {
        if (session.hasRespawnPoint) {
            if (world.settings().dimensionId().equals(session.respawnDimension)) {
                Vec3 candidate = new Vec3(session.respawnX, session.respawnY, session.respawnZ);
                if (RespawnPoints.isSafeFeet(world, candidate)) {
                    return candidate;
                }
            }
            clearRespawnPoint(session);
        }
        return new Vec3(ServerConstants.SPAWN_X, server.spawnY, ServerConstants.SPAWN_Z);
    }

    void handleEquipRequest(ClientSession session, Packet.EquipRequest request) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        World world = current.world();
        EquipmentSlot slot = request.slot();
        int inventorySlot = request.inventorySlot();
        if (session.dead) {
            sendEquipmentUpdate(session);
            server.playerService.sendInventorySnapshot(session);
            return;
        }
        ItemStack offered = session.inventory.getStack(inventorySlot);
        ItemStack currentStack = session.equipment.getOrDefault(slot, ItemStack.EMPTY);
        boolean valid = offered.isEmpty()
                ? !currentStack.isEmpty()
                : Equipment.canEquip(world, slot, offered);
        if (!valid) {
            sendEquipmentUpdate(session);
            server.playerService.sendInventorySnapshot(session);
            return;
        }
        List<ItemStack> beforeInventory = session.inventory.snapshot();
        session.equipment.put(slot, offered);
        session.inventory.setStack(inventorySlot, currentStack);
        List<ItemStack> afterInventory = session.inventory.snapshot();
        if (!beforeInventory.equals(afterInventory)) {
            session.inventoryRevision++;
            server.playerService.sendInventorySnapshot(session);
        }
        updateEquipmentBroadcast(session);
    }

    void applyFallDamage(ClientSession session, World world, double amount) {
        if (!world.gameRules().getBoolean("fallDamage")) {
            return;
        }
        int featherFalling = EnchantmentRuntime.level(world,
                session.equipment.getOrDefault(EquipmentSlot.FEET, ItemStack.EMPTY), "feather_falling");
        double reduced = amount * Math.max(0.0, 1.0 - featherFalling * 0.12);
        applyDamage(session, world, reduced, "fall", true);
    }

    void applyDamage(
            ClientSession session, World world, double amount, String reason, boolean bypassArmor) {
        if (!Double.isFinite(amount)) {
            throw new IllegalArgumentException("Damage amount must be finite");
        }
        double incoming = Math.max(0.0, amount);
        if (incoming == 0.0 || session.dead) {
            return;
        }
        double finalDamage = incoming;
        if (!bypassArmor) {
            finalDamage = applyArmor(session, world, incoming);
            String effectReason = reason == null ? "" : reason.toLowerCase(java.util.Locale.ROOT);
            DamageKind kind = effectReason.contains("fire") || effectReason.contains("lava")
                    ? DamageKind.FIRE : DamageKind.GENERIC;
            finalDamage *= 1.0 - EnchantmentRuntime.protectionReduction(
                    world, session.equipment.values(), DamageSource.of(kind));
            int resistance = effectAmplifier(session, "resistance");
            if (resistance > 0) {
                finalDamage *= Math.max(0.2, 1.0 - 0.2 * resistance);
            }
            if (kind == DamageKind.FIRE && effectAmplifier(session, "fire_resistance") > 0) {
                finalDamage *= 0.2;
            }
        }
        session.health = Math.max(0.0, session.health - finalDamage);
        if (session.health <= 0.0) {
            session.health = 0.0;
            session.dead = true;
            handleDeath(session);
        }
        server.log("Player " + session.username + " (" + session.playerId + ") took "
                + finalDamage + " damage (" + reason + "), health=" + session.health);
        updateSurvivalBroadcast(session);
        if (session.dead && world.gameRules().getBoolean("doImmediateRespawn")) {
            respawnSession(world, session);
        }
    }

    private static int effectAmplifier(ClientSession session, String path) {
        int best = 0;
        for (var entry : session.effects.entrySet()) {
            if (entry.getKey().path().equals(path)) {
                best = Math.max(best, entry.getValue().amplifier() + 1);
            }
        }
        return best;
    }

    private void handleDeath(ClientSession session) {
        cancelActiveItemUse(session, "dead", true);
        server.containers.closeForPlayer(session, "Player died");
        server.potions.clearEffects(session, true);
        if (session.deathHandled) {
            return;
        }
        session.deathHandled = true;
        GameRuntime current = server.runtime;
        World world = current == null ? null : current.world();
        if (server.keepInventory() || (world != null && world.gameRules().getBoolean("keepInventory"))) {
            return;
        }
        if (world == null) {
            return;
        }
        List<ItemStack> drops = new ArrayList<>();
        for (ItemStack stack : session.inventory.snapshot()) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = session.equipment.getOrDefault(slot, ItemStack.EMPTY);
            if (!stack.isEmpty()) {
                drops.add(stack);
                session.equipment.put(slot, ItemStack.EMPTY);
            }
        }
        session.inventory.clear();
        session.inventoryRevision++;
        server.playerService.sendInventorySnapshot(session);
        updateEquipmentBroadcast(session);
        if (drops.isEmpty()) {
            return;
        }
        EntityType itemType = itemEntityType(world);
        if (itemType == null) {
            server.log("No item entity type registered for death drops of "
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

    void cancelItemUse(ClientSession session, String reason) {
        cancelActiveItemUse(session, reason, true);
    }

    void clearItemUse(ClientSession session) {
        cancelActiveItemUse(session, "disconnect", false);
    }

    private void clearActiveItemUse(ClientSession session) {
        cancelActiveItemUse(session, "respawn", false);
    }

    private void cancelActiveItemUse(ClientSession session, String reason, boolean sendResult) {
        ActiveItemUse active = session.activeItemUse;
        if (active == null) {
            return;
        }
        active.cancel();
        session.activeItemUse = null;
        if (sendResult) {
            sendItemResult(session, active.sequenceId(), active.hotbarSlot(),
                    UseItemStatus.CANCELLED, active.ticksUsed(),
                    active.requiredTicks(), reason);
        }
    }

    void handleUseItemRequest(ClientSession session, Packet.UseItemRequest request) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        switch (request.action()) {
            case START -> startItemUse(session, request);
            case STOP -> stopItemUse(session, request);
            case THROW -> throwItemUse(session, request);
        }
    }

    private void throwItemUse(ClientSession session, Packet.UseItemRequest request) {
        int slot = request.hotbarSlot();
        GameRuntime current = server.runtime;
        if (current == null) {
            return;
        }
        if (session.dead) {
            sendItemResult(session, request.sequenceId(), slot, UseItemStatus.REJECTED,
                    0, 0, "Player is dead");
            return;
        }
        if (session.activeItemUse != null) {
            sendItemResult(session, request.sequenceId(), slot, UseItemStatus.REJECTED,
                    0, 0, "Another item use is already in progress");
            return;
        }
        ItemStack stack = session.inventory.getStack(slot);
        World world = current.world();
        if (stack.isEmpty() || !PotionRuntime.isThrowable(world, stack.item())) {
            sendItemResult(session, request.sequenceId(), slot, UseItemStatus.REJECTED,
                    0, 0, "Held item is not throwable");
            return;
        }
        double yaw = Math.toRadians(session.yaw);
        double pitch = Math.toRadians(session.pitch);
        Vec3 direction = new Vec3(
                -Math.sin(yaw) * Math.cos(pitch),
                -Math.sin(pitch),
                Math.cos(yaw) * Math.cos(pitch));
        if (!server.potions.throwPotion(session, world, stack, direction)) {
            sendItemResult(session, request.sequenceId(), slot, UseItemStatus.REJECTED,
                    0, 0, "Could not throw item");
            return;
        }
        session.inventory.setStack(slot, stack.shrink(1));
        session.inventoryRevision++;
        server.playerService.sendInventorySnapshot(session);
        sendItemResult(session, request.sequenceId(), slot, UseItemStatus.CONSUMED, 0, 0, "");
    }

    private void startItemUse(ClientSession session, Packet.UseItemRequest request) {
        int slot = request.hotbarSlot();
        if (session.dead) {
            sendItemResult(session, request.sequenceId(), slot, UseItemStatus.REJECTED,
                    0, 0, "Player is dead");
            return;
        }
        if (session.activeItemUse != null) {
            ActiveItemUse active = session.activeItemUse;
            sendItemResult(session, request.sequenceId(), slot, UseItemStatus.REJECTED,
                    active.ticksUsed(), active.requiredTicks(),
                    "Another item use is already in progress");
            return;
        }
        ItemStack stack = session.inventory.getStack(slot);
        GameRuntime current = server.runtime;
        if (!stack.isEmpty() && current != null
                && PotionRuntime.isDrinkable(current.world(), stack.item())) {
            session.activeItemUse = new ActiveItemUse(request.sequenceId(), slot, stack.item());
            sendItemResult(session, request.sequenceId(), slot, UseItemStatus.STARTED,
                    0, PotionRuntime.DRINK_TICKS, "");
            return;
        }
        if (stack.isEmpty() || !stack.item().settings().isConsumable()) {
            sendItemResult(session, request.sequenceId(), slot, UseItemStatus.REJECTED,
                    0, 0, "Held item is not consumable");
            return;
        }
        if (session.food >= Protocol.MAX_FOOD) {
            sendItemResult(session, request.sequenceId(), slot, UseItemStatus.REJECTED,
                    0, stack.item().settings().useDurationTicks(), "Food level is full");
            return;
        }
        Consumables.ConsumableUse use;
        try {
            use = Consumables.begin(stack);
        } catch (IllegalArgumentException | IllegalStateException failure) {
            sendItemResult(session, request.sequenceId(), slot, UseItemStatus.REJECTED,
                    0, 0, failure.getMessage());
            return;
        }
        session.activeItemUse = new ActiveItemUse(request.sequenceId(), slot, use);
        sendItemResult(session, request.sequenceId(), slot, UseItemStatus.STARTED,
                0, use.requiredTicks(), "");
    }

    private void stopItemUse(ClientSession session, Packet.UseItemRequest request) {
        ActiveItemUse active = session.activeItemUse;
        if (active == null || active.sequenceId() != request.sequenceId()
                || active.hotbarSlot() != request.hotbarSlot()) {
            sendItemResult(session, request.sequenceId(), request.hotbarSlot(),
                    UseItemStatus.REJECTED, 0, 0, "No matching active item use");
            return;
        }
        cancelActiveItemUse(session, "released", true);
    }

    private void tickItemUse(ClientSession session) {
        ActiveItemUse active = session.activeItemUse;
        if (active == null) {
            return;
        }
        if (session.dead) {
            cancelActiveItemUse(session, "dead", true);
            return;
        }
        if (active.potion()) {
            tickPotionUse(session, active);
            return;
        }
        Consumables.ConsumableUse use = active.use();
        ItemStack consumedBefore = session.inventory.getStack(active.hotbarSlot());
        Consumables.ConsumeStatus status = use.tick(
                session.inventory, active.hotbarSlot(), !session.dead, session.food);
        switch (status) {
            case IN_PROGRESS -> {
            }
            case CONSUMED -> {
                session.activeItemUse = null;
                session.inventoryRevision++;
                server.playerService.sendInventorySnapshot(session);
                int newFood = Math.min(Protocol.MAX_FOOD, session.food + use.nutrition());
                session.food = newFood;
                session.saturation = Math.min(newFood, session.saturation + use.saturation());
                sendItemResult(session, active.sequenceId(), active.hotbarSlot(),
                        UseItemStatus.CONSUMED, use.ticksUsed(), use.requiredTicks(), "");
                updateSurvivalBroadcast(session);
                if (!consumedBefore.isEmpty() && server.runtime != null) {
                    var itemId = server.runtime.registries().registry(Registries.ITEM)
                            .keyOf(consumedBefore.item()).map(key -> key.location()).orElse(null);
                    if (itemId != null) {
                        server.playerService.triggerAdvancements(
                                session, dev.modvoxel.api.gameplay.Advancement.Trigger.CONSUMED_ITEM,
                                itemId, 1);
                        server.playerService.triggerInventoryAdvancements(session);
                    }
                }
            }
            case FULL -> {
                session.activeItemUse = null;
                sendItemResult(session, active.sequenceId(), active.hotbarSlot(),
                        UseItemStatus.FULL, use.ticksUsed(), use.requiredTicks(),
                        "Food level is full");
            }
            case CANCELLED -> {
                session.activeItemUse = null;
                sendItemResult(session, active.sequenceId(), active.hotbarSlot(),
                        UseItemStatus.CANCELLED, use.ticksUsed(), use.requiredTicks(),
                        "Item use canceled");
            }
        }
    }

    private void tickPotionUse(ClientSession session, ActiveItemUse active) {
        GameRuntime current = server.runtime;
        if (current == null) {
            return;
        }
        World world = current.world();
        ItemStack stack = session.inventory.getStack(active.hotbarSlot());
        if (stack.isEmpty() || stack.item() != active.potionItem()) {
            session.activeItemUse = null;
            sendItemResult(session, active.sequenceId(), active.hotbarSlot(),
                    UseItemStatus.CANCELLED, active.ticksUsed(), active.requiredTicks(),
                    "Item use canceled");
            return;
        }
        active.advancePotion();
        if (active.ticksUsed() < active.requiredTicks()) {
            return;
        }
        session.activeItemUse = null;
        session.inventory.setStack(active.hotbarSlot(), stack.shrink(1));
        session.inventoryRevision++;
        server.playerService.sendInventorySnapshot(session);
        server.potions.applyPotion(session, world, stack, 1, 0);
        sendItemResult(session, active.sequenceId(), active.hotbarSlot(),
                UseItemStatus.CONSUMED, active.ticksUsed(), active.requiredTicks(), "");
        updateSurvivalBroadcast(session);
        var itemId = current.registries().registry(Registries.ITEM)
                .keyOf(stack.item()).map(key -> key.location()).orElse(null);
        if (itemId != null) {
            server.playerService.triggerAdvancements(
                    session, dev.modvoxel.api.gameplay.Advancement.Trigger.CONSUMED_ITEM,
                    itemId, 1);
            server.playerService.triggerInventoryAdvancements(session);
        }
    }

    void handleUseBlockRequest(ClientSession session, Packet.UseBlockRequest request) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        BlockPos position = request.position();
        if (session.dead) {
            sendBlockUseResult(session, request, false, "Player is dead");
            return;
        }
        World world = current.world();
        if (!ServerGeometry.withinCoordinates(position) || !world.containsY(position.y())) {
            sendBlockUseResult(session, request, false, "Target is outside world bounds");
            return;
        }
        if (!ServerGeometry.withinReach(session, position)) {
            sendBlockUseResult(session, request, false, "Target is out of reach");
            return;
        }
        BlockState state = world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
        if (state == null) {
            sendBlockUseResult(session, request, false, "Target block is not loaded");
            return;
        }
        if (RespawnPoints.isBed(world, position)) {
            Optional<Vec3> point = RespawnPoints.bedRespawnPoint(world, position);
            if (point.isEmpty()) {
                sendBlockUseResult(session, request, false, "Bed is obstructed");
                return;
            }
            Vec3 feet = point.get();
            setRespawnPoint(session, new PlayerRespawnPoint(
                    world.settings().dimensionId(), feet.x(), feet.y(), feet.z()));
            cancelItemUse(session, "block_use");
            sendBlockUseResult(session, request, true, "");
            return;
        }
        List<ItemStack> before = session.inventory.snapshot();
        boolean used;
        try {
            used = BlockActions.useBlock(
                    world, world.events(), session.inventory, session.heldSlot, position);
        } catch (RuntimeException failure) {
            server.log("Block use failed for " + DedicatedServer.remoteName(session)
                    + ": " + failure);
            sendBlockUseResult(session, request, false, "Block use failed");
            return;
        }
        List<ItemStack> after = session.inventory.snapshot();
        if (!before.equals(after)) {
            session.inventoryRevision++;
            server.playerService.sendInventorySnapshot(session);
        }
        sendBlockUseResult(session, request, used, used ? "" : "Block has no use action");
    }

    private void sendBlockUseResult(
            ClientSession session, Packet.UseBlockRequest request, boolean accepted, String reason) {
        session.sendPacket(new Packet.UseBlockResult(
                request.sequenceId(), accepted, reason == null ? "" : reason));
    }

    private double applyArmor(ClientSession session, World world, double amount) {
        int armorPoints = 0;
        double toughness = 0.0;
        int equippedPieces = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = session.equipment.getOrDefault(slot, ItemStack.EMPTY);
            if (stack.isEmpty()) {
                continue;
            }
            int points = stack.item().settings().armorPoints();
            if (points <= 0) {
                continue;
            }
            armorPoints += points;
            toughness += stack.item().settings().armorToughness();
            equippedPieces++;
        }
        if (equippedPieces == 0 || armorPoints <= 0) {
            return amount;
        }
        double divisor = 2.0 + toughness / 4.0;
        double effectiveArmor = Math.max(
                armorPoints * 0.2,
                Math.min(20.0, armorPoints - amount / divisor));
        double reduced = Math.max(0.0, amount * (1.0 - effectiveArmor / 25.0));

        int durabilityDamage = Math.max(1, (int) Math.floor(amount / 4.0));
        boolean equipmentChanged = false;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = session.equipment.getOrDefault(slot, ItemStack.EMPTY);
            if (stack.isEmpty() || stack.item().settings().armorPoints() <= 0) {
                continue;
            }
            if (stack.item().maxDamage() <= 0) {
                continue;
            }
            int newDamage = stack.damage() + durabilityDamage;
            session.equipment.put(slot, newDamage > stack.item().maxDamage()
                    ? ItemStack.EMPTY : stack.withDamage(newDamage));
            equipmentChanged = true;
        }
        if (equipmentChanged) {
            updateEquipmentBroadcast(session);
        }
        return reduced;
    }

    void tickPlayersSurvival(World world, long currentTick) {
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            if (session.dead) {
                continue;
            }
            tickItemUse(session);
            if (session.dead) {
                continue;
            }
            boolean changed = false;
            if (session.exhaustion >= 4.0f) {
                while (session.exhaustion >= 4.0f) {
                    session.exhaustion -= 4.0f;
                    if (session.saturation > 0.0f) {
                        session.saturation = Math.max(0.0f, session.saturation - 1.0f);
                    } else if (session.food > 0) {
                        session.food--;
                    }
                }
                changed = true;
            }
            if (currentTick > 0 && currentTick % 80 == 0) {
                if (world.gameRules().getBoolean("naturalRegeneration")
                        && session.food >= 18 && session.health < Protocol.MAX_HEALTH) {
                    session.health = Math.min(Protocol.MAX_HEALTH, session.health + 1.0);
                    session.exhaustion = Math.min(
                            ServerConstants.MAX_EXHAUSTION, session.exhaustion + 1.0f);
                    changed = true;
                } else if (session.food == 0) {
                    applyDamage(session, world, 1.0, "starvation", true);
                    if (session.dead) {
                        continue;
                    }
                }
            }
            if (ServerGeometry.isHeadSubmerged(world, session)) {
                if (session.airSupply > 0) {
                    session.airSupply--;
                    changed = true;
                } else if (currentTick > 0 && currentTick % 20 == 0
                        && world.gameRules().getBoolean("drowningDamage")) {
                    applyDamage(session, world, 2.0, "drowning", true);
                    if (session.dead) {
                        continue;
                    }
                }
            } else if (session.airSupply < Protocol.MAX_AIR_SUPPLY) {
                session.airSupply = Math.min(
                        Protocol.MAX_AIR_SUPPLY, session.airSupply + 5);
                changed = true;
            }
            if (changed) {
                updateSurvivalBroadcast(session);
            }
        }
    }
}
