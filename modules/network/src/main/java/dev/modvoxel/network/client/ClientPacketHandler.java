package dev.modvoxel.network.client;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.network.protocol.ChunkCodec;
import dev.modvoxel.network.protocol.InventoryCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.WireSlot;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 按数据包顺序将传入的服务端数据包应用于客户端状态存储，并在释放状态锁后在读取器线程上调用监听器回调。
 */
final class ClientPacketHandler {

    private final NetworkClient client;
    private final ClientStateStore store;
    private final RegistryAccess registries;
    private final ClientListener listener;
    private final CompletableFuture<Void> loginFuture;

    ClientPacketHandler(
            NetworkClient client,
            ClientStateStore store,
            RegistryAccess registries,
            ClientListener listener,
            CompletableFuture<Void> loginFuture) {
        this.client = client;
        this.store = store;
        this.registries = registries;
        this.listener = listener;
        this.loginFuture = loginFuture;
    }

    /**
     * 适用 1 数据包。
     *
     * @return 读取器循环应停止或 {@code null} 继续时的断开连接原因
     * @throws ProtocolException 无效的数据包排序或负载语义
     */
    String handlePacket(Packet packet) throws ProtocolException {
        if (packet instanceof Packet.LoginAccepted accepted) {
            if (store.isConnected()) {
                throw new ProtocolException("Duplicate LoginAccepted packet");
            }
            synchronized (store.lock) {
                store.connected = true;
                store.everConnected = true;
                store.playerId = accepted.playerId();
                store.seed = accepted.seed();
                store.dimensionId = accepted.dimensionId();
                store.spawnX = accepted.spawnX();
                store.spawnY = accepted.spawnY();
                store.spawnZ = accepted.spawnZ();
                store.mountedVehicleId = 0;
                store.mountSeat = 0;
                store.lock.notifyAll();
            }
            loginFuture.complete(null);
            return null;
        }
        if (packet instanceof Packet.LoginRejected rejected) {
            loginFuture.completeExceptionally(new LoginRejectedException(rejected.reason()));
            return "Login rejected: " + rejected.reason();
        }
        if (packet instanceof Packet.KeepaliveRequest request) {
            if (!store.isConnected()) {
                throw new ProtocolException("KeepaliveRequest before login");
            }
            try {
                client.sendPacket(new Packet.KeepaliveResponse(request.token()));
            } catch (IOException failure) {
                return "Keepalive write failed: " + failure.getMessage();
            }
            return null;
        }
        if (packet instanceof Packet.Disconnect disconnect) {
            return disconnect.reason();
        }
        if (!store.isConnected()) {
            throw new ProtocolException(
                    "Unexpected packet before login: " + packet.getClass().getSimpleName());
        }
        if (packet instanceof Packet.ChunkData data) {
            ChunkColumn column = ChunkCodec.decode(data, registries);
            synchronized (store.lock) {
                ChunkPos position = column.position();
                if (!store.chunks.containsKey(position)
                        && store.chunks.size() >= ClientStateStore.MAX_CACHED_CHUNKS) {
                    Iterator<ChunkPos> iterator = store.chunks.keySet().iterator();
                    if (iterator.hasNext()) {
                        iterator.next();
                        iterator.remove();
                    }
                }
                store.chunks.put(position, column);
                store.lock.notifyAll();
            }
            deliver(() -> listener.onChunkReceived(column));
            return null;
        }
        if (packet instanceof Packet.BlockChange change) {
            Registry<Block> blocks = registries.registry(Registries.BLOCK);
            BlockState state = ChunkCodec.resolve(blocks, change.state());
            BlockPos position = new BlockPos(change.x(), change.y(), change.z());
            synchronized (store.lock) {
                putBlockChangeLocked(position, state);
                store.lock.notifyAll();
            }
            deliver(() -> listener.onBlockChanged(position, state));
            return null;
        }
        if (packet instanceof Packet.PlayerJoin join) {
            RemotePlayer player = new RemotePlayer(
                    join.playerId(), join.username(), join.x(), join.y(), join.z(), join.yaw(), join.pitch());
            Map<Long, RemotePlayer> snapshot;
            synchronized (store.lock) {
                store.players.put(join.playerId(), player);
                snapshot = Map.copyOf(store.players);
                store.lock.notifyAll();
            }
            deliver(() -> listener.onPlayersChanged(snapshot));
            return null;
        }
        if (packet instanceof Packet.PlayerLeave leave) {
            Map<Long, RemotePlayer> snapshot = null;
            synchronized (store.lock) {
                store.playerSurvival.remove(leave.playerId());
                if (store.players.remove(leave.playerId()) != null) {
                    snapshot = Map.copyOf(store.players);
                    store.lock.notifyAll();
                }
            }
            if (snapshot != null) {
                Map<Long, RemotePlayer> finalSnapshot = snapshot;
                deliver(() -> listener.onPlayersChanged(finalSnapshot));
            }
            return null;
        }
        if (packet instanceof Packet.PlayerMove move) {
            Map<Long, RemotePlayer> snapshot = null;
            synchronized (store.lock) {
                RemotePlayer existing = store.players.get(move.playerId());
                if (existing != null) {
                    store.players.put(move.playerId(), new RemotePlayer(
                            move.playerId(), existing.username(), move.x(), move.y(), move.z(),
                            move.yaw(), move.pitch()));
                    snapshot = Map.copyOf(store.players);
                    store.lock.notifyAll();
                }
            }
            if (snapshot != null) {
                Map<Long, RemotePlayer> finalSnapshot = snapshot;
                deliver(() -> listener.onPlayersChanged(finalSnapshot));
            }
            return null;
        }
        if (packet instanceof Packet.PlayerExperienceUpdate update) {
            if (update.playerId() == store.playerId) {
                synchronized (store.lock) {
                    if (update.revision() < store.experienceRevision) {
                        throw new ProtocolException("Stale experience revision " + update.revision()
                                + " (current " + store.experienceRevision + ")");
                    }
                    store.experienceRevision = update.revision();
                    store.experienceTotal = update.total();
                    store.experienceLevel = update.level();
                    store.experienceProgress = update.progress();
                    store.experienceRequiredForNext = update.requiredForNext();
                    store.lock.notifyAll();
                }
            }
            deliver(() -> listener.onExperienceChanged(
                    update.playerId(), update.total(), update.level(), update.progress(),
                    update.requiredForNext()));
            return null;
        }
        if (packet instanceof Packet.PlayerEffectsUpdate update) {
            List<ClientState.EffectState> states = new ArrayList<>(update.effects().size());
            for (Packet.PlayerEffectsUpdate.EffectEntry entry : update.effects()) {
                states.add(new ClientState.EffectState(
                        entry.effectId(), entry.durationTicks(), entry.amplifier(),
                        entry.ambient(), entry.showParticles()));
            }
            List<ClientState.EffectState> immutable = List.copyOf(states);
            if (update.playerId() == store.playerId) {
                synchronized (store.lock) {
                    if (update.revision() < store.effectsRevision) {
                        throw new ProtocolException("Stale effects revision " + update.revision()
                                + " (current " + store.effectsRevision + ")");
                    }
                    store.effectsRevision = update.revision();
                    store.effects = immutable;
                    store.lock.notifyAll();
                }
            }
            deliver(() -> listener.onEffectsChanged(update.playerId(), immutable, update.revision()));
            return null;
        }
        if (packet instanceof Packet.PlayerMountUpdate mount) {
            if (mount.playerId() == store.playerId) {
                synchronized (store.lock) {
                    if (mount.revision() < store.mountRevision) {
                        throw new ProtocolException("Stale mount revision " + mount.revision()
                                + " (current " + store.mountRevision + ")");
                    }
                    store.mountRevision = mount.revision();
                    store.mountedVehicleId = mount.vehicleEntityId();
                    store.mountSeat = mount.seat();
                    store.lock.notifyAll();
                }
            }
            deliver(() -> listener.onMountChanged(
                    mount.playerId(), mount.vehicleEntityId(), mount.seat(), mount.revision()));
            return null;
        }
        if (packet instanceof Packet.EntityInteractResult result) {
            deliver(() -> listener.onEntityInteractResult(result.sequenceId(), result.accepted(), result.reason()));
            return null;
        }
        if (packet instanceof Packet.CommandCatalog catalog) {
            synchronized (store.lock) {
                store.commands = catalog.commands();
                store.lock.notifyAll();
            }
            return null;
        }
        if (packet instanceof Packet.CommandFeedback feedback) {
            ChatEntry entry = new ChatEntry("Command", feedback.message());
            synchronized (store.lock) {
                store.lastCommandFeedback = feedback.message();
                store.lastCommandSuccess = feedback.success();
                if (store.chat.size() >= ClientStateStore.MAX_RECENT_CHAT) {
                    store.chat.removeFirst();
                }
                store.chat.addLast(entry);
                store.lock.notifyAll();
            }
            deliver(() -> listener.onChatMessage(entry.sender(), entry.message()));
            return null;
        }
        if (packet instanceof Packet.CommandSuggestResponse response) {
            client.completeCommandSuggestion(response);
            return null;
        }
        if (packet instanceof Packet.GameRuleUpdate update) {
            synchronized (store.lock) {
                if (update.revision() < store.gameRulesRevision) {
                    throw new ProtocolException("Stale game rule revision " + update.revision());
                }
                store.gameRules = update.values();
                store.gameRulesRevision = update.revision();
                store.lock.notifyAll();
            }
            return null;
        }
        if (packet instanceof Packet.WorldTimeUpdate update) {
            synchronized (store.lock) {
                store.timeOfDay = update.timeOfDay();
                store.weather = update.weather();
                store.weatherTicksRemaining = update.weatherTicksRemaining();
                store.lock.notifyAll();
            }
            return null;
        }
        if (packet instanceof Packet.AdvancementSnapshot snapshot) {
            synchronized (store.lock) {
                if (snapshot.revision() < store.advancementRevision) {
                    throw new ProtocolException("Stale advancement revision " + snapshot.revision());
                }
                store.completedAdvancements = snapshot.completed();
                store.advancementRevision = snapshot.revision();
                store.lock.notifyAll();
            }
            return null;
        }
        if (packet instanceof Packet.AdvancementUpdate update) {
            synchronized (store.lock) {
                if (update.revision() < store.advancementRevision) {
                    throw new ProtocolException("Stale advancement revision " + update.revision());
                }
                List<ResourceLocation> next = new ArrayList<>(store.completedAdvancements);
                if (update.completed()) {
                    if (!next.contains(update.advancementId())) {
                        next.add(update.advancementId());
                    }
                } else {
                    next.remove(update.advancementId());
                }
                store.completedAdvancements = List.copyOf(next);
                store.advancementRevision = update.revision();
                store.lock.notifyAll();
            }
            return null;
        }
        if (packet instanceof Packet.ChatMessage message) {
            ChatEntry entry = new ChatEntry(message.sender(), message.message());
            synchronized (store.lock) {
                if (store.chat.size() >= ClientStateStore.MAX_RECENT_CHAT) {
                    store.chat.removeFirst();
                }
                store.chat.addLast(entry);
                store.lock.notifyAll();
            }
            deliver(() -> listener.onChatMessage(entry.sender(), entry.message()));
            return null;
        }
        if (packet instanceof Packet.InventorySnapshot snapshot) {
            List<ItemStack> stacks = InventoryCodec.fromWire(registries, snapshot.slots());
            List<ItemStack> immutable = List.copyOf(stacks);
            synchronized (store.lock) {
                if (snapshot.revision() < store.inventoryRevision) {
                    throw new ProtocolException(
                            "Stale inventory snapshot revision " + snapshot.revision()
                                    + " (current " + store.inventoryRevision + ")");
                }
                store.inventory = immutable;
                store.inventoryRevision = snapshot.revision();
                store.heldSlot = snapshot.heldSlot();
                store.lock.notifyAll();
            }
            deliver(() -> listener.onInventoryChanged(
                    immutable, snapshot.revision(), snapshot.heldSlot()));
            return null;
        }
        if (packet instanceof Packet.InventoryUpdate update) {
            ItemStack stack = InventoryCodec.fromWire(registries, update.slot());
            List<ItemStack> updated;
            int currentHeld;
            synchronized (store.lock) {
                if (store.inventory.isEmpty()) {
                    throw new ProtocolException("InventoryUpdate before InventorySnapshot");
                }
                if (update.slotIndex() >= store.inventory.size()) {
                    throw new ProtocolException(
                            "InventoryUpdate slot index " + update.slotIndex()
                                    + " outside inventory size " + store.inventory.size());
                }
                if (update.revision() < store.inventoryRevision) {
                    throw new ProtocolException(
                            "Stale inventory revision " + update.revision()
                                    + " (current " + store.inventoryRevision + ")");
                }
                List<ItemStack> copy = new ArrayList<>(store.inventory);
                copy.set(update.slotIndex(), stack);
                updated = List.copyOf(copy);
                store.inventory = updated;
                store.inventoryRevision = update.revision();
                currentHeld = store.heldSlot;
                store.lock.notifyAll();
            }
            deliver(() -> listener.onInventoryChanged(
                    updated, update.revision(), currentHeld));
            return null;
        }
        if (packet instanceof Packet.HeldSlotUpdate update) {
            boolean own;
            List<ItemStack> snapshotInventory = null;
            long revision = 0L;
            synchronized (store.lock) {
                own = update.playerId() == store.playerId;
                if (own) {
                    if (update.revision() < store.inventoryRevision) {
                        throw new ProtocolException(
                                "Stale held slot revision " + update.revision()
                                        + " (current " + store.inventoryRevision + ")");
                    }
                    store.heldSlot = update.heldSlot();
                    store.inventoryRevision = update.revision();
                    revision = update.revision();
                    snapshotInventory = List.copyOf(store.inventory);
                    store.lock.notifyAll();
                }
            }
            List<ItemStack> finalInventory = snapshotInventory;
            long finalRevision = revision;
            deliver(() -> listener.onHeldSlotChanged(update.playerId(), update.heldSlot()));
            if (own) {
                deliver(() -> listener.onInventoryChanged(
                        finalInventory, finalRevision, update.heldSlot()));
            }
            return null;
        }
        if (packet instanceof Packet.BlockEditResult result) {
            BlockState corrected = null;
            if (result.correctedState() != null) {
                Registry<Block> blocks = registries.registry(Registries.BLOCK);
                corrected = ChunkCodec.resolve(blocks, result.correctedState());
            }
            BlockEditOutcome outcome;
            synchronized (store.lock) {
                BlockPos position = store.pendingEdits.remove(result.sequenceId());
                if (position == null) {
                    throw new ProtocolException(
                            "BlockEditResult for unknown sequence " + result.sequenceId());
                }
                outcome = new BlockEditOutcome(
                        result.sequenceId(), position, result.accepted(), result.reason(), corrected);
                if (!store.editResults.containsKey(result.sequenceId())
                        && store.editResults.size() >= ClientStateStore.MAX_EDIT_RESULTS) {
                    Iterator<Long> iterator = store.editResults.keySet().iterator();
                    if (iterator.hasNext()) {
                        iterator.next();
                        iterator.remove();
                    }
                }
                store.editResults.put(result.sequenceId(), outcome);
                store.lastEditResult = outcome;
                if (corrected != null) {
                    putBlockChangeLocked(position, corrected);
                }
                store.lock.notifyAll();
            }
            deliver(() -> listener.onBlockEditResult(outcome));
            return null;
        }
        if (packet instanceof Packet.PlayerSurvivalUpdate update) {
            SurvivalState state = new SurvivalState(
                    update.health(), update.food(), update.saturation(), update.exhaustion(),
                    update.airSupply(), update.dead());
            synchronized (store.lock) {
                store.playerSurvival.put(update.playerId(), state);
                if (update.playerId() == store.playerId) {
                    store.survival = state;
                    store.survivalRevision = update.revision();
                }
                store.lock.notifyAll();
            }
            deliver(() -> listener.onSurvivalChanged(update.playerId(), state, update.revision()));
            return null;
        }
        if (packet instanceof Packet.EquipmentUpdate update) {
            Map<EquipmentSlot, ItemStack> snapshot = equipmentFromWire(registries, update.slots());
            synchronized (store.lock) {
                if (update.playerId() == store.playerId) {
                    if (update.revision() < store.equipmentRevision) {
                        throw new ProtocolException(
                                "Stale equipment revision " + update.revision()
                                        + " (current " + store.equipmentRevision + ")");
                    }
                    store.equipment = snapshot;
                    store.equipmentRevision = update.revision();
                    store.lock.notifyAll();
                }
            }
            deliver(() -> listener.onEquipmentChanged(update.playerId(), snapshot, update.revision()));
            return null;
        }
        if (packet instanceof Packet.ContainerOpen open) {
            List<ItemStack> slots = InventoryCodec.fromWire(registries, open.slots());
            ItemStack cursor = InventoryCodec.fromWire(registries, open.cursor());
            OpenContainer next = new OpenContainer(
                    open.containerId(), open.position(), open.blockEntityType(), open.revision(),
                    slots, cursor, List.of(), -1);
            boolean updated;
            synchronized (store.lock) {
                updated = store.openContainer != null
                        && store.openContainer.containerId() == next.containerId();
                store.openContainer = next;
                store.lock.notifyAll();
            }
            if (updated) {
                deliver(() -> listener.onContainerUpdated(next));
            } else {
                deliver(() -> listener.onContainerOpened(next));
            }
            return null;
        }
        if (packet instanceof Packet.ContainerOpenRejected rejected) {
            deliver(() -> listener.onContainerOpenRejected(rejected.position(), rejected.reason()));
            return null;
        }
        if (packet instanceof Packet.ContainerSlotUpdate update) {
            ItemStack stack = InventoryCodec.fromWire(registries, update.slot());
            OpenContainer next = null;
            synchronized (store.lock) {
                if (store.openContainer != null
                        && store.openContainer.containerId() == update.containerId()) {
                    if (update.slotIndex() >= store.openContainer.slots().size()) {
                        throw new ProtocolException(
                                "ContainerSlotUpdate slot " + update.slotIndex()
                                        + " outside container size " + store.openContainer.slots().size());
                    }
                    if (update.revision() < store.openContainer.revision()) {
                        throw new ProtocolException(
                                "Stale container revision " + update.revision()
                                        + " (current " + store.openContainer.revision() + ")");
                    }
                    List<ItemStack> slots = new ArrayList<>(store.openContainer.slots());
                    slots.set(update.slotIndex(), stack);
                    next = new OpenContainer(
                            store.openContainer.containerId(), store.openContainer.position(),
                            store.openContainer.blockEntityType(), update.revision(), slots,
                            store.openContainer.cursor(),
                            store.openContainer.enchantOffers(),
                            store.openContainer.selectedEnchantOffer());
                    store.openContainer = next;
                    store.lock.notifyAll();
                }
            }
            if (next != null) {
                OpenContainer finalNext = next;
                deliver(() -> listener.onContainerUpdated(finalNext));
            }
            return null;
        }
        if (packet instanceof Packet.ContainerCursorUpdate update) {
            ItemStack cursor = InventoryCodec.fromWire(registries, update.cursor());
            OpenContainer next = null;
            synchronized (store.lock) {
                if (store.openContainer != null
                        && store.openContainer.containerId() == update.containerId()) {
                    next = new OpenContainer(
                            store.openContainer.containerId(), store.openContainer.position(),
                            store.openContainer.blockEntityType(), store.openContainer.revision(),
                            store.openContainer.slots(), cursor,
                            store.openContainer.enchantOffers(),
                            store.openContainer.selectedEnchantOffer());
                    store.openContainer = next;
                    store.lock.notifyAll();
                }
            }
            if (next != null) {
                OpenContainer finalNext = next;
                deliver(() -> listener.onContainerUpdated(finalNext));
            }
            return null;
        }
        if (packet instanceof Packet.ContainerEnchantOffers offers) {
            List<OpenContainer.EnchantOffer> mapped = new ArrayList<>(offers.offers().size());
            for (Packet.ContainerEnchantOffers.OfferEntry offer : offers.offers()) {
                mapped.add(new OpenContainer.EnchantOffer(
                        offer.enchantment(), offer.level(), offer.cost()));
            }
            OpenContainer next = null;
            synchronized (store.lock) {
                if (store.openContainer != null
                        && store.openContainer.containerId() == offers.containerId()) {
                    if (offers.revision() < store.openContainer.revision()) {
                        throw new ProtocolException(
                                "Stale container offers revision " + offers.revision()
                                        + " (current " + store.openContainer.revision() + ")");
                    }
                    next = new OpenContainer(
                            store.openContainer.containerId(), store.openContainer.position(),
                            store.openContainer.blockEntityType(), offers.revision(),
                            store.openContainer.slots(), store.openContainer.cursor(),
                            List.copyOf(mapped), offers.selectedIndex());
                    store.openContainer = next;
                    store.lock.notifyAll();
                }
            }
            if (next != null) {
                OpenContainer finalNext = next;
                deliver(() -> listener.onContainerUpdated(finalNext));
            }
            return null;
        }
        if (packet instanceof Packet.ContainerReject reject) {
            deliver(() -> listener.onContainerClickRejected(
                    reject.containerId(), reject.slotIndex(), reject.reason()));
            return null;
        }
        if (packet instanceof Packet.ContainerClose close) {
            boolean closed = false;
            synchronized (store.lock) {
                if (store.openContainer != null
                        && store.openContainer.containerId() == close.containerId()) {
                    store.openContainer = null;
                    closed = true;
                    store.lock.notifyAll();
                }
            }
            if (closed) {
                deliver(() -> listener.onContainerClosed(close.containerId(), close.reason()));
            }
            return null;
        }
        if (packet instanceof Packet.EntitySpawn spawn) {
            ItemStack stack = InventoryCodec.fromWire(registries, spawn.itemStack());
            RemoteEntity entity = new RemoteEntity(
                    spawn.entityId(), spawn.entityType(), spawn.x(), spawn.y(), spawn.z(),
                    spawn.yaw(), spawn.pitch(), spawn.velocityX(), spawn.velocityY(),
                    spawn.velocityZ(), spawn.health(), spawn.maxHealth(), spawn.flags(), stack);
            synchronized (store.lock) {
                if (!store.entities.containsKey(entity.entityId())
                        && store.entities.size() >= ClientStateStore.MAX_CACHED_ENTITIES) {
                    Iterator<Integer> iterator = store.entities.keySet().iterator();
                    if (iterator.hasNext()) {
                        iterator.next();
                        iterator.remove();
                    }
                }
                store.entities.put(entity.entityId(), entity);
                store.lock.notifyAll();
            }
            deliver(() -> listener.onEntitySpawn(entity));
            return null;
        }
        if (packet instanceof Packet.EntityUpdate update) {
            RemoteEntity next = null;
            synchronized (store.lock) {
                RemoteEntity existing = store.entities.get(update.entityId());
                if (existing != null) {
                    next = updateRemoteEntity(existing, update);
                    store.entities.put(update.entityId(), next);
                    store.lock.notifyAll();
                }
            }
            if (next != null) {
                RemoteEntity finalNext = next;
                deliver(() -> listener.onEntityUpdate(finalNext));
            }
            return null;
        }
        if (packet instanceof Packet.UseItemResult result) {
            List<ItemStack> currentInventory;
            synchronized (store.lock) {
                if (result.hotbarSlot() >= store.inventory.size()) {
                    throw new ProtocolException(
                            "UseItemResult hotbar slot " + result.hotbarSlot()
                                    + " outside inventory size " + store.inventory.size());
                }
                ItemStack item = store.inventory.get(result.hotbarSlot());
                ItemUseState state = new ItemUseState(
                        result.playerId(), result.sequenceId(), result.hotbarSlot(),
                        result.status(), result.ticksUsed(), result.requiredTicks(),
                        item, result.reason());
                if (result.playerId() == store.playerId) {
                    store.itemUse = state;
                    if (result.status() != dev.modvoxel.network.protocol.UseItemStatus.STARTED) {
                        store.lastRequestedUseSequenceId = -1L;
                        store.lastRequestedUseSlot = -1;
                    }
                }
                currentInventory = store.inventory;
                store.lock.notifyAll();
            }
            deliver(() -> listener.onItemUseChanged(new ItemUseState(
                    result.playerId(), result.sequenceId(), result.hotbarSlot(),
                    result.status(), result.ticksUsed(), result.requiredTicks(),
                    result.hotbarSlot() < currentInventory.size()
                            ? currentInventory.get(result.hotbarSlot()) : ItemStack.EMPTY,
                    result.reason())));
            return null;
        }
        if (packet instanceof Packet.UseBlockResult result) {
            BlockUseOutcome outcome = new BlockUseOutcome(
                    result.sequenceId(), result.accepted(), result.reason());
            synchronized (store.lock) {
                store.lastBlockUse = outcome;
                store.lock.notifyAll();
            }
            deliver(() -> listener.onBlockUseResult(outcome));
            return null;
        }
        if (packet instanceof Packet.RespawnPointUpdate update) {
            RespawnPoint point = update.hasRespawnPoint()
                    ? new RespawnPoint(
                            update.dimensionId(), update.x(), update.y(), update.z())
                    : null;
            synchronized (store.lock) {
                if (update.playerId() == store.playerId) {
                    if (update.revision() < store.respawnRevision) {
                        throw new ProtocolException(
                                "Stale respawn point revision " + update.revision()
                                        + " (current " + store.respawnRevision + ")");
                    }
                    store.respawnPoint = point;
                    store.respawnRevision = update.revision();
                }
                store.lock.notifyAll();
            }
            deliver(() -> listener.onRespawnPointChanged(
                    update.playerId(), point, update.revision()));
            return null;
        }
        if (packet instanceof Packet.MerchantOpen open) {
            OpenTrade trade = openTrade(open, registries);
            boolean updated;
            synchronized (store.lock) {
                updated = store.openTrade != null
                        && store.openTrade.tradeId() == trade.tradeId();
                store.openTrade = trade;
                store.lock.notifyAll();
            }
            if (updated) {
                deliver(() -> listener.onTradeUpdated(trade));
            } else {
                deliver(() -> listener.onTradeOpened(trade));
            }
            return null;
        }
        if (packet instanceof Packet.MerchantUpdate update) {
            OpenTrade next = null;
            synchronized (store.lock) {
                OpenTrade current = store.openTrade;
                if (current != null && current.tradeId() == update.tradeId()) {
                    if (update.revision() < current.revision()) {
                        throw new ProtocolException(
                                "Stale merchant revision " + update.revision()
                                        + " (current " + current.revision() + ")");
                    }
                    next = new OpenTrade(
                            update.tradeId(), current.entityId(), update.profession(),
                            update.level(), update.xp(), update.reputation(), update.revision(),
                            offers(update.offers(), registries), update.selectedIndex());
                    store.openTrade = next;
                    store.lock.notifyAll();
                }
            }
            if (next != null) {
                OpenTrade finalNext = next;
                deliver(() -> listener.onTradeUpdated(finalNext));
            }
            return null;
        }
        if (packet instanceof Packet.MerchantOpenRejected rejected) {
            deliver(() -> listener.onTradeOpenRejected(rejected.entityId(), rejected.reason()));
            return null;
        }
        if (packet instanceof Packet.MerchantReject reject) {
            deliver(() -> listener.onTradeRejected(
                    reject.tradeId(), reject.offerIndex(), reject.reason()));
            return null;
        }
        if (packet instanceof Packet.MerchantClose close) {
            boolean closed = false;
            synchronized (store.lock) {
                if (store.openTrade != null && store.openTrade.tradeId() == close.tradeId()) {
                    store.openTrade = null;
                    closed = true;
                    store.lock.notifyAll();
                }
            }
            if (closed) {
                deliver(() -> listener.onTradeClosed(close.tradeId(), close.reason()));
            }
            return null;
        }
        if (packet instanceof Packet.RaidUpdate update) {
            List<RaidState> states = new ArrayList<>(update.raids().size());
            for (Packet.RaidEntry entry : update.raids()) {
                states.add(new RaidState(
                        entry.raidId(), entry.center(), entry.badOmenLevel(), entry.currentWave(),
                        entry.totalWaves(), entry.status(), entry.raidersAlive(), entry.defendersAlive(),
                        entry.totalHealth(), entry.durationTicks(), entry.radius()));
            }
            List<RaidState> immutable = List.copyOf(states);
            synchronized (store.lock) {
                store.raids = immutable;
                store.lock.notifyAll();
            }
            deliver(() -> listener.onRaidsChanged(immutable));
            return null;
        }
        if (packet instanceof Packet.EntityRemove remove) {
            boolean removed;
            synchronized (store.lock) {
                removed = store.entities.remove(remove.entityId()) != null;
                if (removed) {
                    store.lock.notifyAll();
                }
            }
            if (removed) {
                deliver(() -> listener.onEntityRemove(remove.entityId()));
            }
            return null;
        }
        throw new ProtocolException("Unexpected packet from server: " + packet.getClass().getSimpleName());
    }

    private static OpenTrade openTrade(Packet.MerchantOpen open, RegistryAccess registries)
            throws ProtocolException {
        return new OpenTrade(
                open.tradeId(), open.entityId(), open.profession(), open.level(), open.xp(),
                open.reputation(), open.revision(), offers(open.offers(), registries),
                open.selectedIndex());
    }

    private static List<OpenTrade.Offer> offers(
            List<Packet.MerchantOfferEntry> entries, RegistryAccess registries)
            throws ProtocolException {
        List<OpenTrade.Offer> offers = new ArrayList<>(entries.size());
        for (Packet.MerchantOfferEntry entry : entries) {
            offers.add(new OpenTrade.Offer(
                    InventoryCodec.fromWire(registries, entry.inputA()), entry.costA(),
                    InventoryCodec.fromWire(registries, entry.inputB()), entry.costB(),
                    InventoryCodec.fromWire(registries, entry.output()),
                    entry.maxUses(), entry.uses(), entry.xp(), entry.outOfStock()));
        }
        return List.copyOf(offers);
    }

    private static Map<EquipmentSlot, ItemStack> equipmentFromWire(
            RegistryAccess registries, List<WireSlot> slots) throws ProtocolException {
        List<ItemStack> stacks = InventoryCodec.fromWire(registries, slots);
        EnumMap<EquipmentSlot, ItemStack> map = new EnumMap<>(EquipmentSlot.class);
        EquipmentSlot[] values = EquipmentSlot.values();
        for (int index = 0; index < values.length; index++) {
            map.put(values[index], stacks.get(index));
        }
        return Collections.unmodifiableMap(map);
    }

    private static RemoteEntity updateRemoteEntity(RemoteEntity existing, Packet.EntityUpdate update)
            throws ProtocolException {
        ItemStack item = existing.itemStack();
        int itemCount = update.itemCount();
        if (itemCount == 0) {
            if (!item.isEmpty()) {
                item = ItemStack.EMPTY;
            }
        } else if (item.isEmpty()) {
            throw new ProtocolException(
                    "EntityUpdate itemCount " + itemCount + " without item stack");
        } else {
            if (itemCount > item.maxStackSize()) {
                throw new ProtocolException(
                        "EntityUpdate itemCount " + itemCount
                                + " exceeds max stack " + item.maxStackSize());
            }
            item = item.withCount(itemCount);
        }
        return new RemoteEntity(
                existing.entityId(), existing.entityType(),
                update.x(), update.y(), update.z(), update.yaw(), update.pitch(),
                update.velocityX(), update.velocityY(), update.velocityZ(),
                update.health(), existing.maxHealth(), update.flags(), item);
    }

    private void putBlockChangeLocked(BlockPos position, BlockState state) {
        if (!store.blockChanges.containsKey(position)
                && store.blockChanges.size() >= ClientStateStore.MAX_BLOCK_CHANGES) {
            Iterator<BlockPos> iterator = store.blockChanges.keySet().iterator();
            if (iterator.hasNext()) {
                iterator.next();
                iterator.remove();
            }
        }
        store.blockChanges.put(position, state);
    }

    private void deliver(Runnable callback) {
        client.deliver(callback);
    }
}
