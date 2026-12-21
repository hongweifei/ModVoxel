package dev.modvoxel.network;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DataComponentValue;
import dev.modvoxel.api.content.DataComponents;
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

class PersistenceIntegrationTest extends NetworkIntegrationTestBase {
    @Test
    void playerDataPersistenceAndCorruptSidecarFailFast() throws Exception {
        Path saveFile = workspace.resolve("persist-world.mvxw");
        Path sidecar = saveFile.resolveSibling(saveFile.getFileName().toString() + ".players");
        DedicatedServer server = startServer(saveFile, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        NetworkClient bob = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10));
            alice.await(snapshot -> snapshot.survival() != null
                    && snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE, Duration.ofSeconds(10));
            long aliceId = alice.state().playerId();
            int spawnY = (int) Math.floor(alice.state().spawnY());
            BlockPos chestPos = new BlockPos(10, spawnY, 10);
            createContainer(server, chestPos, ResourceLocation.parse("modvoxel.workstations:chest"),
                    ResourceLocation.parse("modvoxel.base:chest"));
            Item serverStone = serverItem(server, STONE);
            Item serverChestplate = serverItem(server, ResourceLocation.parse("modvoxel.equipment:iron_chestplate"));

            alice.sendMove(12.5, alice.state().spawnY(), 9.5, 30.0f, 10.0f);
            assertTrue(server.awaitCondition(() -> {
                PlayerSnapshot snapshot = server.playerSnapshot(aliceId);
                return snapshot.x() == 12.5 && snapshot.z() == 9.5
                        && snapshot.yaw() == 30.0f && snapshot.pitch() == 10.0f;
            }, Duration.ofSeconds(10)));
            alice.selectHeldSlot(4);
            alice.await(snapshot -> snapshot.heldSlot() == 4, Duration.ofSeconds(10));
            setServerSlotAndAwait(server, alice, aliceId, 0, ItemStack.of(serverStone, 12));
            setServerSlotAndAwait(server, alice, aliceId, 1, ItemStack.of(serverChestplate, 1));
            alice.equip(EquipmentSlot.CHEST, 1);
            alice.await(snapshot -> !snapshot.equipment().get(EquipmentSlot.CHEST).isEmpty()
                    && snapshot.inventory().get(1).isEmpty(), Duration.ofSeconds(10));
            server.setPlayerSurvival(aliceId, 13.5, 15, 7.5f, 2.0f, 300, false);
            SurvivalState expectedSurvival = new SurvivalState(13.5, 15, 7.5f, 2.0f, 300, false);
            alice.await(snapshot -> snapshot.survival().equals(expectedSurvival), Duration.ofSeconds(10));

            ItemStack boundStone = ItemStack.of(serverStone, 3)
                    .withComponent(DataComponents.CUSTOM_NAME, "Bound Stone")
                    .withComponent(DataComponents.SIGN_TEXT, List.of("North", "South"))
                    .withComponent(DataComponents.CUSTOM_DATA, new DataComponentValue.MapValue(Map.of(
                            "origin", new DataComponentValue.StringValue("persist"))));
            setServerSlotAndAwait(server, alice, aliceId, 3, boundStone);

            // 将石头放入箱子中。
            setServerSlotAndAwait(server, alice, aliceId, 2, ItemStack.of(serverStone, 5));
            alice.openContainer(chestPos);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().slots().size() == 27, Duration.ofSeconds(10));
            alice.clickContainer(27 + 2, 0, ContainerClickMode.CLICK);
            alice.clickContainer(0, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().slots().get(0).count() == 5
                    && snapshot.inventory().get(2).isEmpty(), Duration.ofSeconds(10));
            alice.closeContainer();
            alice.await(snapshot -> snapshot.openContainer() == null, Duration.ofSeconds(10));

            List<String> aliceInventoryBefore = inventoryDescriptor(
                    server.registries(), server.playerInventory(aliceId));
            // 断开连接会立即保存玩家数据。
            alice.close();
            alice = null;
            assertTrue(server.awaitPlayerCount(0, Duration.ofSeconds(10)));
            assertTrue(Files.isRegularFile(sidecar), "disconnect must write player sidecar");

            // 让第二个玩家在线，这样服务端 stop 也会持续存在。
            bob = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "bob",
                    Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.survival() != null, Duration.ofSeconds(10));
            long bobId = bob.state().playerId();
            server.setPlayerSurvival(bobId, 17.0, 10, 5.0f, 1.0f, 300, false);
            SurvivalState bobSurvival = new SurvivalState(17.0, 10, 5.0f, 1.0f, 300, false);
            bob.await(snapshot -> snapshot.survival().equals(bobSurvival), Duration.ofSeconds(10));
            setServerSlotAndAwait(server, bob, bobId, 0, ItemStack.of(serverStone, 7));

            server.close();
            bob.close();
            bob = null;
            assertTrue(Files.isRegularFile(saveFile), "world save must exist");
            assertTrue(Files.isRegularFile(sidecar), "player sidecar must exist");

            // 在同一个保存中重新启动并验证已恢复的世界和玩家状态。
            DedicatedServer restarted = startServer(saveFile, 4, 0, 5000, 30000);
            NetworkClient alice2 = null;
            NetworkClient bob2 = null;
            NetworkClient charlie = null;
            try {
                alice2 = NetworkClient.connect("127.0.0.1", restarted.port(), clientRegistries(), "Alice",
                        Duration.ofSeconds(10));
                ClientState aliceState = alice2.await(snapshot ->
                        snapshot.survival() != null
                                && snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                                && snapshot.heldSlot() == 4
                                && snapshot.survival().equals(expectedSurvival),
                        Duration.ofSeconds(10));
                assertEquals("modvoxel.stone:stone|12|0",
                        itemDescriptor(clientRegistries(), aliceState.inventory().get(0)));
                assertEquals("modvoxel.equipment:iron_chestplate|1|0",
                        itemDescriptor(clientRegistries(), aliceState.equipment().get(EquipmentSlot.CHEST)));
                ItemStack restoredBoundStone = aliceState.inventory().get(3);
                assertEquals(3, restoredBoundStone.count());
                assertEquals("Bound Stone", restoredBoundStone
                        .getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
                assertEquals(List.of("North", "South"), restoredBoundStone
                        .getComponent(DataComponents.SIGN_TEXT).orElseThrow());
                assertEquals(new DataComponentValue.MapValue(Map.of(
                                "origin", new DataComponentValue.StringValue("persist"))),
                        restoredBoundStone.getComponent(DataComponents.CUSTOM_DATA).orElseThrow());
                long alice2Id = aliceState.playerId();
                PlayerSnapshot restoredAlice = restarted.playerSnapshot(alice2Id);
                assertEquals(12.5, restoredAlice.x());
                assertEquals(9.5, restoredAlice.z());
                assertEquals(30.0f, restoredAlice.yaw());
                assertEquals(10.0f, restoredAlice.pitch());
                assertEquals(4, restoredAlice.heldSlot());
                assertEquals(aliceInventoryBefore,
                        inventoryDescriptor(restarted.registries(), restoredAlice.inventory()));
                assertEquals("modvoxel.equipment:iron_chestplate|1|0",
                        itemDescriptor(restarted.registries(), restoredAlice.equipment().get(EquipmentSlot.CHEST)));
                assertEquals(13.5, restoredAlice.survival().health());
                assertEquals(15, restoredAlice.survival().food());
                assertEquals(300, restoredAlice.survival().airSupply());

                bob2 = NetworkClient.connect("127.0.0.1", restarted.port(), clientRegistries(), "bob",
                        Duration.ofSeconds(10));
                ClientState bobState = bob2.await(snapshot -> snapshot.survival() != null
                        && snapshot.survival().equals(bobSurvival)
                        && snapshot.inventory().size() == 36
                        && !snapshot.inventory().get(0).isEmpty(), Duration.ofSeconds(10));
                assertEquals("modvoxel.stone:stone|7|0",
                        itemDescriptor(clientRegistries(), bobState.inventory().get(0)));
                PlayerSnapshot restoredBob = restarted.playerSnapshot(bobState.playerId());
                assertEquals(17.0, restoredBob.survival().health());
                assertEquals(10, restoredBob.survival().food());
                assertEquals(300, restoredBob.survival().airSupply());

                // 新用户名获得新的默认值。
                charlie = NetworkClient.connect("127.0.0.1", restarted.port(), clientRegistries(), "charlie",
                        Duration.ofSeconds(10));
                SurvivalState defaults = new SurvivalState(20.0, 20, 5.0f, 0.0f, 300, false);
                ClientState charlieState = charlie.await(snapshot -> snapshot.survival() != null
                        && snapshot.survival().equals(defaults)
                        && snapshot.inventory().size() == 36, Duration.ofSeconds(10));
                for (ItemStack stack : charlieState.inventory()) {
                    assertTrue(stack.isEmpty());
                }
                for (ItemStack stack : charlieState.equipment().values()) {
                    assertTrue(stack.isEmpty());
                }
                assertEquals(0, charlieState.heldSlot());
                PlayerSnapshot fresh = restarted.playerSnapshot(charlieState.playerId());
                assertEquals(8.5, fresh.x());
                assertEquals(8.5, fresh.z());
                assertEquals(0, fresh.heldSlot());
                assertEquals(PlayerSurvival.defaultState(), fresh.survival());

                // 宝箱内容保留在世界保存中。
                alice2.openContainer(chestPos);
                alice2.await(snapshot -> snapshot.openContainer() != null
                        && snapshot.openContainer().slots().size() == 27
                        && snapshot.openContainer().slots().get(0).count() == 5, Duration.ofSeconds(10));
                alice2.closeContainer();
                alice2.await(snapshot -> snapshot.openContainer() == null, Duration.ofSeconds(10));
            } finally {
                if (alice2 != null) {
                    alice2.close();
                }
                if (bob2 != null) {
                    bob2.close();
                }
                if (charlie != null) {
                    charlie.close();
                }
                restarted.close();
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

        // 损坏或不受支持的播放器 sidecar 在启动时会快速失败。
        Path corruptSave = workspace.resolve("corrupt-world.mvxw");
        Path corruptSidecar = corruptSave.resolveSibling(corruptSave.getFileName().toString() + ".players");
        Files.writeString(corruptSidecar, "not-a-player-file");
        ServerConfig corruptConfig = ServerConfig.builder()
                .bindHost("127.0.0.1").port(0).modsDirectory(modsDir).seed(1234L)
                .saveFile(corruptSave).maxPlayers(4).chunkRadius(0).motd("test")
                .keepaliveIntervalMillis(5000).keepaliveTimeoutMillis(30000).build();
        DedicatedServer broken = new DedicatedServer(corruptConfig, message -> {
        });
        IOException corruptFailure = assertThrows(IOException.class, broken::start);
        assertTrue(corruptFailure.getMessage().contains("Failed to load player data"),
                corruptFailure.getMessage());
        broken.close();

        // 具有有效魔法的不受支持的版本。
        try (var out = new java.io.DataOutputStream(Files.newOutputStream(corruptSidecar))) {
            out.writeInt(0x4D56504C);
            out.writeInt(99);
            out.writeInt(0);
            out.write(new byte[32]);
        }
        DedicatedServer unsupported = new DedicatedServer(corruptConfig, message -> {
        });
        IOException versionFailure = assertThrows(IOException.class, unsupported::start);
        assertTrue(versionFailure.getMessage().contains("Unsupported player data version"),
                versionFailure.getMessage());
        unsupported.close();

        // 旧版本 2 的 sidecar 同样被严格拒绝。
        try (var out = new java.io.DataOutputStream(Files.newOutputStream(corruptSidecar))) {
            out.writeInt(0x4D56504C);
            out.writeInt(2);
            out.writeInt(0);
            out.write(new byte[32]);
        }
        DedicatedServer oldVersion = new DedicatedServer(corruptConfig, message -> {
        });
        IOException oldVersionFailure = assertThrows(IOException.class, oldVersion::start);
        assertTrue(oldVersionFailure.getMessage().contains("Unsupported player data version 2"),
                oldVersionFailure.getMessage());
        oldVersion.close();
    }

}
