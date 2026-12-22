package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.engine.advancement.PlayerProgress;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.menu.MenuSession;
import dev.modvoxel.engine.survival.FallDamage;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.PacketCodec;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.transport.PacketTransport;

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 一个接受的 TCP 连接：读取器和写入器虚拟线程加上有界出站队列和每个连接状态。世界/玩家状态仅被服务端刻线程触及。
 */
final class ClientSession {

    private static final int MAX_OUTBOUND_FRAMES = 1024;
    private static final long MAX_OUTBOUND_BYTES = 32L * 1024 * 1024;
    private static final int MAX_PENDING_COMMANDS = 256;

    private record OutboundFrame(byte[] frame) {
    }

    private static final Object CLOSE_MARKER = new Object();

    private final DedicatedServer server;
    private final Socket socket;
    private final PacketTransport transport;
    private final BlockingQueue<Object> outbound = new ArrayBlockingQueue<>(MAX_OUTBOUND_FRAMES);
    private final AtomicLong queuedBytes = new AtomicLong();
    private final AtomicInteger pendingCommands = new AtomicInteger();
    private final AtomicBoolean terminated = new AtomicBoolean();
    private volatile boolean closeRequested;
    private Thread readerThread;
    private Thread writerThread;

    // 读者线程状态。
    private boolean helloSubmitted;

    // 共享/刻-线程状态。在 loggedIn 设置之前写入的字段由
    // volatile 写。
    volatile boolean loggedIn;
    volatile long playerId;
    volatile String username = "";
    volatile double x;
    volatile double y;
    volatile double z;
    volatile float yaw;
    volatile float pitch;
    boolean onGround = true;
    boolean flying;
    final long createdNanos = System.nanoTime();
    volatile long lastActivityNanos;
    long lastKeepaliveSentNanos;
    long pendingKeepaliveToken;
    boolean awaitingKeepalive;
    ChunkPos lastChunk;

    // 刻-仅限线程库存并编辑状态。
    final Inventory inventory = new Inventory(Protocol.PLAYER_INVENTORY_SIZE);
    int heldSlot;
    long inventoryRevision;
    final LinkedHashSet<Long> recentEditSequences = new LinkedHashSet<>();

    // 刻-仅线程生存和装备状态。
    double health = Protocol.MAX_HEALTH;
    int food = Protocol.MAX_FOOD;
    float saturation = 5.0f;
    float exhaustion;
    int airSupply = Protocol.MAX_AIR_SUPPLY;
    boolean dead;
    boolean deathHandled;
    long survivalRevision;
    PlayerSurvival lastBroadcastSurvival;
    final EnumMap<EquipmentSlot, ItemStack> equipment = new EnumMap<>(EquipmentSlot.class);
    long equipmentRevision;
    final PlayerProgress advancements = new PlayerProgress();
    record SessionEffect(int amplifier, int remainingTicks) {
    }
    final Map<ResourceLocation, SessionEffect> effects = new java.util.LinkedHashMap<>();
    long advancementRevision;
    boolean advancementInventoryGuard;
    long experience;
    long experienceRevision;
    long effectsRevision;
    final FallDamage.Tracker fallTracker = new FallDamage.Tracker();
    SurvivalService.ActiveItemUse activeItemUse;
    boolean hasRespawnPoint;
    ResourceLocation respawnDimension;
    double respawnX;
    double respawnY;
    double respawnZ;
    long respawnRevision;

    // 刻-线程村民交易与袭击进度（由交易/袭击服务维护）。
    long openTradeId;
    int tradeSelectedOffer = -1;
    int raidsWon;

    // 刻-仅限线程实体骑乘状态。
    int ridingEntityId;
    int ridingSeat;
    long mountRevision;

    // 刻-仅限线程容器状态。
    ContainerHandle openContainer;
    MenuSession menuSession;

    // 刻-仅限线程实体可见性状态。
    final Map<Integer, SentEntity> visibleEntities = new HashMap<>();

    // 刻-仅限线程的集合。
    final Set<ChunkPos> subscribedChunks = new HashSet<>();
    final Set<ChunkPos> queuedChunks = new HashSet<>();
    final ArrayDeque<ChunkPos> pendingChunks = new ArrayDeque<>();

    ClientSession(DedicatedServer server, Socket socket) throws IOException {
        this.server = server;
        this.socket = socket;
        this.transport = new PacketTransport(socket);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            equipment.put(slot, ItemStack.EMPTY);
        }
        lastBroadcastSurvival = currentSurvival();
    }

    PlayerSurvival currentSurvival() {
        return new PlayerSurvival(health, food, saturation, exhaustion, airSupply, dead);
    }

    PlayerRespawnPoint currentRespawnPoint() {
        if (!hasRespawnPoint) {
            return null;
        }
        return new PlayerRespawnPoint(respawnDimension, respawnX, respawnY, respawnZ);
    }

    void start() {
        writerThread = Thread.ofVirtual()
                .name("modvoxel-server-writer-" + socket.getPort())
                .start(this::writerLoop);
        readerThread = Thread.ofVirtual()
                .name("modvoxel-server-reader-" + socket.getPort())
                .start(this::readerLoop);
    }

    boolean markHelloSubmitted() {
        if (helloSubmitted) {
            return false;
        }
        helloSubmitted = true;
        return true;
    }

    boolean tryReserveCommand() {
        while (true) {
            int current = pendingCommands.get();
            if (current >= MAX_PENDING_COMMANDS) {
                return false;
            }
            if (pendingCommands.compareAndSet(current, current + 1)) {
                return true;
            }
        }
    }

    void releaseCommand() {
        pendingCommands.decrementAndGet();
    }

    boolean isTerminated() {
        return terminated.get();
    }

    /** 对数据包进行编码并入队；当连接关闭或超过预算时，返回 false。 */
    boolean sendPacket(Packet packet) {
        if (terminated.get() || closeRequested) {
            return false;
        }
        byte[] frame;
        try {
            frame = PacketCodec.encodeFrame(packet);
        } catch (ProtocolException failure) {
            server.log("Failed to encode outgoing packet " + packet.getClass().getSimpleName() + ": "
                    + failure.getMessage());
            closeNow();
            return false;
        }
        long bytes = queuedBytes.addAndGet(frame.length);
        if (bytes > MAX_OUTBOUND_BYTES) {
            queuedBytes.addAndGet(-frame.length);
            server.log("Closing slow client: outbound byte budget exceeded (" + bytes + " bytes)");
            closeNow();
            return false;
        }
        if (!outbound.offer(new OutboundFrame(frame))) {
            queuedBytes.addAndGet(-frame.length);
            server.log("Closing slow client: outbound frame queue full");
            closeNow();
            return false;
        }
        return true;
    }

    /** 在写入线程刷新排队的帧后关闭套接字。 */
    void closeAfterFlush() {
        if (terminated.get()) {
            return;
        }
        closeRequested = true;
        if (!outbound.offer(CLOSE_MARKER)) {
            outbound.clear();
            queuedBytes.set(0);
            if (!outbound.offer(CLOSE_MARKER)) {
                closeNow();
            }
        }
    }

    /** 同步写入最终的数据包并关闭连接。 */
    void sendAndClose(Packet finalPacket) {
        if (terminated.get()) {
            return;
        }
        closeRequested = true;
        try {
            if (!terminated.get()) {
                transport.writePacket(finalPacket);
            }
        } catch (IOException ignored) {
            // 对等点已消失或编码失败；下面的收盘仍然是正确的。
        }
        closeNow();
    }

    void closeNow() {
        closeRequested = true;
        closeSocket();
        outbound.clear();
        queuedBytes.set(0);
    }

    private void closeSocket() {
        terminated.set(true);
        transport.close();
    }

    private void writerLoop() {
        try {
            while (true) {
                Object item = outbound.poll(100, TimeUnit.MILLISECONDS);
                if (item == null) {
                    if (terminated.get()) {
                        break;
                    }
                    continue;
                }
                if (item == CLOSE_MARKER || terminated.get()) {
                    break;
                }
                byte[] frame = ((OutboundFrame) item).frame();
                queuedBytes.addAndGet(-frame.length);
                if (terminated.get()) {
                    break;
                }
                transport.writeFrame(frame);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (IOException failure) {
            if (!terminated.get()) {
                server.log("Connection write failed: " + failure.getMessage());
            }
        } finally {
            closeSocket();
        }
    }

    private void readerLoop() {
        try {
            while (!terminated.get()) {
                Packet packet;
                try {
                    packet = transport.readPacket();
                } catch (ProtocolException malformed) {
                    server.log("Protocol error from peer: " + malformed.getMessage());
                    sendAndClose(new Packet.Disconnect("Protocol error: " + malformed.getMessage()));
                    break;
                }
                if (packet == null || terminated.get()) {
                    break;
                }
                long now = System.nanoTime();
                if (!server.handlePacket(this, packet)) {
                    break;
                }
                lastActivityNanos = now;
            }
        } catch (IOException failure) {
            if (!terminated.get()) {
                server.log("Connection read failed: " + failure.getMessage());
            }
        } finally {
            if (!closeRequested) {
                closeNow();
            }
            server.onSessionClosed(this);
        }
    }
}
