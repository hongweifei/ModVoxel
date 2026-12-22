package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.version.RuntimeVersion;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.advancement.AdvancementManager;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.InventoryCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.WireSlot;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 专用服务端托管 ModVoxel 世界超过 TCP。
 *
 * <p>所有世界和玩家状态突变都在 20TPS 的一个服务端刻线程上运行。套接字读取器和写入器虚拟线程仅解码/编码数据包并通过有界队列交换命令。运行时事件总线上的方块放置和断开事件会随着方块的变化而广播。</p>
 *
 * <p>该立面拥有公共 API 和共享服务端状态。生命周期和传输位于 {@link ServerLifecycle}，命令/刻处理位于 {@link ServerLoop}，刻线程游戏位于 {@link PlayerService}、{@link SurvivalService}、{@link ContainerService}、{@link BlockEditService}、{@link ChunkStreamService}、{@link EntitySyncService} 和 {@link PlayerPersistence}。</p>
 */
public final class DedicatedServer implements AutoCloseable {

    /** 状态响应中公布的人类可读的服务端版本。 */
    public static final String SERVER_VERSION = RuntimeVersion.text();

    /** 玩家眼睛到目标的最大方块交互距离方块 AABB。 */
    public static final double MAX_REACH = 6.0;

    private final ServerConfig config;
    private final Consumer<String> logger;
    final Object lifecycleLock = new Object();
    final AtomicBoolean stopped = new AtomicBoolean();
    final Set<ClientSession> allSessions = ConcurrentHashMap.newKeySet();
    final Map<Long, ClientSession> players = new HashMap<>();
    final AtomicInteger loggedInCount = new AtomicInteger();

    final PlayerPersistence persistence;
    final AccessLists accessLists = new AccessLists();
    final CommandService commandService;
    final ExperienceService experience;
    final PotionService potions;
    final MerchantService merchants;
    final RaidService raids;
    final PlayerService playerService;
    final SurvivalService survival;
    final ContainerService containers;
    final BlockEditService blockEdits;
    final ChunkStreamService chunks;
    final EntitySyncService entities;
    final EntityInteractionService entityInteractions;
    final ServerLoop loop;
    final ServerLifecycle lifecycle;

    volatile boolean running;
    volatile GameRuntime runtime;
    volatile AdvancementManager advancements;
    volatile long gameRuleRevision;
    volatile long commandCatalogRevision = 1L;
    volatile ServerSocket serverSocket;
    volatile Thread tickThread;
    volatile Thread acceptThread;
    double spawnY;
    String serverContentFingerprint;

    private volatile long serverTickNumber;
    private volatile boolean keepInventory;

    public DedicatedServer(ServerConfig config) {
        this(config, message -> System.err.println("[modvoxel-server] " + message));
    }

    public DedicatedServer(ServerConfig config, Consumer<String> logger) {
        this.config = Objects.requireNonNull(config, "config");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.commandService = new CommandService(this);
        this.experience = new ExperienceService(this);
        this.potions = new PotionService(this);
        this.merchants = new MerchantService(this);
        this.raids = new RaidService(this);
        this.playerService = new PlayerService(this);
        this.survival = new SurvivalService(this);
        this.containers = new ContainerService(this);
        this.blockEdits = new BlockEditService(this);
        this.chunks = new ChunkStreamService(this);
        this.entities = new EntitySyncService(this);
        this.entityInteractions = new EntityInteractionService(this);
        this.persistence = new PlayerPersistence(this);
        this.loop = new ServerLoop(this);
        this.lifecycle = new ServerLifecycle(this);
    }

    /** 将 {@code action} 应用于刻线程。 */
    public <T> T callOnServer(Function<World, T> action) {
        return loop.callOnServer(action);
    }

    /**
     * 在刻线程上设置方块并将新的状态广播给每个登录的玩家。等待突变完成后再返回。
     */
    public void setBlock(BlockPos position, BlockState state) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(state, "state");
        callOnServer(world -> {
            world.setBlockState(position, state);
            return null;
        });
    }

    /**
     * 返回在线玩家权威库存的不可变快照（36 槽位：热键 0..8，存储 9..35），在刻线程上评估。
     *
     * @throws IllegalArgumentException 如果没有 {@code playerId} 的玩家在线
     */
    public List<ItemStack> playerInventory(long playerId) {
        return callOnServer(world -> requirePlayer(playerId).inventory.snapshot());
    }

    /**
     * 替换刻线程上的一名在线玩家的库存槽位，并向该玩家发送修订后的 {@link Packet.InventoryUpdate}。当槽位已经拥有相等的堆栈时，不会发生数据包或版本更改。
     *
     * @throws IllegalArgumentException 如果玩家离线，槽位在外面
     * {@code [0, 35]}，或者堆栈使用未注册的物品
     */
    public void setPlayerSlot(long playerId, int slot, ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        callOnServer(world -> {
            ClientSession session = requirePlayer(playerId);
            if (slot < 0 || slot >= session.inventory.size()) {
                throw new IllegalArgumentException(
                        "Inventory slot " + slot + " outside [0, " + session.inventory.size() + ")");
            }
            if (session.inventory.getStack(slot).equals(stack)) {
                return null;
            }
            WireSlot wire;
            try {
                wire = InventoryCodec.toWire(world.registries(), stack);
            } catch (ProtocolException failure) {
                throw new IllegalArgumentException(
                        "Stack cannot be encoded for the wire: " + failure.getMessage(), failure);
            }
            session.inventory.setStack(slot, stack);
            session.inventoryRevision++;
            session.sendPacket(new Packet.InventoryUpdate(session.inventoryRevision, slot, wire));
            playerService.triggerInventoryAdvancements(session);
            return null;
        });
    }

    /** 以给定不祥之兆等级在中心发起一次袭击；返回新袭击 id（没有波次配置时为空）。 */
    public java.util.Optional<Long> startRaid(BlockPos center, int badOmenLevel) {
        Objects.requireNonNull(center, "center");
        return callOnServer(world -> world.raids().startRaid(center, badOmenLevel));
    }

    /** 在线玩家已赢得的袭击次数（随玩家 sidecar 持久化）。 */
    public int playerRaidsWon(long playerId) {
        return callOnServer(world -> requirePlayer(playerId).raidsWon);
    }

    /** 在刻线程为在线玩家施加/刷新状态效果，供命令与集成测试使用。 */
    public void addPlayerEffect(
            long playerId, ResourceLocation effectId, int durationTicks, int amplifier) {
        Objects.requireNonNull(effectId, "effectId");
        callOnServer(world -> {
            ClientSession session = requirePlayer(playerId);
            potions.applyEffect(session, world, effectId, durationTicks, amplifier, false, true);
            return null;
        });
    }

    /** 返回在线玩家当前的权威生存状态。 */
    public PlayerSurvival playerSurvival(long playerId) {
        return callOnServer(world -> requirePlayer(playerId).currentSurvival());
    }

    /** 返回在线玩家保存的床重生点，或空。 */
    public java.util.Optional<PlayerRespawnPoint> playerRespawnPoint(long playerId) {
        return callOnServer(world -> java.util.Optional.ofNullable(
                requirePlayer(playerId).currentRespawnPoint()));
    }

    /** 设置死亡时是否保留库存与装备；默认 {@code false} 时按规则生成掉落物并清空槽位。 */
    public void setKeepInventory(boolean keepInventory) {
        this.keepInventory = keepInventory;
    }

    /** 持久化并授予/撤销操作员权限（等级 4）。 */
    public void setOperator(String username, boolean operator) {
        accessLists.setOperator(requireValidPlayerName(username), operator);
        persistAccessLists();
    }

    public boolean isOperator(String username) {
        return accessLists.isOperator(username);
    }

    public Set<String> operators() {
        return accessLists.operators();
    }

    public boolean isBanned(String username) {
        return accessLists.isBanned(username);
    }

    public void setBanned(String username, boolean banned) {
        accessLists.setBanned(requireValidPlayerName(username), banned);
        persistAccessLists();
    }

    public Set<String> bannedPlayers() {
        return accessLists.banned();
    }

    public boolean isWhitelisted(String username) {
        return accessLists.isWhitelisted(username);
    }

    public void setWhitelisted(String username, boolean whitelisted) {
        accessLists.setWhitelisted(requireValidPlayerName(username), whitelisted);
        persistAccessLists();
    }

    public Set<String> whitelist() {
        return accessLists.whitelist();
    }

    public boolean whitelistEnabled() {
        return accessLists.whitelistEnabled();
    }

    public void setWhitelistEnabled(boolean enabled) {
        accessLists.setWhitelistEnabled(enabled);
        persistAccessLists();
    }

    private static String requireValidPlayerName(String username) {
        Objects.requireNonNull(username, "username");
        if (!PlayerNames.isValid(username)) {
            throw new IllegalArgumentException("Invalid player name '" + username + "'");
        }
        return PlayerNames.normalize(username);
    }

    private void persistAccessLists() {
        try {
            accessLists.save();
        } catch (IOException failure) {
            throw new IllegalStateException("Failed to persist access lists: " + failure.getMessage(), failure);
        }
    }

    /** 在当前刻线程重新加载资源（仅支持刷新进度定义；世界/方块内容保持不可变）。 */
    public void reloadResources() {
        if (!running || runtime == null) {
            throw new IllegalStateException("Server is not running");
        }
        runtime.reloadAdvancements();
    }

    /** 刻线程上保存世界与玩家数据。 */
    public void saveWorld() {
        if (!running || runtime == null) {
            throw new IllegalStateException("Server is not running");
        }
        runtime.save(config.saveFile());
        try {
            persistence.save(runtime.registries());
        } catch (IOException failure) {
            throw new IllegalStateException("Failed to save player data: " + failure.getMessage(), failure);
        }
    }

    public boolean keepInventory() {
        return keepInventory;
    }

    /**
     * 替换刻线程上在线玩家的生存状态，并在发生变化时广播更新。设置 {@code dead=true} 会关闭所有打开的容器。
     */
    public void setPlayerSurvival(long playerId, PlayerSurvival survivalState) {
        Objects.requireNonNull(survivalState, "survival");
        callOnServer(world -> {
            survival.applySurvivalState(requirePlayer(playerId), survivalState);
            return null;
        });
    }

    /**
     * 限制便利性过载：拒绝非有限值，将健康/食物/饱和度/空气限制在有效范围内，将耗尽限制为 {@code [0, 1000]}，并标准化死亡/健康一致性（死亡或健康 {@code <= 0} 产生健康 0 和死亡=true）。
     */
    public void setPlayerSurvival(
            long playerId,
            double health,
            int food,
            float saturation,
            float exhaustion,
            int airSupply,
            boolean dead) {
        if (!Double.isFinite(health) || !Float.isFinite(saturation) || !Float.isFinite(exhaustion)) {
            throw new IllegalArgumentException("Survival values must be finite");
        }
        double clampedHealth = Math.max(0.0, Math.min(Protocol.MAX_HEALTH, health));
        int clampedFood = Math.max(0, Math.min(Protocol.MAX_FOOD, food));
        float clampedSaturation = Math.max(0.0f, Math.min(Protocol.MAX_SATURATION, saturation));
        float clampedExhaustion = Math.max(0.0f, Math.min(ServerConstants.MAX_EXHAUSTION, exhaustion));
        int clampedAir = Math.max(0, Math.min(Protocol.MAX_AIR_SUPPLY, airSupply));
        boolean normalizedDead = dead || clampedHealth <= 0.0;
        if (normalizedDead) {
            clampedHealth = 0.0;
        }
        setPlayerSurvival(playerId, new PlayerSurvival(
                clampedHealth, clampedFood, clampedSaturation, clampedExhaustion, clampedAir, normalizedDead));
    }

    /**
     * 对刻螺纹施加损坏。负数钳位为零；抛出非有限数量。护甲缓解和护甲耐久使用装备公式 HEAD、CHEST、LEGS 和 FEET 物品。生命值达到零意味着玩家死亡并关闭所有打开的容器。
     */
    public void damagePlayer(long playerId, double amount, String reason) {
        if (!Double.isFinite(amount)) {
            throw new IllegalArgumentException("Damage amount must be finite");
        }
        String text = reason == null || reason.isBlank() ? "damage" : reason;
        if (text.length() > Protocol.MAX_EDIT_REASON_LENGTH) {
            text = text.substring(0, Protocol.MAX_EDIT_REASON_LENGTH);
        }
        String finalText = text;
        double clamped = Math.max(0.0, amount);
        callOnServer(world -> {
            survival.applyDamage(requirePlayer(playerId), world, clamped, finalText, false);
            return null;
        });
    }

    /**
     * 在世界生成处重生在线玩家，并具有完整的生命值/食物/空气、零消耗和默认饱和度（5），保留库存和装备。在刻线程上。
     */
    public void respawnPlayer(long playerId) {
        callOnServer(world -> {
            survival.respawnSession(world, requirePlayer(playerId));
            return null;
        });
    }

    /** 为在线玩家返回所有六种装备槽位的不可变快照。 */
    public Map<EquipmentSlot, ItemStack> equipment(long playerId) {
        return callOnServer(world -> new java.util.EnumMap<>(requirePlayer(playerId).equipment));
    }

    /** 完全不可变的快照，包括位置、持有的槽位、库存、装备和生存。 */
    public PlayerSnapshot playerSnapshot(long playerId) {
        return callOnServer(world -> {
            ClientSession session = requirePlayer(playerId);
            return new PlayerSnapshot(
                    session.playerId, session.username, session.x, session.y, session.z,
                    session.yaw, session.pitch, session.heldSlot, session.inventory.snapshot(),
                    Map.copyOf(session.equipment), session.currentSurvival(),
                    session.currentRespawnPoint());
        });
    }

    private ClientSession requirePlayer(long playerId) {
        return playerService.requirePlayer(playerId);
    }

    /**
     * 启动世界运行时，绑定 TCP 套接字并启动 accept 和刻线程。
     *
     * @throws IOException 如果套接字无法绑定
     * @throws IllegalStateException 如果服务端已经启动或停止
     */
    public void start() throws IOException {
        lifecycle.start();
    }

    void log(String message) {
        logger.accept(message);
    }

    void incrementServerTick() {
        serverTickNumber++;
    }

    /** 由读取器线程调用；当读取器循环必须停止时返回 false。 */
    boolean handlePacket(ClientSession session, Packet packet) {
        return loop.handlePacket(session, packet);
    }

    void onSessionClosed(ClientSession session) {
        loop.onSessionClosed(session);
    }

    static String remoteName(ClientSession session) {
        return session.loggedIn ? session.username + " (" + session.playerId + ")"
                : String.valueOf(session.playerId);
    }

    /** 绑定 TCP 端口，或者启动前配置的端口。 */
    public int port() {
        ServerSocket socket = serverSocket;
        return socket == null ? config.port() : socket.getLocalPort();
    }

    public ServerConfig config() {
        return config;
    }

    public boolean isRunning() {
        return running;
    }

    public int playerCount() {
        return loggedInCount.get();
    }

    /** 直接世界访问测试和工具；突变必须通过服务端方法。 */
    public World world() {
        GameRuntime current = runtime;
        if (current == null) {
            throw new IllegalStateException("Server is not running");
        }
        return current.world();
    }

    /** 冻结注册表对正在运行的服务端内容的访问，或停止时失败。 */
    public RegistryAccess registries() {
        GameRuntime current = runtime;
        if (current == null) {
            throw new IllegalStateException("Server is not running");
        }
        return current.registries();
    }

    /** 自启动以来执行的服务端刻循环迭代次数。 */
    public long serverTickCount() {
        return serverTickNumber;
    }

    /**
     * 等待，直到服务端刻循环从当前计数前进至少 {@code ticks} 迭代，或者超时结束。对于为未来刻排队工作的命令之后的确定性测试同步很有用。
     */
    public boolean awaitServerTicks(int ticks, Duration timeout) {
        long target = serverTickNumber + Math.max(1, ticks);
        long deadline = System.nanoTime() + timeout.toNanos();
        while (serverTickNumber < target) {
            if (!running || System.nanoTime() >= deadline) {
                return false;
            }
            try {
                Thread.sleep(1);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return true;
    }

    /** 轮询直到登录玩家数达到 {@code expected} 或超时。 */
    public boolean awaitPlayerCount(int expected, Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (loggedInCount.get() == expected) {
                return true;
            }
            try {
                Thread.sleep(2);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return loggedInCount.get() == expected;
    }

    /** 轮询直到 {@code condition} 成立或超时结束。 */
    public boolean awaitCondition(Supplier<Boolean> condition, Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.get()) {
                return true;
            }
            try {
                Thread.sleep(2);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return condition.get();
    }

    /**
     * 停止接受连接，断开所有客户端，停止刻线程，配置保存文件时保存世界，并关闭运行时。幂等。
     */
    public void stop() {
        lifecycle.stop();
    }

    @Override
    public void close() {
        stop();
    }
}
