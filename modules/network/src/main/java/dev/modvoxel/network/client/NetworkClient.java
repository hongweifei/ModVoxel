package dev.modvoxel.network.client;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.network.protocol.BlockEditAction;
import dev.modvoxel.network.protocol.ChunkCodec;
import dev.modvoxel.network.protocol.ContainerClickMode;
import dev.modvoxel.network.protocol.ContentFingerprint;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.UseItemAction;
import dev.modvoxel.network.protocol.WireBlockState;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

/**
 * TCP 客户端适用于 {@code modvoxel:main} 协议版本 2。
 *
 * <p>一个读取器虚拟线程解码传入的帧，将状态更新委托给 {@link ClientPacketHandler}/{@link ClientStateStore}，并按数据包顺序调用 {@link ClientListener} 回调。传出写入由传输序列化，并且可以从任何线程调用。通过 {@link #state()} 和 {@link #await(Predicate, Duration)} 访问状态是线程安全的。</p>
 */
public final class NetworkClient implements AutoCloseable {

    private static final ClientListener NO_OP_LISTENER = new ClientListener() {
        @Override
        public void onChunkReceived(ChunkColumn chunk) {
        }

        @Override
        public void onBlockChanged(BlockPos position, BlockState state) {
        }

        @Override
        public void onPlayersChanged(Map<Long, RemotePlayer> players) {
        }

        @Override
        public void onChatMessage(String sender, String message) {
        }

        @Override
        public void onDisconnected(String reason) {
        }

        @Override
        public void onInventoryChanged(List<ItemStack> slots, long revision, int heldSlot) {
        }

        @Override
        public void onHeldSlotChanged(long playerId, int heldSlot) {
        }

        @Override
        public void onBlockEditResult(BlockEditOutcome outcome) {
        }

        @Override
        public void onSurvivalChanged(long playerId, SurvivalState survival, long revision) {
        }

        @Override
        public void onEquipmentChanged(
                long playerId, Map<EquipmentSlot, ItemStack> equipment, long revision) {
        }

        @Override
        public void onContainerOpened(OpenContainer container) {
        }

        @Override
        public void onContainerUpdated(OpenContainer container) {
        }

        @Override
        public void onContainerClosed(long containerId, String reason) {
        }

        @Override
        public void onContainerOpenRejected(BlockPos position, String reason) {
        }

        @Override
        public void onContainerClickRejected(long containerId, int slotIndex, String reason) {
        }

        @Override
        public void onEntitySpawn(RemoteEntity entity) {
        }

        @Override
        public void onEntityUpdate(RemoteEntity entity) {
        }

        @Override
        public void onEntityRemove(int entityId) {
        }
    };

    private final ClientTransport transport;
    private final RegistryAccess registries;
    private final String username;
    private final ClientListener listener;
    private final ClientStateStore store;
    private final ClientPacketHandler handler;
    private final CompletableFuture<Void> loginFuture = new CompletableFuture<>();
    private final AtomicBoolean disconnectNotified = new AtomicBoolean();
    private volatile String closeReason;
    private volatile Thread readerThread;
    private final Map<Long, CompletableFuture<List<String>>> pendingSuggestions = new ConcurrentHashMap<>();

    private NetworkClient(
            ClientTransport transport,
            RegistryAccess registries,
            String username,
            ClientListener listener) {
        this.transport = transport;
        this.registries = registries;
        this.username = username;
        this.listener = listener;
        this.store = new ClientStateStore();
        this.store.username = username;
        this.handler = new ClientPacketHandler(this, store, registries, listener, loginFuture);
    }

    /**
     * 连接，使用从 {@code registries} 计算的内容指纹执行协议版本 2 登录握手，并在服务端接受登录后返回。
     *
     * @throws LoginRejectedException 当服务端因故拒绝登录时
     * @throws IOException 连接失败、协议失败或超时
     * @throws IllegalStateException 当 {@code registries} 未冻结时
     */
    public static NetworkClient connect(
            String host,
            int port,
            RegistryAccess registries,
            String username,
            Duration timeout) throws IOException {
        return connect(host, port, registries, username, timeout, NO_OP_LISTENER);
    }

    /** 与附加的监听器连接。 */
    public static NetworkClient connect(
            String host,
            int port,
            RegistryAccess registries,
            String username,
            Duration timeout,
            ClientListener listener) throws IOException {
        Objects.requireNonNull(host, "host");
        Objects.requireNonNull(registries, "registries");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(listener, "listener");
        int timeoutMillis = timeoutMillis(timeout);
        String fingerprint = ContentFingerprint.compute(registries);
        ClientTransport transport = ClientTransport.connect(host, port, timeoutMillis, 0);
        NetworkClient client = null;
        try {
            client = new NetworkClient(transport, registries, username, listener);
            client.startReader();
            client.sendPacket(new Packet.Hello(Protocol.VERSION, username, fingerprint));
            client.awaitLogin(timeout);
            return client;
        } catch (IOException | RuntimeException failure) {
            if (client != null) {
                client.closeAbort();
            } else {
                transport.close();
            }
            throw failure;
        }
    }

    /** 无需登录即可查询临时连接的服务端状态。 */
    public static ServerStatus ping(String host, int port, Duration timeout) throws IOException {
        Objects.requireNonNull(host, "host");
        int timeoutMillis = timeoutMillis(timeout);
        ClientTransport transport = ClientTransport.connect(host, port, timeoutMillis, timeoutMillis);
        try {
            transport.writePacket(new Packet.StatusRequest());
            Packet response;
            try {
                response = transport.readPacket();
            } catch (SocketTimeoutException timeoutFailure) {
                throw new IOException("Timed out waiting for status response", timeoutFailure);
            }
            if (response == null) {
                throw new ProtocolException("Connection closed before status response");
            }
            if (response instanceof Packet.StatusResponse status) {
                return ServerStatus.from(status);
            }
            throw new ProtocolException(
                    "Expected StatusResponse, got " + response.getClass().getSimpleName());
        } finally {
            transport.close();
        }
    }

    private static int timeoutMillis(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("Timeout must be positive: " + timeout);
        }
        long millis = timeout.toMillis();
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, millis));
    }

    private void startReader() {
        readerThread = Thread.ofVirtual()
                .name("modvoxel-client-reader-" + transport.localPort())
                .start(this::readerLoop);
    }

    private void awaitLogin(Duration timeout) throws IOException {
        try {
            loginFuture.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (ExecutionException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof LoginRejectedException rejected) {
                throw rejected;
            }
            if (cause instanceof IOException io) {
                throw io;
            }
            if (cause instanceof RuntimeException runtimeFailure) {
                throw runtimeFailure;
            }
            throw new IOException("Login failed", cause);
        } catch (TimeoutException timeoutFailure) {
            throw new IOException("Timed out waiting for login response", timeoutFailure);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for login response", interrupted);
        }
    }

    // ---------------------------------------------------------------- 状态快照

    /** 返回客户端状态的一致不可变快照。 */
    public ClientState state() {
        return store.snapshot();
    }

    /**
     * 等待直到快照与 {@code condition} 匹配或超时结束。
     *
     * @return 匹配的快照
     * @throws TimeoutException 如果超时先到
     */
    public ClientState await(Predicate<ClientState> condition, Duration timeout)
            throws TimeoutException, InterruptedException {
        return store.await(condition, timeout);
    }

    /** 等待直到连接关闭并记录断开原因。 */
    public ClientState awaitDisconnected(Duration timeout) throws TimeoutException, InterruptedException {
        return store.awaitDisconnected(timeout);
    }

    public boolean isConnected() {
        return store.isConnected();
    }

    // ---------------------------------------------------------------- 外出数据包

    /** 从服务端请求一个特定的区块列。 */
    public void requestChunk(int chunkX, int chunkZ) throws IOException {
        requireConnected();
        sendPacket(new Packet.ChunkRequest(chunkX, chunkZ));
    }

    /** 将本地玩家的位置、旋转、落地与飞行状态发送到服务端。 */
    public void sendMove(
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            boolean onGround,
            boolean flying) throws IOException {
        requireConnected();
        sendPacket(new Packet.ClientMove(x, y, z, yaw, pitch, onGround, flying));
    }

    /** 发送不声明额外移动标志的位置与旋转。 */
    public void sendMove(double x, double y, double z, float yaw, float pitch) throws IOException {
        sendMove(x, y, z, yaw, pitch, false, false);
    }

    /**
     * 开始使用快捷栏槽位中的消耗品；返回用于释放/取消的请求序列 id。
     */
    public long startUsingItem(int hotbarSlot) throws IOException {
        if (hotbarSlot < 0 || hotbarSlot >= Protocol.HOTBAR_SIZE) {
            throw new IllegalArgumentException(
                    "hotbarSlot must be in [0, " + (Protocol.HOTBAR_SIZE - 1) + "], got "
                            + hotbarSlot);
        }
        requireConnected();
        long sequence;
        synchronized (store.lock) {
            sequence = store.nextUseSequenceId;
            store.nextUseSequenceId = sequence == Long.MAX_VALUE ? Long.MIN_VALUE : sequence + 1L;
            store.lastRequestedUseSequenceId = sequence;
            store.lastRequestedUseSlot = hotbarSlot;
        }
        sendPacket(new Packet.UseItemRequest(sequence, UseItemAction.START, hotbarSlot));
        return sequence;
    }

    /**
     * 释放当前正在进行的消耗品使用。没有活动使用时为空操作。
     */
    public void stopUsingItem() throws IOException {
        requireConnected();
        long sequence;
        int slot;
        synchronized (store.lock) {
            if (store.itemUse != null && store.itemUse.active()) {
                sequence = store.itemUse.sequenceId();
                slot = store.itemUse.hotbarSlot();
            } else if (store.lastRequestedUseSequenceId >= 0 && store.lastRequestedUseSlot >= 0) {
                sequence = store.lastRequestedUseSequenceId;
                slot = store.lastRequestedUseSlot;
            } else {
                return;
            }
            store.lastRequestedUseSequenceId = -1L;
            store.lastRequestedUseSlot = -1;
        }
        sendPacket(new Packet.UseItemRequest(sequence, UseItemAction.STOP, slot));
    }

    /** 释放指定序列 id 的消耗品使用，使用最近一次请求的槽位。 */
    public void stopUsingItem(long sequenceId) throws IOException {
        requireConnected();
        int slot;
        synchronized (store.lock) {
            if (store.itemUse != null && store.itemUse.sequenceId() == sequenceId) {
                slot = store.itemUse.hotbarSlot();
            } else if (store.lastRequestedUseSequenceId == sequenceId) {
                slot = store.lastRequestedUseSlot;
            } else {
                return;
            }
            store.lastRequestedUseSequenceId = -1L;
            store.lastRequestedUseSlot = -1;
        }
        if (slot < 0) {
            return;
        }
        sendPacket(new Packet.UseItemRequest(sequenceId, UseItemAction.STOP, slot));
    }

    /** 开始使用快捷栏槽位的便捷入口，等价于 {@link #startUsingItem(int)}。 */
    public long useItem(int hotbarSlot) throws IOException {
        return startUsingItem(hotbarSlot);
    }

    /** 投掷快捷栏槽位中的喷溅/滞留药水或药箭；返回请求序列 id。 */
    public long throwItem(int hotbarSlot) throws IOException {
        if (hotbarSlot < 0 || hotbarSlot >= Protocol.HOTBAR_SIZE) {
            throw new IllegalArgumentException(
                    "hotbarSlot must be in [0, " + (Protocol.HOTBAR_SIZE - 1) + "], got "
                            + hotbarSlot);
        }
        requireConnected();
        long sequence;
        synchronized (store.lock) {
            sequence = store.nextUseSequenceId;
            store.nextUseSequenceId = sequence == Long.MAX_VALUE ? Long.MIN_VALUE : sequence + 1L;
            store.lastRequestedUseSequenceId = sequence;
            store.lastRequestedUseSlot = hotbarSlot;
        }
        sendPacket(new Packet.UseItemRequest(sequence, UseItemAction.THROW, hotbarSlot));
        return sequence;
    }

    /** 释放指定序列 id 的消耗品使用。 */
    public void stopUsingItem(long sequenceId, int hotbarSlot) throws IOException {
        if (hotbarSlot < 0 || hotbarSlot >= Protocol.HOTBAR_SIZE) {
            throw new IllegalArgumentException(
                    "hotbarSlot must be in [0, " + (Protocol.HOTBAR_SIZE - 1) + "], got "
                            + hotbarSlot);
        }
        requireConnected();
        sendPacket(new Packet.UseItemRequest(sequenceId, UseItemAction.STOP, hotbarSlot));
    }

    /** 请求使用/交互世界中的方块（例如床设置重生点）；返回请求序列 id。 */
    public long useBlock(BlockPos position) throws IOException {
        Objects.requireNonNull(position, "position");
        requireConnected();
        long sequence;
        synchronized (store.lock) {
            sequence = store.nextUseSequenceId;
            store.nextUseSequenceId = sequence == Long.MAX_VALUE ? Long.MIN_VALUE : sequence + 1L;
            store.lock.notifyAll();
        }
        sendPacket(new Packet.UseBlockRequest(sequence, position));
        return sequence;
    }

    /**
     * 请求服务端与实体交互、骑乘、下马或打开其库存；返回请求序列 id。
     *
     * @throws IllegalArgumentException 实体 id 为负或动作缺失
     */
    public long interactEntity(int entityId, dev.modvoxel.network.protocol.EntityInteractAction action)
            throws IOException {
        if (entityId < 0) {
            throw new IllegalArgumentException("entityId must not be negative");
        }
        Objects.requireNonNull(action, "action");
        requireConnected();
        long sequence;
        synchronized (store.lock) {
            sequence = store.nextUseSequenceId;
            store.nextUseSequenceId = sequence == Long.MAX_VALUE ? Long.MIN_VALUE : sequence + 1L;
            store.lock.notifyAll();
        }
        sendPacket(new Packet.EntityInteractRequest(sequence, entityId, action));
        return sequence;
    }

    /** 请求骑乘指定实体；服务端校验可骑乘/驯服/鞍状态。 */
    public long mountEntity(int entityId) throws IOException {
        return interactEntity(entityId,
                dev.modvoxel.network.protocol.EntityInteractAction.MOUNT);
    }

    /** 请求打开箱子船/矿车/坐骑的容器界面。 */
    public long openEntityInventory(int entityId) throws IOException {
        return interactEntity(entityId,
                dev.modvoxel.network.protocol.EntityInteractAction.OPEN_INVENTORY);
    }

    /** 发送当前载具控制输入；服务端仅接受骑乘者的输入。 */
    public void controlVehicle(int entityId, float forward, float strafe, boolean jumping)
            throws IOException {
        requireConnected();
        sendPacket(new Packet.VehicleControl(entityId, forward, strafe, jumping));
    }

    /** 请求离开当前载具。 */
    public long dismount() throws IOException {
        long sequence;
        int vehicleId;
        synchronized (store.lock) {
            sequence = store.nextUseSequenceId;
            store.nextUseSequenceId = sequence == Long.MAX_VALUE ? Long.MIN_VALUE : sequence + 1L;
            vehicleId = store.mountedVehicleId;
        }
        if (vehicleId > 0) {
            sendPacket(new Packet.EntityInteractRequest(
                    sequence, vehicleId,
                    dev.modvoxel.network.protocol.EntityInteractAction.DISMOUNT));
        }
        return sequence;
    }

    /** 向服务端发送一条聊天消息，服务端使用此客户端的用户名进行广播。 */
    public void sendChat(String message) throws IOException {
        Objects.requireNonNull(message, "message");
        requireConnected();
        sendPacket(new Packet.ChatSend(message));
    }

    /** 执行一条命令（自动补前导斜杠）。 */
    public void sendCommand(String command) throws IOException {
        Objects.requireNonNull(command, "command");
        String text = command.strip();
        if (!text.startsWith("/")) {
            text = "/" + text;
        }
        sendChat(text);
    }

    /** 请求服务端命令补全；结果通过 future 返回建议片段。 */
    public CompletableFuture<List<String>> suggestCommand(String input) throws IOException {
        Objects.requireNonNull(input, "input");
        requireConnected();
        long sequenceId;
        synchronized (store.lock) {
            sequenceId = store.nextSuggestionSequenceId++;
            if (store.nextSuggestionSequenceId <= 0) {
                store.nextSuggestionSequenceId = 1L;
            }
        }
        CompletableFuture<List<String>> future = new CompletableFuture<>();
        pendingSuggestions.put(sequenceId, future);
        try {
            sendPacket(new Packet.CommandSuggestRequest(sequenceId, input));
        } catch (IOException | RuntimeException failure) {
            pendingSuggestions.remove(sequenceId);
            throw failure;
        }
        return future;
    }

    void completeCommandSuggestion(Packet.CommandSuggestResponse response) {
        CompletableFuture<List<String>> future = pendingSuggestions.remove(response.sequenceId());
        if (future != null) {
            future.complete(response.suggestions());
        }
    }

    /** 请求在世界生成重生；仅在死亡时有效。 */
    public void respawn() throws IOException {
        requireConnected();
        sendPacket(new Packet.RespawnRequest());
    }

    /** 请求将库存堆栈移动到设备槽位（与装备的物品进行原子交换）。 */
    public void equip(EquipmentSlot slot, int inventorySlot) throws IOException {
        Objects.requireNonNull(slot, "slot");
        if (inventorySlot < 0 || inventorySlot >= Protocol.PLAYER_INVENTORY_SIZE) {
            throw new IllegalArgumentException(
                    "inventorySlot must be in [0, " + (Protocol.PLAYER_INVENTORY_SIZE - 1)
                            + "], got " + inventorySlot);
        }
        requireConnected();
        sendPacket(new Packet.EquipRequest(slot, inventorySlot));
    }

    /** 请求在 {@code position} 打开容器方块实体。 */
    public void openContainer(BlockPos position) throws IOException {
        Objects.requireNonNull(position, "position");
        requireConnected();
        sendPacket(new Packet.ContainerOpenRequest(position));
    }

    /**
     * 单击当前打开的容器中的槽位。槽位索引 {@code 0..slotCount-1} 地址容器槽位和 {@code slotCount..slotCount+35} 地址为玩家的 36 个库存槽位。
     */
    public void clickContainer(int slotIndex, int button, ContainerClickMode mode) throws IOException {
        Objects.requireNonNull(mode, "mode");
        requireConnected();
        long containerId;
        long revision;
        synchronized (store.lock) {
            if (store.openContainer == null) {
                throw new IOException("No open container");
            }
            containerId = store.openContainer.containerId();
            revision = store.openContainer.revision();
        }
        sendPacket(new Packet.ContainerClick(containerId, revision, slotIndex, button, mode));
    }

    /** 发送一次拖拽分配：{@code button} 0 为左键均分，1 为右键逐个放置。 */
    public void dragContainer(int button, List<Integer> slots) throws IOException {
        Objects.requireNonNull(slots, "slots");
        requireConnected();
        long containerId;
        long revision;
        synchronized (store.lock) {
            if (store.openContainer == null) {
                throw new IOException("No open container");
            }
            containerId = store.openContainer.containerId();
            revision = store.openContainer.revision();
        }
        sendPacket(new Packet.ContainerDrag(containerId, revision, button, slots));
    }

    /** 丢弃光标（{@code slotIndex == -1}）或某个槽位中的物品。 */
    public void dropContainer(int slotIndex, boolean all) throws IOException {
        requireConnected();
        long containerId;
        long revision;
        synchronized (store.lock) {
            if (store.openContainer == null) {
                throw new IOException("No open container");
            }
            containerId = store.openContainer.containerId();
            revision = store.openContainer.revision();
        }
        sendPacket(new Packet.ContainerDrop(containerId, revision, slotIndex, all));
    }

    /** 选择切石机结果物品。 */
    public void selectContainerResult(ResourceLocation resultItem) throws IOException {
        Objects.requireNonNull(resultItem, "resultItem");
        requireConnected();
        long containerId;
        long revision;
        synchronized (store.lock) {
            if (store.openContainer == null) {
                throw new IOException("No open container");
            }
            containerId = store.openContainer.containerId();
            revision = store.openContainer.revision();
        }
        sendPacket(new Packet.ContainerSelect(containerId, revision, resultItem));
    }

    /** 在附魔台菜单中选择一个候选附魔。 */
    public void selectContainerEnchant(int offerIndex) throws IOException {
        requireConnected();
        long containerId;
        long revision;
        synchronized (store.lock) {
            if (store.openContainer == null) {
                throw new IOException("No open container");
            }
            containerId = store.openContainer.containerId();
            revision = store.openContainer.revision();
        }
        sendPacket(new Packet.ContainerEnchant(containerId, revision, offerIndex));
    }

    /** 将当前菜单悬停槽位与玩家快捷栏槽位交换。 */
    public void swapContainerHotbar(int slotIndex, int hotbarSlot) throws IOException {
        requireConnected();
        long containerId;
        long revision;
        synchronized (store.lock) {
            if (store.openContainer == null) {
                throw new IOException("No open container");
            }
            containerId = store.openContainer.containerId();
            revision = store.openContainer.revision();
        }
        sendPacket(new Packet.ContainerSwapHotbar(containerId, revision, slotIndex, hotbarSlot));
    }

    /** 请求关闭当前打开的容器；当服务端确认时，状态清零。 */
    public void closeContainer() throws IOException {
        requireConnected();
        long containerId;
        synchronized (store.lock) {
            if (store.openContainer == null) {
                return;
            }
            containerId = store.openContainer.containerId();
        }
        sendPacket(new Packet.ContainerClose(containerId, "client close"));
    }

    /** 请求与指定实体商人打开交易界面。 */
    public void openTrade(int entityId) throws IOException {
        if (entityId < 0) {
            throw new IllegalArgumentException("entityId must not be negative: " + entityId);
        }
        requireConnected();
        sendPacket(new Packet.MerchantOpenRequest(entityId));
    }

    /** 选择当前交易界面的报价下标。 */
    public void selectTradeOffer(int offerIndex) throws IOException {
        if (offerIndex < 0 || offerIndex >= Protocol.MAX_MERCHANT_OFFERS) {
            throw new IllegalArgumentException("offerIndex out of range: " + offerIndex);
        }
        requireConnected();
        long tradeId;
        long revision;
        synchronized (store.lock) {
            if (store.openTrade == null) {
                throw new IOException("No open trade");
            }
            tradeId = store.openTrade.tradeId();
            revision = store.openTrade.revision();
        }
        sendPacket(new Packet.MerchantSelect(tradeId, revision, offerIndex));
    }

    /** 执行当前交易界面的选定报价；{@code shift} 为批量交易。 */
    public void tradeOffer(int offerIndex, boolean shift) throws IOException {
        if (offerIndex < 0 || offerIndex >= Protocol.MAX_MERCHANT_OFFERS) {
            throw new IllegalArgumentException("offerIndex out of range: " + offerIndex);
        }
        requireConnected();
        long tradeId;
        long revision;
        synchronized (store.lock) {
            if (store.openTrade == null) {
                throw new IOException("No open trade");
            }
            tradeId = store.openTrade.tradeId();
            revision = store.openTrade.revision();
        }
        sendPacket(new Packet.MerchantTrade(tradeId, revision, offerIndex, shift));
    }

    /** 请求关闭当前交易界面。 */
    public void closeTrade() throws IOException {
        requireConnected();
        long tradeId;
        synchronized (store.lock) {
            if (store.openTrade == null) {
                return;
            }
            tradeId = store.openTrade.tradeId();
        }
        sendPacket(new Packet.MerchantClose(tradeId, "client close"));
    }

    /** 请求选择 {@code [0, 8]} 中的快捷栏槽位{@code index}；服务端通过广播确认。 */
    public void selectHeldSlot(int index) throws IOException {
        if (index < 0 || index >= Protocol.HOTBAR_SIZE) {
            throw new IllegalArgumentException(
                    "Held slot must be in [0, " + (Protocol.HOTBAR_SIZE - 1) + "], got " + index);
        }
        requireConnected();
        sendPacket(new Packet.HeldSlot(index));
    }

    /** 使用 {@code hotbarSlot} 作为活动/工具槽位请求破坏 {@code target}。 */
    public long requestBreak(BlockPos target, int hotbarSlot) throws IOException {
        return requestBreak(target, hotbarSlot, null);
    }

    /**
     * 请求通过可选的预期方块状态检查来破坏 {@code target}。
     *
     * @return 将出现在相关 {@link BlockEditOutcome} 中的序列 id
     */
    public long requestBreak(BlockPos target, int hotbarSlot, BlockState expected) throws IOException {
        validateEditArguments(target, 0, hotbarSlot);
        WireBlockState expectedWire = toWireState(expected);
        return sendBlockEdit(BlockEditAction.BREAK, target, 0, hotbarSlot, expectedWire);
    }

    /**
     * 请求将持有的物品放置在 {@code target}（放置位置）。{@code faceIndex} 是从单击的支撑方块到 {@code target} 的 {@link dev.modvoxel.api.math.Direction} 序数；点击的支撑方块是 {@code target.offset(direction.opposite())}。
     */
    public long requestPlace(BlockPos target, int faceIndex, int hotbarSlot) throws IOException {
        return requestPlace(target, faceIndex, hotbarSlot, null);
    }

    /** 请求在放置位置放置可选的预期方块状态。 */
    public long requestPlace(BlockPos target, int faceIndex, int hotbarSlot, BlockState expected)
            throws IOException {
        validateEditArguments(target, faceIndex, hotbarSlot);
        WireBlockState expectedWire = toWireState(expected);
        return sendBlockEdit(BlockEditAction.PLACE, target, faceIndex, hotbarSlot, expectedWire);
    }

    private static void validateEditArguments(BlockPos target, int faceIndex, int hotbarSlot) {
        Objects.requireNonNull(target, "target");
        if (faceIndex < 0 || faceIndex > 5) {
            throw new IllegalArgumentException("faceIndex must be in [0, 5], got " + faceIndex);
        }
        if (hotbarSlot < 0 || hotbarSlot >= Protocol.HOTBAR_SIZE) {
            throw new IllegalArgumentException(
                    "hotbarSlot must be in [0, " + (Protocol.HOTBAR_SIZE - 1) + "], got " + hotbarSlot);
        }
    }

    private WireBlockState toWireState(BlockState expected) throws IOException {
        if (expected == null) {
            return null;
        }
        return ChunkCodec.toWire(registries, expected);
    }

    private long sendBlockEdit(
            BlockEditAction action,
            BlockPos target,
            int face,
            int hotbarSlot,
            WireBlockState expected) throws IOException {
        requireConnected();
        long sequence;
        synchronized (store.lock) {
            if (store.pendingEdits.size() >= ClientStateStore.MAX_PENDING_EDITS) {
                throw new IOException(
                        "Too many pending block edits (" + ClientStateStore.MAX_PENDING_EDITS + ")");
            }
            sequence = store.nextSequenceId;
            store.nextSequenceId = sequence == Long.MAX_VALUE ? Long.MIN_VALUE : sequence + 1L;
            store.pendingEdits.put(sequence, target);
        }
        try {
            sendPacket(new Packet.BlockEditRequest(
                    sequence, action, target, face, hotbarSlot, expected));
        } catch (IOException | RuntimeException failure) {
            synchronized (store.lock) {
                store.pendingEdits.remove(sequence);
            }
            throw failure;
        }
        return sequence;
    }

    private void requireConnected() throws IOException {
        if (!store.isConnected()) {
            throw new IOException("Client is not connected");
        }
    }

    void sendPacket(Packet packet) throws IOException {
        if (transport.isClosed()) {
            throw new IOException("Client connection is closed");
        }
        transport.writePacket(packet);
    }

    // ------------------------------------------------------------------ 断开/关闭

    /** 连接时发送断开连接通知并关闭套接字。 */
    public void disconnect(String reason) {
        Objects.requireNonNull(reason, "reason");
        if (transport.isClosed()) {
            return;
        }
        if (closeReason == null) {
            closeReason = reason;
        }
        if (store.isConnected()) {
            try {
                sendPacket(new Packet.Disconnect(reason));
            } catch (IOException ignored) {
                // 无论如何都要关闭。
            }
        }
        transport.close();
    }

    /** 关闭连接并短暂等待读取器线程记录断开连接。 */
    @Override
    public void close() {
        disconnect("Client closed");
        joinReader(1000);
    }

    private void closeAbort() {
        transport.close();
        joinReader(500);
    }

    private void joinReader(long millis) {
        Thread reader = readerThread;
        if (reader != null && reader != Thread.currentThread()) {
            try {
                reader.join(millis);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // ----------------------------------------------------------------读者循环

    private void readerLoop() {
        String reason = null;
        try {
            while (!transport.isClosed()) {
                Packet packet = transport.readPacket();
                if (packet == null) {
                    reason = closeReason != null ? closeReason : "Connection closed by server";
                    break;
                }
                String outcome = handler.handlePacket(packet);
                if (outcome != null) {
                    reason = outcome;
                    break;
                }
            }
        } catch (ProtocolException malformed) {
            reason = "Protocol error: " + malformed.getMessage();
            loginFuture.completeExceptionally(new IOException(reason, malformed));
        } catch (IOException failure) {
            reason = closeReason != null ? closeReason : "Connection error: " + failure.getMessage();
            loginFuture.completeExceptionally(new IOException(reason, failure));
        } catch (RuntimeException failure) {
            reason = "Client error: " + failure;
            loginFuture.completeExceptionally(new IOException(reason, failure));
        } finally {
            transport.close();
            if (reason == null) {
                reason = closeReason != null ? closeReason : "Connection closed";
            }
            String finalReason = reason;
            if (store.finishDisconnected(finalReason) && disconnectNotified.compareAndSet(false, true)) {
                deliver(() -> listener.onDisconnected(finalReason));
            }
            if (!loginFuture.isDone()) {
                loginFuture.completeExceptionally(new IOException("Connection closed: " + reason));
            }
            IOException closed = new IOException("Connection closed: " + reason);
            for (Map.Entry<Long, CompletableFuture<List<String>>> entry : pendingSuggestions.entrySet()) {
                java.util.concurrent.CompletableFuture<List<String>> future = pendingSuggestions.remove(entry.getKey());
                if (future != null) {
                    future.completeExceptionally(closed);
                }
            }
        }
    }

    void deliver(Runnable callback) {
        try {
            callback.run();
        } catch (RuntimeException failure) {
            System.err.println("[modvoxel-client] listener failed: " + failure);
        }
    }
}
