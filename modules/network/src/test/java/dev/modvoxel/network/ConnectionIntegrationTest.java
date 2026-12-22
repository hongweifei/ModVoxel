package dev.modvoxel.network;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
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
import dev.modvoxel.api.version.RuntimeVersion;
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

class ConnectionIntegrationTest extends NetworkIntegrationTestBase {
    @Test
    void fluidFlowBroadcastsLevelAndFallingStatesToClients() throws Exception {
        DedicatedServer server = startServer(null, 4, 1, 5000, 30000);
        NetworkClient alice = null;
        NetworkClient bob = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10));
            bob = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "bob",
                    Duration.ofSeconds(10));
            assertTrue(server.awaitPlayerCount(2, Duration.ofSeconds(10)));
            int sourceY = (int) Math.floor(alice.state().spawnY()) + 6;
            BlockPos source = new BlockPos(8, sourceY, 8);
            BlockPos below = new BlockPos(8, sourceY - 1, 8);
            BlockPos side = new BlockPos(9, sourceY, 8);
            server.callOnServer(world -> {
                Block air = world.registries().registry(Registries.BLOCK).getOrThrow(AIR);
                world.setBlockState(source, air.defaultState());
                world.setBlockState(below, air.defaultState());
                world.setBlockState(side, air.defaultState());
                return null;
            });
            Block water = clientRegistries().registry(Registries.BLOCK).getOrThrow(WATER);
            server.setBlock(source, serverBlock(server, WATER));
            java.util.function.Predicate<ClientState> flowed = snapshot -> {
                BlockState falling = snapshot.blockChanges().get(below);
                BlockState horizontal = snapshot.blockChanges().get(side);
                return falling != null && falling.block() == water
                        && Boolean.TRUE.equals(falling.values().get("falling"))
                        && horizontal != null && horizontal.block() == water
                        && Integer.valueOf(7).equals(horizontal.values().get("level"))
                        && Boolean.FALSE.equals(horizontal.values().get("falling"));
            };
            alice.await(flowed, Duration.ofSeconds(15));
            bob.await(flowed, Duration.ofSeconds(15));
        } finally {
            if (alice != null) {
                alice.close();
            }
            if (bob != null) {
                bob.close();
            }
            server.close();
        }
    }

    @Test
    void connectionLifecycleAndProtocolRejections() throws Exception {
        statusLoginChunksChatMovementAndCleanDisconnect();
        blockChangesBroadcastFromServerAndEventsAndSaveRoundTrips();
        protocolUsernameMagicContentAndMaxPlayersRejections();
        keepaliveKeepsResponsiveClientAliveAndTimesOutSilentClient();
        serverRejectsInvalidMovementChunkRequestsAndMalformedFrames();
    }

    private void statusLoginChunksChatMovementAndCleanDisconnect() throws Exception {
        DedicatedServer server = startServer(null, 4, 1, 5000, 30000);
        NetworkClient alice = null;
        NetworkClient bob = null;
        try {
            ServerStatus before = NetworkClient.ping("127.0.0.1", server.port(), Duration.ofSeconds(10));
            assertEquals(2, before.protocolVersion());
            assertEquals(Protocol.VERSION, before.protocolVersion());
            assertEquals(RuntimeVersion.text(), before.serverVersion());
            assertEquals(DedicatedServer.SERVER_VERSION, before.serverVersion());
            assertEquals("Network test server", before.motd());
            assertEquals(0, before.players());
            assertEquals(4, before.maxPlayers());

            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice", Duration.ofSeconds(10));
            bob = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "bob", Duration.ofSeconds(10));
            assertTrue(server.awaitPlayerCount(2, Duration.ofSeconds(10)));

            ClientState aliceState = alice.state();
            ClientState bobState = bob.state();
            assertTrue(aliceState.connected());
            assertEquals("alice", aliceState.username());
            assertTrue(aliceState.playerId() > 0);
            assertTrue(bobState.playerId() > 0);
            assertTrue(aliceState.playerId() != bobState.playerId());
            assertEquals(1234L, aliceState.seed());
            assertEquals(DIMENSION, aliceState.dimensionId());
            assertTrue(aliceState.spawnY() >= -64.0 && aliceState.spawnY() < 320.0);
            assertEquals(8.5, aliceState.spawnX());
            assertEquals(8.5, aliceState.spawnZ());

            awaitPlayer(server, alice, bobState.playerId(), "bob");
            awaitPlayer(server, bob, aliceState.playerId(), "alice");
            assertEquals(2, NetworkClient.ping("127.0.0.1", server.port(), Duration.ofSeconds(10)).players());

            // 生成区块 （0, 0）自动以半径 1 进行流式传输。
            ClientState withSpawn = alice.await(
                    snapshot -> snapshot.chunks().containsKey(new ChunkPos(0, 0)),
                    Duration.ofSeconds(15));
            assertSameChunk(
                    serverWireChunk(server, 0, 0),
                    clientWireChunk(withSpawn.chunks().get(new ChunkPos(0, 0)), -64));

            // 在自动半径之外显式区块请求。
            alice.requestChunk(2, -1);
            ClientState withRequested = alice.await(
                    snapshot -> snapshot.chunks().containsKey(new ChunkPos(2, -1)),
                    Duration.ofSeconds(15));
            Packet.ChunkData expected = serverWireChunk(server, 2, -1);
            Packet.ChunkData actual = clientWireChunk(withRequested.chunks().get(new ChunkPos(2, -1)), expected.minY());
            assertSameChunk(expected, actual);

            // 聊天会广播给所有登录的客户端，包括发送者。
            alice.sendChat("hello from alice");
            alice.await(snapshot -> snapshot.chatMessages().contains(new ChatEntry("alice", "hello from alice")),
                    Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.chatMessages().contains(new ChatEntry("alice", "hello from alice")),
                    Duration.ofSeconds(10));

            // 运动广播到达另一个客户端并触发新的区块周围的流式传输。
            long aliceId = alice.state().playerId();
            double moveY = aliceState.spawnY();
            alice.sendMove(40.5, moveY, 40.5, 45.0f, 10.0f);
            ClientState bobAfterMove = bob.await(
                    snapshot -> {
                        RemotePlayer player = snapshot.players().get(aliceId);
                        return player != null
                                && player.x() == 40.5
                                && player.y() == moveY
                                && player.z() == 40.5
                                && player.yaw() == 45.0f
                                && player.pitch() == 10.0f;
                    },
                    Duration.ofSeconds(10));
            RemotePlayer moved = bobAfterMove.players().get(aliceId);
            assertEquals(40.5, moved.x());
            assertEquals(40.5, moved.z());
            alice.await(snapshot -> snapshot.chunks().containsKey(new ChunkPos(2, 2)), Duration.ofSeconds(15));

            // 干净客户端发起的断开连接会从各处删除玩家。
            alice.disconnect("leaving");
            ClientState disconnected = alice.awaitDisconnected(Duration.ofSeconds(10));
            assertFalse(disconnected.connected());
            assertEquals("leaving", disconnected.disconnectReason());
            assertTrue(server.awaitPlayerCount(1, Duration.ofSeconds(10)));
            bob.await(snapshot -> !snapshot.players().containsKey(aliceId), Duration.ofSeconds(10));
            assertEquals(1, NetworkClient.ping("127.0.0.1", server.port(), Duration.ofSeconds(10)).players());

            bob.close();
            assertTrue(server.awaitPlayerCount(0, Duration.ofSeconds(10)));
        } finally {
            if (alice != null) {
                alice.close();
            }
            if (bob != null) {
                bob.close();
            }
            server.close();
        }
    }

    private void blockChangesBroadcastFromServerAndEventsAndSaveRoundTrips() throws Exception {
        Path saveFile = workspace.resolve("saved-world.mvxw");
        DedicatedServer server = startServer(saveFile, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        NetworkClient bob = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice", Duration.ofSeconds(10));
            bob = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "bob", Duration.ofSeconds(10));
            assertTrue(server.awaitPlayerCount(2, Duration.ofSeconds(10)));
            final NetworkClient aliceClient = alice;

            int blockY = server.callOnServer(world ->
                    Math.min(world.maxYExclusive() - 1, (int) Math.floor(aliceClient.state().spawnY()) + 2));
            BlockPos pos = new BlockPos(4, blockY, 4);
            BlockState torch = serverBlock(server, TORCH);
            BlockState clientTorch = clientBlock(TORCH);

            server.setBlock(pos, torch);
            alice.await(snapshot -> clientTorch.equals(snapshot.blockChanges().get(pos)), Duration.ofSeconds(10));
            bob.await(snapshot -> clientTorch.equals(snapshot.blockChanges().get(pos)), Duration.ofSeconds(10));

            // 突破发动机起火 BlockBreakEvent；服务端监听器广播电台。
            server.callOnServer(world -> {
                Inventory inventory = new Inventory(9);
                BlockActions.breakBlock(world, world.events(), inventory, -1, pos);
                return null;
            });
            BlockState clientAir = clientBlock(AIR);
            alice.await(snapshot -> clientAir.equals(snapshot.blockChanges().get(pos)), Duration.ofSeconds(10));
            bob.await(snapshot -> clientAir.equals(snapshot.blockChanges().get(pos)), Duration.ofSeconds(10));

            // 坚持一块石头方块并验证停止时写入的保存重新打开。
            BlockPos persisted = new BlockPos(5, blockY, 5);
            BlockState stone = serverBlock(server, STONE);
            BlockState clientStone = clientBlock(STONE);
            server.setBlock(persisted, stone);
            alice.await(snapshot -> clientStone.equals(snapshot.blockChanges().get(persisted)), Duration.ofSeconds(10));
            bob.await(snapshot -> clientStone.equals(snapshot.blockChanges().get(persisted)), Duration.ofSeconds(10));

            alice.close();
            bob.close();
            server.close();
            alice = null;
            bob = null;
            assertTrue(Files.isRegularFile(saveFile), "server must save the world on stop");
            try (GameRuntime loaded = GameRuntime.load(
                    RuntimeOptions.of(modsDir, 0L).withDimension(ResourceLocation.parse("modvoxel.base:starter")),
                    saveFile, List.of(), null)) {
                BlockState restored = loaded.world().getBlockState(persisted);
                ResourceLocation restoredId = loaded.registries().registry(Registries.BLOCK)
                        .keyOfOrThrow(restored.block()).location();
                assertEquals(STONE, restoredId);
                BlockState hollow = loaded.world().getBlockState(pos);
                ResourceLocation hollowId = loaded.registries().registry(Registries.BLOCK)
                        .keyOfOrThrow(hollow.block()).location();
                assertEquals(AIR, hollowId);
            }
        } finally {
            if (alice != null) {
                alice.close();
            }
            if (bob != null) {
                bob.close();
            }
            server.close();
        }
    }

    private void protocolUsernameMagicContentAndMaxPlayersRejections() throws Exception {
        DedicatedServer server = startServer(null, 1, 0, 5000, 30000);
        NetworkClient alice = null;
        try {
            try (RawConnection raw = new RawConnection(server.port())) {
                raw.send(new Packet.Hello(99, "future", serverFingerprint));
                Packet response = raw.read();
                Packet.LoginRejected rejected = assertInstanceOf(Packet.LoginRejected.class, response);
                assertTrue(rejected.reason().contains("protocol"), rejected.reason());
                assertTrue(rejected.reason().contains("99"), rejected.reason());
            }
            for (String invalidName : List.of("", "a".repeat(17), "bad name", "tab\tname")) {
                try (RawConnection raw = new RawConnection(server.port())) {
                    raw.send(hello(invalidName));
                    Packet response = raw.read();
                    Packet.LoginRejected rejected = assertInstanceOf(Packet.LoginRejected.class, response);
                    assertTrue(rejected.reason().contains("username"), "for '" + invalidName + "': " + rejected.reason());
                }
            }
            try (RawConnection raw = new RawConnection(server.port())) {
                raw.send(new Packet.Hello(Protocol.VERSION, "mismatch", "0".repeat(64)));
                Packet response = raw.read();
                Packet.LoginRejected rejected = assertInstanceOf(Packet.LoginRejected.class, response);
                assertTrue(rejected.reason().contains("Content mismatch"), rejected.reason());
                assertTrue(rejected.reason().contains(serverFingerprint.substring(0, 12)), rejected.reason());
                assertFalse(rejected.reason().contains(serverFingerprint), "full fingerprint must not leak");
            }
            try (RawConnection raw = new RawConnection(server.port())) {
                PacketWriter body = new PacketWriter();
                body.writeVarInt(PacketIds.HELLO);
                body.writeInt(0x12345678);
                body.writeVarInt(Protocol.VERSION);
                body.writeString("alice", Protocol.MAX_USERNAME_WIRE_LENGTH);
                body.writeString(serverFingerprint, Protocol.CONTENT_FINGERPRINT_LENGTH);
                raw.sendRaw(prefix(body.toByteArray()));
                Packet response = raw.read();
                Packet.Disconnect disconnect = assertInstanceOf(Packet.Disconnect.class, response);
                assertTrue(disconnect.reason().contains("magic"), disconnect.reason());
            }

            // 不匹配的注册表集计算的客户端侧因内容不匹配而被拒绝。
            GameRegistry emptyRegistries = new GameRegistry();
            emptyRegistries.freeze();
            LoginRejectedException mismatch = assertThrows(LoginRejectedException.class,
                    () -> NetworkClient.connect("127.0.0.1", server.port(), emptyRegistries, "other",
                            Duration.ofSeconds(10)));
            assertTrue(mismatch.reason().contains("Content mismatch"), mismatch.reason());
            assertTrue(mismatch.reason().contains(serverFingerprint.substring(0, 12)), mismatch.reason());
            assertFalse(mismatch.reason().contains(serverFingerprint), "full fingerprint must not leak");

            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice", Duration.ofSeconds(10));
            assertTrue(server.awaitPlayerCount(1, Duration.ofSeconds(10)));
            LoginRejectedException full = assertThrows(LoginRejectedException.class,
                    () -> NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "bob", Duration.ofSeconds(10)));
            assertTrue(full.reason().toLowerCase().contains("full"), full.reason());
            assertEquals(1, server.playerCount());
            alice.close();
            alice = null;
            assertTrue(server.awaitPlayerCount(0, Duration.ofSeconds(10)));
        } finally {
            if (alice != null) {
                alice.close();
            }
            server.close();
        }
    }

    private void keepaliveKeepsResponsiveClientAliveAndTimesOutSilentClient() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 100, 3000);
        NetworkClient alive = null;
        try {
            alive = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alive", Duration.ofSeconds(10));
            assertTrue(server.awaitPlayerCount(1, Duration.ofSeconds(10)));
            Thread.sleep(900);
            assertTrue(alive.isConnected(), "responsive client must stay connected via keepalive");
            assertEquals(1, server.playerCount());

            try (RawConnection silent = new RawConnection(server.port(), 10000)) {
                silent.send(hello("silent"));
                assertInstanceOf(Packet.LoginAccepted.class, silent.read());
                assertTrue(server.awaitPlayerCount(2, Duration.ofSeconds(10)));
                Packet.Disconnect timeout = silent.readUntil(Packet.Disconnect.class);
                assertNotNull(timeout, "server must disconnect an idle client");
                assertTrue(timeout.reason().contains("Timed out"), timeout.reason());
                assertTrue(server.awaitPlayerCount(1, Duration.ofSeconds(10)));
            }
            assertTrue(alive.isConnected(), "responsive client must survive another interval");
            alive.close();
            alive = null;
            assertTrue(server.awaitPlayerCount(0, Duration.ofSeconds(10)));
        } finally {
            if (alive != null) {
                alive.close();
            }
            server.close();
        }
    }

    private void serverRejectsInvalidMovementChunkRequestsAndMalformedFrames() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        try {
            try (RawConnection raw = new RawConnection(server.port())) {
                raw.send(hello("mover"));
                assertInstanceOf(Packet.LoginAccepted.class, raw.read());
                raw.send(new Packet.ClientMove(0.5, -1000.0, 0.5, 0.0f, 0.0f, false, false));
                Packet.Disconnect disconnect = raw.readUntil(Packet.Disconnect.class);
                assertNotNull(disconnect);
                assertTrue(disconnect.reason().contains("movement"), disconnect.reason());
            }
            assertTrue(server.awaitPlayerCount(0, Duration.ofSeconds(10)));
            try (RawConnection raw = new RawConnection(server.port())) {
                raw.send(hello("requester"));
                assertInstanceOf(Packet.LoginAccepted.class, raw.read());
                raw.send(new Packet.ChunkRequest(100, 100));
                Packet.Disconnect disconnect = raw.readUntil(Packet.Disconnect.class);
                assertNotNull(disconnect);
                assertTrue(disconnect.reason().toLowerCase().contains("chunk request"), disconnect.reason());
            }
            assertTrue(server.awaitPlayerCount(0, Duration.ofSeconds(10)));
            // 当连接仍处于预登录状态时，尾随有效负载字节将被拒绝。
            try (RawConnection raw = new RawConnection(server.port())) {
                raw.sendRaw(prefix(new byte[] {0, 0}));
                Packet.Disconnect disconnect = raw.readUntil(Packet.Disconnect.class);
                assertNotNull(disconnect);
                assertTrue(disconnect.reason().contains("Protocol error"), disconnect.reason());
                assertTrue(disconnect.reason().contains("trailing"), disconnect.reason());
            }
        } finally {
            server.close();
        }
    }

}
