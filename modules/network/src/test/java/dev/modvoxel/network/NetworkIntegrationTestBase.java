package dev.modvoxel.network;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DataComponentCodec;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.action.BlockBreakEvent;
import dev.modvoxel.engine.action.BlockPlaceEvent;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.network.client.BlockEditOutcome;
import dev.modvoxel.network.client.ChatEntry;
import dev.modvoxel.network.client.ClientListener;
import dev.modvoxel.network.client.ClientState;
import dev.modvoxel.network.client.LoginRejectedException;
import dev.modvoxel.network.client.NetworkClient;
import dev.modvoxel.network.client.OpenContainer;
import dev.modvoxel.network.client.RemoteEntity;
import dev.modvoxel.network.client.RemotePlayer;
import dev.modvoxel.network.client.ServerStatus;
import dev.modvoxel.network.client.SurvivalState;
import dev.modvoxel.network.protocol.BlockEditAction;
import dev.modvoxel.network.protocol.ContainerClickMode;
import dev.modvoxel.network.protocol.ChunkCodec;
import dev.modvoxel.network.protocol.ContentFingerprint;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.PacketCodec;
import dev.modvoxel.network.protocol.PacketIds;
import dev.modvoxel.network.protocol.PacketWriter;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.server.DedicatedServer;
import dev.modvoxel.network.server.PlayerSnapshot;
import dev.modvoxel.network.server.PlayerSurvival;
import dev.modvoxel.network.server.ServerConfig;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

abstract class NetworkIntegrationTestBase {
    static final ResourceLocation DIMENSION = ResourceLocation.parse("modvoxel.base:starter");
    static final ResourceLocation TORCH = ResourceLocation.parse("modvoxel.workstations:torch");
    static final ResourceLocation STONE = ResourceLocation.parse("modvoxel.stone:stone");
    static final ResourceLocation AIR = ResourceLocation.parse("modvoxel.base:air");
    static final ResourceLocation WATER = ResourceLocation.parse("modvoxel.base:water");

    static Path workspace;
    static Path modsDir;
    static GameRuntime clientRuntime;
    static String serverFingerprint;

    @BeforeAll
    static void prepareWorkspace() throws IOException {
        Path base = Path.of(System.getProperty("modvoxel.workDir", ".work")).toAbsolutePath().resolve("network-tests");
        Files.createDirectories(base);
        workspace = Files.createTempDirectory(base, "case-");
        String modJars = System.getProperty("modvoxel.modJars");
        assertNotNull(modJars, "modvoxel.modJars system property must be set by the build");
        modsDir = workspace.resolve("mods");
        Files.createDirectories(modsDir);
        for (String jar : modJars.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator))) {
            Path source = Path.of(jar);
            Files.copy(source, modsDir.resolve(source.getFileName()));
        }
        clientRuntime = GameRuntime.open(
                RuntimeOptions.of(modsDir, 77L).withDimension(ResourceLocation.parse("modvoxel.base:starter")),
                List.of(), null);
        serverFingerprint = ContentFingerprint.compute(clientRuntime.registries());
    }

    @AfterAll
    static void cleanWorkspace() {
        try {
            if (clientRuntime != null) {
                clientRuntime.close();
            }
        } finally {
            if (workspace != null && Files.exists(workspace)) {
                try (var walk = Files.walk(workspace)) {
                    walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException failure) {
                            throw new UncheckedIOException(failure);
                        }
                    });
                } catch (IOException failure) {
                    throw new UncheckedIOException("Failed to clean network test workspace", failure);
                }
            }
        }
    }

    static DedicatedServer startServer(
            Path saveFile,
            int maxPlayers,
            int chunkRadius,
            long keepaliveIntervalMillis,
            long keepaliveTimeoutMillis) throws IOException {
        ServerConfig.Builder builder = ServerConfig.builder()
                .bindHost("127.0.0.1")
                .port(0)
                .modsDirectory(modsDir)
                .seed(1234L)
                .maxPlayers(maxPlayers)
                .chunkRadius(chunkRadius)
                .motd("Network test server")
                .keepaliveIntervalMillis(keepaliveIntervalMillis)
                .keepaliveTimeoutMillis(keepaliveTimeoutMillis);
        if (saveFile != null) {
            builder.saveFile(saveFile);
        }
        DedicatedServer server = new DedicatedServer(builder.build(), message -> {
        });
        server.start();
        return server;
    }

    static RegistryAccess clientRegistries() {
        return clientRuntime.registries();
    }

    static BlockState clientBlock(ResourceLocation id) {
        return clientRuntime.registries().registry(Registries.BLOCK).getOrThrow(id).defaultState();
    }

    static BlockState serverBlock(DedicatedServer server, ResourceLocation id) {
        return server.callOnServer(world -> {
            Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
            return blocks.getOrThrow(id).defaultState();
        });
    }

    static Item serverItem(DedicatedServer server, ResourceLocation id) {
        return server.callOnServer(world -> world.registries().registry(Registries.ITEM).getOrThrow(id));
    }

    static Item clientItem(ResourceLocation id) {
        return clientRuntime.registries().registry(Registries.ITEM).getOrThrow(id);
    }

    static List<String> inventoryDescriptor(RegistryAccess registries, List<ItemStack> stacks) {
        return stacks.stream().map(stack -> itemDescriptor(registries, stack)).toList();
    }

    static void setServerSlotAndAwait(
            DedicatedServer server, NetworkClient client, long playerId, int slot, ItemStack stack)
            throws Exception {
        server.setPlayerSlot(playerId, slot, stack);
        String expected = itemDescriptor(server.registries(), stack);
        client.await(snapshot -> snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                && itemDescriptor(clientRegistries(), snapshot.inventory().get(slot)).equals(expected),
                Duration.ofSeconds(10));
    }

    static BlockEntity createContainer(
            DedicatedServer server, BlockPos position, ResourceLocation blockId, ResourceLocation typeId) {
        return server.callOnServer(world -> {
            Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
            world.setBlockState(position, blocks.getOrThrow(blockId).defaultState());
            return world.createBlockEntity(typeId, position);
        });
    }

    static Packet.Hello hello(String username) {
        return new Packet.Hello(Protocol.VERSION, username, serverFingerprint);
    }

    static Packet.ChunkData serverWireChunk(DedicatedServer server, int chunkX, int chunkZ) {
        return server.callOnServer(world -> {
            try {
                return ChunkCodec.encode(world.getOrCreateChunk(chunkX, chunkZ), world.registries(), world.minY());
            } catch (ProtocolException failure) {
                throw new UncheckedIOException(failure);
            }
        });
    }

    static Packet.ChunkData clientWireChunk(ChunkColumn chunk, int minY) {
        try {
            return ChunkCodec.encode(chunk, clientRegistries(), minY);
        } catch (ProtocolException failure) {
            throw new AssertionError("Failed to encode client chunk", failure);
        }
    }

    static void assertSameChunk(Packet.ChunkData expected, Packet.ChunkData actual) {
        assertEquals(expected.chunkX(), actual.chunkX());
        assertEquals(expected.chunkZ(), actual.chunkZ());
        assertEquals(expected.minY(), actual.minY());
        assertEquals(expected.sections().size(), actual.sections().size());
        for (int index = 0; index < expected.sections().size(); index++) {
            Packet.ChunkData.SectionData expectedSection = expected.sections().get(index);
            Packet.ChunkData.SectionData actualSection = actual.sections().get(index);
            assertEquals(expectedSection.palette(), actualSection.palette(),
                    "palette mismatch in section " + index);
            assertEquals(expectedSection.bitsPerEntry(), actualSection.bitsPerEntry(),
                    "bit width mismatch in section " + index);
            assertArrayEquals(expectedSection.words(), actualSection.words(),
                    "packed words mismatch in section " + index);
        }
    }

    static RemotePlayer awaitPlayer(DedicatedServer server, NetworkClient client, long playerId, String username)
            throws TimeoutException, InterruptedException {
        ClientState state = client.await(
                snapshot -> {
                    RemotePlayer player = snapshot.players().get(playerId);
                    return player != null && player.username().equals(username);
                },
                Duration.ofSeconds(10));
        return state.players().get(playerId);
    }

    static String itemDescriptor(RegistryAccess registries, ItemStack stack) {
        if (stack.isEmpty()) {
            return "empty";
        }
        ResourceLocation id = registries.registry(Registries.ITEM).keyOfOrThrow(stack.item()).location();
        String descriptor = id + "|" + stack.count() + "|" + stack.damage();
        if (!stack.components().isEmpty()) {
            descriptor += "|" + java.util.HexFormat.of().formatHex(
                    DataComponentCodec.encode(stack.components()));
        }
        return descriptor;
    }

    static void assertInventoryInSync(DedicatedServer server, NetworkClient client, long playerId)
            throws Exception {
        List<ItemStack> serverSlots = server.playerInventory(playerId);
        List<ItemStack> clientSlots = client.state().inventory();
        assertEquals(serverSlots.size(), clientSlots.size());
        assertEquals(Protocol.PLAYER_INVENTORY_SIZE, clientSlots.size());
        RegistryAccess serverRegistries = server.registries();
        for (int slot = 0; slot < serverSlots.size(); slot++) {
            assertEquals(itemDescriptor(serverRegistries, serverSlots.get(slot)),
                    itemDescriptor(clientRegistries(), clientSlots.get(slot)), "slot " + slot);
        }
    }

    static ResourceLocation serverBlockId(DedicatedServer server, BlockPos position) {
        return server.callOnServer(world -> {
            BlockState state = world.getBlockState(position);
            return world.registries().registry(Registries.BLOCK).keyOfOrThrow(state.block()).location();
        });
    }

    static byte[] prefix(byte[] body) {
        byte[] frame = new byte[4 + body.length];
        frame[0] = (byte) (body.length >>> 24);
        frame[1] = (byte) (body.length >>> 16);
        frame[2] = (byte) (body.length >>> 8);
        frame[3] = (byte) body.length;
        System.arraycopy(body, 0, frame, 4, body.length);
        return frame;
    }

    static final class RecordingListener implements ClientListener {
        private final Object eventMonitor = new Object();
        final AtomicInteger chunkEvents = new AtomicInteger();
        final AtomicInteger blockChanges = new AtomicInteger();
        final AtomicInteger playersChanges = new AtomicInteger();
        final AtomicInteger chatEvents = new AtomicInteger();
        final CopyOnWriteArrayList<String> disconnectReasons = new CopyOnWriteArrayList<>();
        final AtomicInteger inventoryChanges = new AtomicInteger();
        final CopyOnWriteArrayList<String> heldSlotEvents = new CopyOnWriteArrayList<>();
        final AtomicReference<BlockEditOutcome> lastEditResult = new AtomicReference<>();
        final Map<Long, SurvivalState> survivalEvents = new ConcurrentHashMap<>();
        final AtomicInteger equipmentEvents = new AtomicInteger();
        final Map<Long, Map<EquipmentSlot, ItemStack>> equipmentByPlayer = new ConcurrentHashMap<>();
        final CopyOnWriteArrayList<OpenContainer> containerUpdates = new CopyOnWriteArrayList<>();
        final CopyOnWriteArrayList<String> containerOpenRejections = new CopyOnWriteArrayList<>();
        final CopyOnWriteArrayList<String> containerClickRejections = new CopyOnWriteArrayList<>();
        final CopyOnWriteArrayList<String> containerClosed = new CopyOnWriteArrayList<>();
        final Map<Integer, RemoteEntity> spawnedEntities = new ConcurrentHashMap<>();
        final Map<Integer, RemoteEntity> updatedEntities = new ConcurrentHashMap<>();
        final Map<Integer, String> removedEntities = new ConcurrentHashMap<>();

        boolean await(Predicate<RecordingListener> condition, Duration timeout)
                throws InterruptedException {
            long deadline = System.nanoTime() + timeout.toNanos();
            synchronized (eventMonitor) {
                while (!condition.test(this)) {
                    long remainingNanos = deadline - System.nanoTime();
                    if (remainingNanos <= 0L) {
                        return condition.test(this);
                    }
                    long millis = remainingNanos / 1_000_000L;
                    int nanos = (int) (remainingNanos % 1_000_000L);
                    eventMonitor.wait(millis, nanos);
                }
                return true;
            }
        }

        private void signalEvent() {
            synchronized (eventMonitor) {
                eventMonitor.notifyAll();
            }
        }

        @Override
        public void onChunkReceived(ChunkColumn chunk) {
            chunkEvents.incrementAndGet();
            signalEvent();
        }

        @Override
        public void onBlockChanged(BlockPos position, BlockState state) {
            blockChanges.incrementAndGet();
            signalEvent();
        }

        @Override
        public void onPlayersChanged(java.util.Map<Long, RemotePlayer> players) {
            playersChanges.incrementAndGet();
            signalEvent();
        }

        @Override
        public void onChatMessage(String sender, String message) {
            chatEvents.incrementAndGet();
            signalEvent();
        }

        @Override
        public void onDisconnected(String reason) {
            disconnectReasons.add(reason);
            signalEvent();
        }

        @Override
        public void onInventoryChanged(List<ItemStack> slots, long revision, int heldSlot) {
            inventoryChanges.incrementAndGet();
            signalEvent();
        }

        @Override
        public void onHeldSlotChanged(long playerId, int heldSlot) {
            heldSlotEvents.add(playerId + ":" + heldSlot);
            signalEvent();
        }

        @Override
        public void onBlockEditResult(BlockEditOutcome outcome) {
            lastEditResult.set(outcome);
            signalEvent();
        }

        @Override
        public void onSurvivalChanged(long playerId, SurvivalState survival, long revision) {
            survivalEvents.put(playerId, survival);
            signalEvent();
        }

        @Override
        public void onEquipmentChanged(long playerId, Map<EquipmentSlot, ItemStack> equipment, long revision) {
            equipmentEvents.incrementAndGet();
            equipmentByPlayer.put(playerId, equipment);
            signalEvent();
        }

        @Override
        public void onContainerOpened(OpenContainer container) {
            containerUpdates.add(container);
            signalEvent();
        }

        @Override
        public void onContainerUpdated(OpenContainer container) {
            containerUpdates.add(container);
            signalEvent();
        }

        @Override
        public void onContainerClosed(long containerId, String reason) {
            containerClosed.add(containerId + ":" + reason);
            signalEvent();
        }

        @Override
        public void onContainerOpenRejected(BlockPos position, String reason) {
            containerOpenRejections.add(position + ":" + reason);
            signalEvent();
        }

        @Override
        public void onContainerClickRejected(long containerId, int slotIndex, String reason) {
            containerClickRejections.add(containerId + ":" + slotIndex + ":" + reason);
            signalEvent();
        }

        @Override
        public void onEntitySpawn(RemoteEntity entity) {
            spawnedEntities.put(entity.entityId(), entity);
            signalEvent();
        }

        @Override
        public void onEntityUpdate(RemoteEntity entity) {
            updatedEntities.put(entity.entityId(), entity);
            signalEvent();
        }

        @Override
        public void onEntityRemove(int entityId) {
            removedEntities.putIfAbsent(entityId, "removed");
            signalEvent();
        }
    }

    static final class RawConnection implements AutoCloseable {
        private final Socket socket;
        private final DataInputStream input;
        private final DataOutputStream output;

        RawConnection(int port) throws IOException {
            this(port, 10000);
        }

        RawConnection(int port, int soTimeoutMillis) throws IOException {
            socket = new Socket();
            socket.connect(new InetSocketAddress("127.0.0.1", port), 2000);
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(soTimeoutMillis);
            input = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 8192));
            output = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), 8192));
        }

        void send(Packet packet) throws IOException {
            output.write(PacketCodec.encodeFrame(packet));
            output.flush();
        }

        void sendRaw(byte[] frame) throws IOException {
            output.write(frame);
            output.flush();
        }

        Packet read() throws IOException {
            return PacketCodec.readFrame(input);
        }

        <T extends Packet> T readUntil(Class<T> type) throws IOException {
            Packet packet = readUntil(type::isInstance);
            return packet == null ? null : type.cast(packet);
        }

        Packet readUntil(Predicate<Packet> predicate) throws IOException {
            long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
            while (System.nanoTime() < deadline) {
                Packet packet = read();
                if (packet == null) {
                    return null;
                }
                if (predicate.test(packet)) {
                    return packet;
                }
            }
            throw new AssertionError("Timed out waiting for matching packet");
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }
}
