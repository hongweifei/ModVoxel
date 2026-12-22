package dev.modvoxel.network.client;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;

/**
 * 同步客户端状态存储。{@link ClientPacketHandler} 和 {@link NetworkClient} 在持有 {@link #lock} 的同时改变包私有字段；快照是不可变的副本。
 */
final class ClientStateStore {

    static final int MAX_BLOCK_CHANGES = 65_536;
    static final int MAX_CACHED_CHUNKS = 4096;
    static final int MAX_RECENT_CHAT = 256;
    static final int MAX_EDIT_RESULTS = 128;
    static final int MAX_PENDING_EDITS = 256;
    static final int MAX_CACHED_ENTITIES = Protocol.MAX_CLIENT_ENTITIES;

    final Object lock = new Object();

    // 以下所有字段均受锁保护。
    boolean connected;
    boolean everConnected;
    long playerId;
    String username = "";
    long seed;
    ResourceLocation dimensionId;
    double spawnX;
    double spawnY;
    double spawnZ;
    final Map<Long, RemotePlayer> players = new LinkedHashMap<>();
    final LinkedHashMap<BlockPos, BlockState> blockChanges = new LinkedHashMap<>();
    final Map<ChunkPos, ChunkColumn> chunks = new LinkedHashMap<>();
    final ArrayDeque<ChatEntry> chat = new ArrayDeque<>();
    String disconnectReason;
    long inventoryRevision;
    int heldSlot;
    List<ItemStack> inventory = List.of();
    final LinkedHashMap<Long, BlockEditOutcome> editResults = new LinkedHashMap<>();
    BlockEditOutcome lastEditResult;
    final LinkedHashMap<Long, BlockPos> pendingEdits = new LinkedHashMap<>();
    long nextSequenceId = 1L;
    long survivalRevision;
    SurvivalState survival;
    final Map<Long, SurvivalState> playerSurvival = new LinkedHashMap<>();
    long equipmentRevision;
    Map<EquipmentSlot, ItemStack> equipment = emptyEquipment();
    OpenContainer openContainer;
    final LinkedHashMap<Integer, RemoteEntity> entities = new LinkedHashMap<>();
    long nextUseSequenceId = 1L;
    long lastRequestedUseSequenceId = -1L;
    int lastRequestedUseSlot = -1;
    ItemUseState itemUse;
    RespawnPoint respawnPoint;
    long respawnRevision;
    BlockUseOutcome lastBlockUse;
    List<Packet.CommandCatalog.CommandInfo> commands = List.of();
    Map<String, String> gameRules = Map.of();
    long gameRulesRevision;
    long timeOfDay;
    String weather = "CLEAR";
    int weatherTicksRemaining;
    List<ResourceLocation> completedAdvancements = List.of();
    long advancementRevision;
    String lastCommandFeedback = "";
    boolean lastCommandSuccess;
    long nextSuggestionSequenceId = 1L;
    long experienceRevision;
    long experienceTotal;
    int experienceLevel;
    int experienceProgress;
    int experienceRequiredForNext = 7;
    long effectsRevision;
    List<ClientState.EffectState> effects = List.of();
    OpenTrade openTrade;
    List<RaidState> raids = List.of();
    long mountRevision;
    int mountedVehicleId;
    int mountSeat;

    ClientState snapshot() {
        synchronized (lock) {
            return buildLocked();
        }
    }

    /**
     * 等待直到快照与 {@code condition} 匹配或超时结束。
     *
     * @return 匹配的快照
     * @throws TimeoutException 如果超时先到
     */
    ClientState await(Predicate<ClientState> condition, Duration timeout)
            throws TimeoutException, InterruptedException {
        Objects.requireNonNull(condition, "condition");
        Objects.requireNonNull(timeout, "timeout");
        long deadline = System.nanoTime() + timeout.toNanos();
        synchronized (lock) {
            while (true) {
                ClientState snapshot = buildLocked();
                if (condition.test(snapshot)) {
                    return snapshot;
                }
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    throw new TimeoutException("Timed out waiting for client state condition");
                }
                long millis = remaining / 1_000_000L;
                int nanos = (int) (remaining % 1_000_000L);
                if (millis == 0 && nanos == 0) {
                    nanos = 1;
                }
                lock.wait(millis, nanos);
            }
        }
    }

    ClientState awaitDisconnected(Duration timeout) throws TimeoutException, InterruptedException {
        return await(snapshot -> !snapshot.connected() && snapshot.disconnectReason() != null, timeout);
    }

    boolean isConnected() {
        synchronized (lock) {
            return connected;
        }
    }

    /**
     * 将会话标记为断开连接，清除瞬时交互状态并唤醒服务员。
     *
     * @return 连接的客户端是否应该接收 {@code onDisconnected}
     */
    boolean finishDisconnected(String reason) {
        synchronized (lock) {
            connected = false;
            boolean notify = everConnected;
            if (disconnectReason == null) {
                disconnectReason = reason;
            }
            pendingEdits.clear();
            openContainer = null;
            openTrade = null;
            raids = List.of();
            entities.clear();
            itemUse = null;
            mountedVehicleId = 0;
            mountSeat = 0;
            lastRequestedUseSequenceId = -1L;
            lastRequestedUseSlot = -1;
            lock.notifyAll();
            return notify;
        }
    }

    private ClientState buildLocked() {
        return new ClientState(
                connected,
                playerId,
                username,
                seed,
                dimensionId,
                spawnX,
                spawnY,
                spawnZ,
                Map.copyOf(players),
                Map.copyOf(blockChanges),
                Map.copyOf(chunks),
                List.copyOf(chat),
                disconnectReason,
                inventoryRevision,
                heldSlot,
                List.copyOf(inventory),
                Map.copyOf(editResults),
                lastEditResult,
                survivalRevision,
                survival,
                Map.copyOf(playerSurvival),
                equipmentRevision,
                equipment,
                openContainer,
                Map.copyOf(entities),
                itemUse,
                respawnPoint,
                respawnRevision,
                lastBlockUse,
                List.copyOf(commands),
                Map.copyOf(gameRules),
                gameRulesRevision,
                timeOfDay,
                weather,
                weatherTicksRemaining,
                List.copyOf(completedAdvancements),
                advancementRevision,
                lastCommandFeedback,
                lastCommandSuccess,
                experienceRevision,
                experienceTotal,
                experienceLevel,
                experienceProgress,
                experienceRequiredForNext,
                effectsRevision,
                List.copyOf(effects),
                mountRevision,
                mountedVehicleId,
                mountSeat,
                openTrade,
                List.copyOf(raids));
    }

    static Map<EquipmentSlot, ItemStack> emptyEquipment() {
        EnumMap<EquipmentSlot, ItemStack> map = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            map.put(slot, ItemStack.EMPTY);
        }
        return Collections.unmodifiableMap(map);
    }
}
