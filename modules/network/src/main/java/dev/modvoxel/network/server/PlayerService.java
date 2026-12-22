package dev.modvoxel.network.server;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.gameplay.Advancement;
import dev.modvoxel.engine.advancement.PlayerProgress;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.survival.FallDamage;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.ChunkCodec;
import dev.modvoxel.network.protocol.ContentFingerprint;
import dev.modvoxel.network.protocol.InventoryCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.WireBlockState;
import dev.modvoxel.network.protocol.WireSlot;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 刻-线程拥有的玩家生命周期和会话行为：登录、加入/离开广播、移动、聊天、保活响应、持有-槽位更改和权威库存快照交付。
 */
final class PlayerService {

    private final DedicatedServer server;
    private long nextPlayerId = 1;
    private long keepaliveTokenCounter;

    PlayerService(DedicatedServer server) {
        this.server = server;
    }

    ClientSession requirePlayer(long playerId) {
        ClientSession session = server.players.get(playerId);
        if (session == null) {
            throw new IllegalArgumentException("Player " + playerId + " is not online");
        }
        return session;
    }

    void handleHello(ClientSession session, Packet.Hello hello) {
        GameRuntime current = server.runtime;
        if (session.loggedIn || current == null) {
            return;
        }
        if (hello.protocolVersion() != Protocol.VERSION) {
            rejectLogin(session, "Incompatible protocol version: server supports "
                    + Protocol.VERSION + ", client requested " + hello.protocolVersion());
            return;
        }
        if (!PlayerNames.isValid(hello.username())) {
            rejectLogin(session, "Invalid username: must be 1..16 printable characters without whitespace");
            return;
        }
        if (server.isBanned(hello.username())) {
            rejectLogin(session, "You are banned from this server");
            return;
        }
        if (server.whitelistEnabled() && !server.isWhitelisted(hello.username())) {
            rejectLogin(session, "You are not whitelisted on this server");
            return;
        }
        if (server.serverContentFingerprint == null
                || !server.serverContentFingerprint.equals(hello.contentFingerprint())) {
            int blockCount = current.registries().registry(Registries.BLOCK).size();
            int itemCount = current.registries().registry(Registries.ITEM).size();
            String prefix = server.serverContentFingerprint == null ? "unknown"
                    : ContentFingerprint.prefix(server.serverContentFingerprint);
            rejectLogin(session, "Content mismatch: client fingerprint does not match server (server "
                    + prefix + "..., blocks=" + blockCount + ", items=" + itemCount
                    + ", registries=" + ContentFingerprint.registryCount() + ")");
            return;
        }
        for (ClientSession existing : server.players.values()) {
            if (existing.username.equalsIgnoreCase(hello.username())) {
                rejectLogin(session, "Username is already in use");
                return;
            }
        }
        if (server.loggedInCount.get() >= server.config().maxPlayers()) {
            rejectLogin(session, "Server is full (" + server.config().maxPlayers() + " players)");
            return;
        }
        World world = current.world();
        long playerId = nextPlayerId++;
        long now = System.nanoTime();
        session.playerId = playerId;
        session.username = hello.username();
        SavedPlayer saved = server.persistence.takeSaved(hello.username());
        if (saved != null) {
            applySavedPlayer(session, saved);
        } else {
            session.x = ServerConstants.SPAWN_X;
            session.y = server.spawnY;
            session.z = ServerConstants.SPAWN_Z;
            session.yaw = 0.0f;
            session.pitch = 0.0f;
            session.heldSlot = 0;
            session.health = Protocol.MAX_HEALTH;
            session.food = Protocol.MAX_FOOD;
            session.saturation = 5.0f;
            session.exhaustion = 0.0f;
            session.airSupply = Protocol.MAX_AIR_SUPPLY;
            session.dead = false;
            session.deathHandled = false;
            session.flying = false;
            session.onGround = true;
            session.activeItemUse = null;
            session.hasRespawnPoint = false;
            session.respawnDimension = null;
            session.respawnRevision = 0;
            session.inventoryRevision = 0;
            session.survivalRevision = 0;
            session.equipmentRevision = 0;
            session.experience = 0L;
            session.experienceRevision = 0;
            session.effects.clear();
            session.effectsRevision = 0;
            session.openTradeId = 0L;
            session.tradeSelectedOffer = -1;
            session.raidsWon = 0;
            session.fallTracker.reset(session.y);
            session.ridingEntityId = 0;
            session.ridingSeat = 0;
            session.mountRevision = 0;
        }
        if (saved != null) {
            session.activeItemUse = null;
            session.fallTracker.reset(session.y);
            session.ridingEntityId = 0;
            session.ridingSeat = 0;
            session.mountRevision = 0;
        }
        session.lastActivityNanos = now;
        session.lastKeepaliveSentNanos = now;
        session.awaitingKeepalive = false;
        session.loggedIn = true;
        session.lastChunk = ServerGeometry.chunkOf(session.x, session.z);
        session.lastBroadcastSurvival = session.currentSurvival();
        server.players.put(playerId, session);
        server.loggedInCount.incrementAndGet();
        server.log("Player " + session.username + " (" + playerId + ") joined"
                + (saved != null ? " (restored saved data)" : ""));

        if (!session.sendPacket(new Packet.LoginAccepted(
                playerId, world.seed(), world.settings().dimensionId(),
                ServerConstants.SPAWN_X, server.spawnY, ServerConstants.SPAWN_Z))) {
            removeSession(session, "Connection lost", false);
            return;
        }
        if (!sendInventorySnapshot(session)) {
            removeSession(session, "Connection lost", false);
            return;
        }
        server.survival.sendEquipmentUpdate(session);
        server.survival.sendSurvivalUpdate(session);
        server.survival.sendRespawnPointUpdate(session);
        server.entityInteractions.sendMountUpdate(session);
        sendStateSync(session);
        for (ClientSession existing : new ArrayList<>(server.players.values())) {
            if (existing == session) {
                continue;
            }
            session.sendPacket(new Packet.PlayerJoin(
                    existing.playerId, existing.username, existing.x, existing.y, existing.z,
                    existing.yaw, existing.pitch));
            session.sendPacket(new Packet.PlayerSurvivalUpdate(
                    existing.playerId, existing.survivalRevision,
                    existing.health, existing.food, existing.saturation, existing.exhaustion,
                    existing.airSupply, existing.dead));
        }
        broadcast(new Packet.PlayerJoin(
                playerId, session.username, session.x, session.y, session.z,
                session.yaw, session.pitch), session);
        server.survival.broadcastSurvival(session, true);
        server.survival.broadcastEquipment(session, true);
        server.chunks.queueAround(session);
        server.chunks.drainPending(session, ServerConstants.CHUNKS_PER_TICK);
        server.entities.syncVisibleEntities(session);
        triggerVisitedLocation(session);
    }

    void sendStateSync(ClientSession session) {
        GameRuntime current = server.runtime;
        if (current == null) {
            return;
        }
        session.sendPacket(new Packet.CommandCatalog(
                server.commandCatalogRevision, server.commandService.catalog()));
        session.sendPacket(new Packet.GameRuleUpdate(
                server.gameRuleRevision, current.world().gameRules().snapshot()));
        sendWorldTime(session);
        sendAdvancementSnapshot(session);
        server.experience.sendExperienceUpdate(session);
        server.potions.sendEffectsSnapshot(session);
        server.raids.sendSnapshot(session);
    }

    void sendWorldTime(ClientSession session) {
        GameRuntime current = server.runtime;
        if (current == null) {
            return;
        }
        dev.modvoxel.engine.world.World world = current.world();
        session.sendPacket(new Packet.WorldTimeUpdate(
                world.timeOfDay(), world.weather().name(), world.weatherTicksRemaining()));
    }

    void broadcastWorldTime() {
        GameRuntime current = server.runtime;
        if (current == null) {
            return;
        }
        dev.modvoxel.engine.world.World world = current.world();
        broadcast(new Packet.WorldTimeUpdate(
                world.timeOfDay(), world.weather().name(), world.weatherTicksRemaining()), null);
    }

    void broadcastGameRules() {
        GameRuntime current = server.runtime;
        if (current == null) {
            return;
        }
        broadcast(new Packet.GameRuleUpdate(
                server.gameRuleRevision, current.world().gameRules().snapshot()), null);
    }

    void sendAdvancementSnapshot(ClientSession session) {
        session.sendPacket(new Packet.AdvancementSnapshot(
                session.advancementRevision, List.copyOf(session.advancements.completed())));
    }

    /** 触发条件并把新解锁的进度同步/奖励给会话。 */
    List<Advancement> triggerAdvancements(
            ClientSession session,
            Advancement.Trigger trigger,
            ResourceLocation target,
            int amount) {
        if (server.advancements == null || session.advancements.isEmpty() && amount <= 0) {
            return List.of();
        }
        List<Advancement> unlocked = server.advancements.trigger(
                session.advancements, trigger, target, amount);
        applyAdvancementUnlocks(session, unlocked);
        return unlocked;
    }

    void applyAdvancementUnlocks(ClientSession session, List<Advancement> unlocked) {
        if (unlocked.isEmpty()) {
            return;
        }
        GameRuntime current = server.runtime;
        if (current == null) {
            return;
        }
        boolean inventoryChanged = false;
        for (Advancement advancement : unlocked) {
            session.advancementRevision++;
            session.sendPacket(new Packet.AdvancementUpdate(
                    session.advancementRevision, advancement.id(), true));
            session.sendPacket(new Packet.CommandFeedback(
                    true, "Unlocked advancement [" + advancement.title() + "]"));
            broadcast(new Packet.ChatMessage(
                    "Advancements",
                    session.username + " has made the advancement [" + trimChat(advancement.title()) + "]"),
                    null);
            List<ItemStack> rewards;
            try {
                rewards = server.advancements.rewardStacks(advancement, current.registries());
            } catch (RuntimeException failure) {
                rewards = List.of();
            }
            for (ItemStack reward : rewards) {
                ItemStack remainder = session.inventory.insert(reward);
                if (!remainder.isEmpty()) {
                    var itemType = current.registries().registry(Registries.ENTITY_TYPE)
                            .get(ResourceLocation.of("modvoxel.base", "item")).orElse(null);
                    if (itemType != null) {
                        ItemDrops.spawn(current.world(), itemType,
                                new dev.modvoxel.api.math.Vec3(session.x, session.y + 1.0, session.z),
                                remainder, 10);
                    }
                }
                inventoryChanged = true;
            }
            if (advancement.experience() > 0) {
                server.experience.grantExperience(session, current.world(), advancement.experience());
                session.sendPacket(new Packet.CommandFeedback(
                        true, "Received " + advancement.experience() + " experience"));
            }
        }
        if (inventoryChanged) {
            session.inventoryRevision++;
            sendInventorySnapshot(session);
        }
    }

    private static String trimChat(String text) {
        if (text.length() <= 200) {
            return text;
        }
        return text.substring(0, 197) + "...";
    }

    void triggerInventoryAdvancements(ClientSession session) {
        if (session.advancementInventoryGuard || server.advancements == null
                || server.runtime == null) {
            return;
        }
        session.advancementInventoryGuard = true;
        try {
            List<Advancement> all = new ArrayList<>();
            var items = server.runtime.registries().registry(Registries.ITEM);
            for (ItemStack stack : session.inventory.snapshot()) {
                if (stack.isEmpty()) {
                    continue;
                }
                ResourceLocation itemId = items.keyOf(stack.item()).map(key -> key.location()).orElse(null);
                if (itemId == null) {
                    continue;
                }
                all.addAll(server.advancements.trigger(
                        session.advancements, Advancement.Trigger.INVENTORY_CHANGED, itemId, stack.count()));
            }
            applyAdvancementUnlocks(session, all);
        } finally {
            session.advancementInventoryGuard = false;
        }
    }

    void triggerVisitedLocation(ClientSession session) {
        GameRuntime current = server.runtime;
        if (current == null || server.advancements == null) {
            return;
        }
        dev.modvoxel.engine.world.World world = current.world();
        ResourceLocation dimensionId = world.settings().dimensionId();
        triggerAdvancements(session, Advancement.Trigger.ENTERED_DIMENSION, dimensionId, 1);
        Biome biome = world.biomeAt((int) Math.floor(session.x), (int) Math.floor(session.z));
        ResourceLocation biomeId = current.registries().registry(Registries.BIOME)
                .keyOf(biome).map(key -> key.location()).orElse(null);
        if (biomeId != null) {
            triggerAdvancements(session, Advancement.Trigger.VISITED_BIOME, biomeId, 1);
        }
    }

    private void applySavedPlayer(ClientSession session, SavedPlayer saved) {
        session.x = saved.x();
        session.y = saved.y();
        session.z = saved.z();
        session.yaw = saved.yaw();
        session.pitch = saved.pitch();
        session.heldSlot = saved.heldSlot();
        for (int slot = 0; slot < saved.inventory().size(); slot++) {
            session.inventory.setStack(slot, saved.inventory().get(slot));
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            session.equipment.put(slot, saved.equipment().getOrDefault(slot, ItemStack.EMPTY));
        }
        PlayerSurvival survival = saved.survival();
        session.health = survival.health();
        session.food = survival.food();
        session.saturation = survival.saturation();
        session.exhaustion = survival.exhaustion();
        session.airSupply = survival.airSupply();
        session.dead = survival.dead();
        session.deathHandled = survival.dead();
        session.flying = false;
        session.onGround = true;
        session.advancements.clear();
        session.advancementRevision = 0;
        server.advancements.restore(session.advancements, saved.advancements());
        PlayerRespawnPoint respawnPoint = saved.respawnPoint();
        session.hasRespawnPoint = respawnPoint != null;
        session.respawnDimension = respawnPoint == null ? null : respawnPoint.dimensionId();
        session.respawnX = respawnPoint == null ? 0.0 : respawnPoint.x();
        session.respawnY = respawnPoint == null ? 0.0 : respawnPoint.y();
        session.respawnZ = respawnPoint == null ? 0.0 : respawnPoint.z();
        session.respawnRevision = 0;
        session.inventoryRevision = 0;
        session.survivalRevision = 0;
        session.equipmentRevision = 0;
        session.experience = saved.experience();
        session.experienceRevision = 0;
        session.effects.clear();
        session.effects.putAll(saved.effects());
        session.effectsRevision = 0;
        session.openTradeId = 0L;
        session.tradeSelectedOffer = -1;
        session.raidsWon = saved.raidsWon();
    }

    private void rejectLogin(ClientSession session, String reason) {
        server.log("Rejecting login: " + reason);
        server.allSessions.remove(session);
        session.sendAndClose(new Packet.LoginRejected(reason));
    }

    void handleMove(ClientSession session, Packet.ClientMove move) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        if (session.ridingEntityId != 0) {
            // 骑乘时位置由载具座位决定；客户端移动包不改变权威状态。
            return;
        }
        World world = current.world();
        if (Math.abs(move.x()) > Protocol.MAX_WORLD_COORDINATE
                || Math.abs(move.z()) > Protocol.MAX_WORLD_COORDINATE
                || move.y() < world.minY()
                || move.y() >= world.maxYExclusive()
                || move.pitch() < -90.0f
                || move.pitch() > 90.0f) {
            protocolViolation(session, "Invalid movement position or rotation");
            return;
        }
        if (move.onGround() && move.flying()) {
            protocolViolation(session, "Invalid movement flags: onGround and flying");
            return;
        }
        double dx = move.x() - session.x;
        double dz = move.z() - session.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        session.x = move.x();
        session.y = move.y();
        session.z = move.z();
        session.yaw = move.yaw();
        session.pitch = move.pitch();
        boolean grounded = ServerGeometry.hasSupportAt(world, session.x, session.y, session.z);
        session.onGround = grounded;
        session.flying = move.flying();
        if (!session.dead && Double.isFinite(horizontal) && horizontal > 0.0
                && horizontal <= ServerConstants.MAX_MOVEMENT_EXHAUSTION_DISTANCE) {
            session.exhaustion = Math.min(
                    ServerConstants.MAX_EXHAUSTION,
                    session.exhaustion + (float) horizontal * ServerConstants.EXHAUSTION_PER_BLOCK);
        }
        if (!session.dead) {
            boolean protectedFall = session.flying
                    || ServerGeometry.isFallProtected(world, session.x, session.y, session.z);
            double fallDistance = session.fallTracker.observe(
                    session.y, grounded, protectedFall);
            double fallDamage = FallDamage.damageFor(fallDistance);
            if (fallDamage > 0.0) {
                server.survival.applyFallDamage(session, world, fallDamage);
            }
        }
        broadcast(new Packet.PlayerMove(
                session.playerId, move.x(), move.y(), move.z(), move.yaw(), move.pitch()), session);
        ChunkPos chunk = ServerGeometry.chunkOf(session.x, session.z);
        if (!chunk.equals(session.lastChunk)) {
            session.lastChunk = chunk;
            server.chunks.queueAround(session);
            server.playerService.triggerVisitedLocation(session);
        }
    }

    void handleChat(ClientSession session, Packet.ChatSend chat) {
        if (!session.loggedIn) {
            return;
        }
        if (chat.message().isBlank()) {
            protocolViolation(session, "Empty chat message");
            return;
        }
        if (chat.message().startsWith("/")) {
            server.commandService.handle(session, chat.message());
            return;
        }
        broadcast(new Packet.ChatMessage(session.username, chat.message()), null);
    }

    void handleKeepaliveResponse(ClientSession session, Packet.KeepaliveResponse response) {
        if (!session.loggedIn) {
            return;
        }
        if (!session.awaitingKeepalive || response.token() != session.pendingKeepaliveToken) {
            protocolViolation(session, "Unexpected keepalive token");
            return;
        }
        session.awaitingKeepalive = false;
    }

    void updateKeepalives() {
        long now = System.nanoTime();
        long intervalNanos = TimeUnit.MILLISECONDS.toNanos(server.config().keepaliveIntervalMillis());
        long timeoutNanos = TimeUnit.MILLISECONDS.toNanos(server.config().keepaliveTimeoutMillis());
        for (ClientSession session : List.copyOf(server.allSessions)) {
            if (!session.loggedIn && now - session.createdNanos > timeoutNanos) {
                server.allSessions.remove(session);
                server.log("Closing idle unauthenticated connection");
                session.sendAndClose(new Packet.Disconnect("Login timed out"));
            }
        }
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            if (now - session.lastActivityNanos > timeoutNanos) {
                removeSession(session, "Timed out after "
                        + server.config().keepaliveTimeoutMillis() + " ms", true);
                continue;
            }
            if (now - session.lastKeepaliveSentNanos >= intervalNanos) {
                long token = ++keepaliveTokenCounter;
                session.pendingKeepaliveToken = token;
                session.awaitingKeepalive = true;
                session.lastKeepaliveSentNanos = now;
                if (!session.sendPacket(new Packet.KeepaliveRequest(token))) {
                    removeSession(session, "Connection lost", false);
                }
            }
        }
    }

    boolean sendInventorySnapshot(ClientSession session) {
        GameRuntime current = server.runtime;
        if (current == null) {
            return false;
        }
        List<WireSlot> slots;
        try {
            slots = InventoryCodec.toWire(current.registries(), session.inventory.snapshot());
        } catch (ProtocolException failure) {
            server.log("Failed to encode inventory snapshot: " + failure.getMessage());
            return false;
        }
        return session.sendPacket(new Packet.InventorySnapshot(
                session.inventoryRevision, session.heldSlot, slots));
    }

    void syncInventoryAfterEdit(ClientSession session, List<ItemStack> before) {
        List<ItemStack> after = session.inventory.snapshot();
        if (before.equals(after)) {
            return;
        }
        session.inventoryRevision++;
        sendInventorySnapshot(session);
        triggerInventoryAdvancements(session);
    }

    void handleHeldSlot(ClientSession session, Packet.HeldSlot held) {
        if (!session.loggedIn || server.runtime == null) {
            return;
        }
        if (session.activeItemUse != null
                && session.activeItemUse.hotbarSlot() != held.index()) {
            server.survival.cancelItemUse(session, "slot_changed");
        }
        session.heldSlot = held.index();
        session.inventoryRevision++;
        broadcast(new Packet.HeldSlotUpdate(
                session.playerId, session.inventoryRevision, held.index()), null);
    }

    void broadcastBlockChange(BlockPos position, BlockState state) {
        GameRuntime current = server.runtime;
        if (current == null) {
            return;
        }
        WireBlockState wire;
        try {
            wire = ChunkCodec.toWire(current.registries(), state);
        } catch (ProtocolException failure) {
            server.log("Failed to encode block change at " + position + ": " + failure.getMessage());
            return;
        }
        broadcast(new Packet.BlockChange(position.x(), position.y(), position.z(), wire), null);
    }

    void broadcast(Packet packet, ClientSession exclude) {
        for (ClientSession session : server.players.values()) {
            if (session != exclude) {
                session.sendPacket(packet);
            }
        }
    }

    void protocolViolation(ClientSession session, String reason) {
        server.log("Protocol violation from " + DedicatedServer.remoteName(session) + ": " + reason);
        removeSession(session, reason, true);
    }

    void handleSessionClosed(ClientSession session) {
        if (server.players.get(session.playerId) == session) {
            removeSession(session, null, false);
        } else {
            server.allSessions.remove(session);
            session.closeNow();
        }
    }

    void removeSession(ClientSession session, String reason, boolean notifyClient) {
        if (session.loggedIn) {
            server.survival.clearItemUse(session);
            server.potions.clearEffects(session, false);
            server.merchants.detachSilently(session);
            server.containers.detachSilently(session);
            server.persistence.record(session);
            session.visibleEntities.clear();
            session.loggedIn = false;
            server.players.remove(session.playerId, session);
            server.loggedInCount.decrementAndGet();
            server.log("Player " + session.username + " (" + session.playerId + ") left"
                    + (reason == null ? "" : ": " + reason));
            broadcast(new Packet.PlayerLeave(session.playerId), null);
        }
        server.allSessions.remove(session);
        if (notifyClient && reason != null) {
            session.sendAndClose(new Packet.Disconnect(reason));
        } else {
            session.closeNow();
        }
    }
}
