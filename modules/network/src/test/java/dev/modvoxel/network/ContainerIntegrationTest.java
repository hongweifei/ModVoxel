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

class ContainerIntegrationTest extends NetworkIntegrationTestBase {
    @Test
    void containerChestFurnaceClicksViewersAndRejections() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        NetworkClient bob = null;
        try {
            RecordingListener aliceEvents = new RecordingListener();
            RecordingListener bobEvents = new RecordingListener();
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10), aliceEvents);
            bob = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "bob",
                    Duration.ofSeconds(10), bobEvents);
            assertTrue(server.awaitPlayerCount(2, Duration.ofSeconds(10)));
            long aliceId = alice.state().playerId();
            alice.await(snapshot -> snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                    && snapshot.survival() != null, Duration.ofSeconds(10));

            int spawnY = (int) Math.floor(alice.state().spawnY());
            BlockPos chestPos = new BlockPos(10, spawnY, 10);
            BlockPos furnacePos = new BlockPos(7, spawnY, 7);
            createContainer(server, chestPos, ResourceLocation.parse("modvoxel.workstations:chest"),
                    ResourceLocation.parse("modvoxel.base:chest"));
            createContainer(server, furnacePos, ResourceLocation.parse("modvoxel.workstations:furnace"),
                    ResourceLocation.parse("modvoxel.base:furnace"));
            Item serverStone = serverItem(server, STONE);

            // 为双方观众敞开心扉；共享容器 id 和槽位。
            alice.openContainer(chestPos);
            ClientState aliceOpen = alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().position().equals(chestPos)
                    && snapshot.openContainer().slots().size() == 27, Duration.ofSeconds(10));
            long containerId = aliceOpen.openContainer().containerId();
            assertEquals(ResourceLocation.parse("modvoxel.base:chest"),
                    aliceOpen.openContainer().blockEntityType());
            for (ItemStack stack : aliceOpen.openContainer().slots()) {
                assertTrue(stack.isEmpty());
            }
            assertTrue(aliceOpen.openContainer().cursor().isEmpty());
            bob.openContainer(chestPos);
            bob.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().containerId() == containerId, Duration.ofSeconds(10));

            // 捡起 10 块石头放入箱子槽位 0；两个观看者都会看到槽位更新。
            setServerSlotAndAwait(server, alice, aliceId, 0, ItemStack.of(serverStone, 10));
            alice.clickContainer(27, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().cursor().count() == 10
                    && snapshot.inventory().get(0).isEmpty(), Duration.ofSeconds(10));
            assertEquals(0L, alice.state().openContainer().revision());
            alice.clickContainer(0, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().slots().get(0).count() == 10
                    && snapshot.openContainer().cursor().isEmpty()
                    && snapshot.openContainer().revision() == 1L, Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.openContainer().slots().get(0).count() == 10
                    && snapshot.openContainer().revision() == 1L, Duration.ofSeconds(10));

            // 合并到现有的箱子堆栈中。
            setServerSlotAndAwait(server, alice, aliceId, 1, ItemStack.of(serverStone, 5));
            alice.clickContainer(28, 0, ContainerClickMode.CLICK);
            alice.clickContainer(0, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().slots().get(0).count() == 15
                    && snapshot.openContainer().revision() == 2L, Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.openContainer().slots().get(0).count() == 15
                    && snapshot.openContainer().revision() == 2L, Duration.ofSeconds(10));

            // 右键单击拆分：一次放置一个，然后用左键单击合并剩余部分。
            setServerSlotAndAwait(server, alice, aliceId, 2, ItemStack.of(serverStone, 8));
            alice.clickContainer(29, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().cursor().count() == 8, Duration.ofSeconds(10));
            alice.clickContainer(1, 1, ContainerClickMode.RIGHT_CLICK);
            alice.await(snapshot -> snapshot.openContainer().slots().get(1).count() == 1
                    && snapshot.openContainer().cursor().count() == 7
                    && snapshot.openContainer().revision() == 3L, Duration.ofSeconds(10));
            alice.clickContainer(1, 1, ContainerClickMode.RIGHT_CLICK);
            alice.await(snapshot -> snapshot.openContainer().slots().get(1).count() == 2
                    && snapshot.openContainer().cursor().count() == 6
                    && snapshot.openContainer().revision() == 4L, Duration.ofSeconds(10));
            alice.clickContainer(1, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().slots().get(1).count() == 8
                    && snapshot.openContainer().cursor().isEmpty()
                    && snapshot.openContainer().revision() == 5L, Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.openContainer().slots().get(1).count() == 8
                    && snapshot.openContainer().revision() == 5L, Duration.ofSeconds(10));

            // 将宝箱槽位 0 提取到玩家库存槽位 3 中。
            alice.clickContainer(0, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().slots().get(0).isEmpty()
                    && snapshot.openContainer().cursor().count() == 15
                    && snapshot.openContainer().revision() == 6L, Duration.ofSeconds(10));
            alice.clickContainer(30, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.inventory().get(3).count() == 15
                    && snapshot.openContainer().cursor().isEmpty()
                    && snapshot.openContainer().revision() == 6L, Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.openContainer().slots().get(0).isEmpty()
                    && snapshot.openContainer().revision() == 6L, Duration.ofSeconds(10));

            // 按住 Shift 键并单击，将资金存入兼容的宝箱堆栈中，然后将其提取到玩家的库存中。
            setServerSlotAndAwait(server, alice, aliceId, 4, ItemStack.of(serverStone, 4));
            alice.clickContainer(31, 0, ContainerClickMode.SHIFT_CLICK);
            alice.await(snapshot -> snapshot.inventory().get(4).isEmpty()
                    && snapshot.openContainer().slots().get(1).count() == 12
                    && snapshot.openContainer().revision() == 7L, Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.openContainer().slots().get(1).count() == 12, Duration.ofSeconds(10));
            alice.clickContainer(1, 0, ContainerClickMode.SHIFT_CLICK);
            alice.await(snapshot -> snapshot.inventory().get(3).count() == 27
                    && snapshot.openContainer().slots().get(1).isEmpty()
                    && snapshot.openContainer().revision() == 8L, Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.openContainer().slots().get(1).isEmpty(), Duration.ofSeconds(10));

            // 过时的修订和超出范围的槽位拒绝。
            setServerSlotAndAwait(server, alice, aliceId, 5, ItemStack.of(serverStone, 1));
            try (RawConnection raw = new RawConnection(server.port())) {
                raw.send(hello("rawcontainer"));
                assertInstanceOf(Packet.LoginAccepted.class, raw.read());
                raw.send(new Packet.ContainerOpenRequest(chestPos));
                Packet.ContainerOpen rawOpen = raw.readUntil(Packet.ContainerOpen.class);
                assertNotNull(rawOpen);
                assertEquals(8L, rawOpen.revision());
                // Alice 修改了容器，推进了修订。
                alice.clickContainer(32, 0, ContainerClickMode.CLICK);
                alice.clickContainer(2, 0, ContainerClickMode.CLICK);
                alice.await(snapshot -> snapshot.openContainer().slots().get(2).count() == 1
                        && snapshot.openContainer().revision() == 9L, Duration.ofSeconds(10));
                raw.send(new Packet.ContainerClick(containerId, 8L, 0, 0, ContainerClickMode.CLICK));
                Packet.ContainerReject stale = assertInstanceOf(Packet.ContainerReject.class,
                        raw.readUntil(packet -> packet instanceof Packet.ContainerReject));
                assertTrue(stale.reason().contains("Stale container revision"), stale.reason());
                Packet.ContainerOpen resync = assertInstanceOf(Packet.ContainerOpen.class,
                        raw.readUntil(packet -> packet instanceof Packet.ContainerOpen open
                                && open.revision() == 9L));
                assertEquals(1, resync.slots().get(2).count());
            }
            assertTrue(server.awaitPlayerCount(2, Duration.ofSeconds(10)));

            alice.clickContainer(1000, 0, ContainerClickMode.CLICK);
            assertTrue(aliceEvents.await(events -> events.containerClickRejections.stream()
                    .anyMatch(entry -> entry.contains("Slot index out of range")), Duration.ofSeconds(10)));
            assertEquals(9L, alice.state().openContainer().revision());

            // 熔炉：开口关闭箱子，并且适用燃料/输入/输出限制。
            alice.openContainer(furnacePos);
            alice.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().position().equals(furnacePos)
                    && snapshot.openContainer().slots().size() == 3, Duration.ofSeconds(10));
            assertEquals(ResourceLocation.parse("modvoxel.base:furnace"),
                    alice.state().openContainer().blockEntityType());
            bob.openContainer(furnacePos);
            bob.await(snapshot -> snapshot.openContainer() != null
                    && snapshot.openContainer().position().equals(furnacePos)
                    && snapshot.openContainer().slots().size() == 3, Duration.ofSeconds(10));
            assertEquals(alice.state().openContainer().containerId(),
                    bob.state().openContainer().containerId());
            Item serverCoal = serverItem(server, ResourceLocation.parse("modvoxel.minerals:coal"));
            Item serverRawIron = serverItem(server, ResourceLocation.parse("modvoxel.minerals:raw_iron"));
            Item serverDirt = serverItem(server, ResourceLocation.parse("modvoxel.earth:dirt"));
            setServerSlotAndAwait(server, alice, aliceId, 0, ItemStack.of(serverCoal, 2));
            setServerSlotAndAwait(server, alice, aliceId, 1, ItemStack.of(serverRawIron, 2));
            setServerSlotAndAwait(server, alice, aliceId, 2, ItemStack.of(serverDirt, 1));

            // 非燃料不能放入燃料槽位；光标保留污垢。
            alice.clickContainer(3 + 2, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().cursor().count() == 1, Duration.ofSeconds(10));
            alice.clickContainer(1, 0, ContainerClickMode.CLICK);
            assertTrue(aliceEvents.await(events -> events.containerClickRejections.stream()
                    .anyMatch(entry -> entry.contains("Slot does not accept this item")), Duration.ofSeconds(10)));
            alice.await(snapshot -> snapshot.openContainer().cursor().count() == 1, Duration.ofSeconds(5));
            alice.clickContainer(3 + 2, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().cursor().isEmpty()
                    && snapshot.inventory().get(2).count() == 1, Duration.ofSeconds(10));

            // 按住 Shift 键点击燃油然后输入；容器拒绝不可熔炼的非燃料污垢。
            alice.clickContainer(3 + 0, 0, ContainerClickMode.SHIFT_CLICK);
            alice.await(snapshot -> snapshot.openContainer().slots().get(1).count() == 2
                    && snapshot.inventory().get(0).isEmpty()
                    && snapshot.openContainer().revision() == 1L, Duration.ofSeconds(10));
            long furnaceRevision = alice.state().openContainer().revision();
            alice.clickContainer(3 + 2, 0, ContainerClickMode.SHIFT_CLICK);
            assertTrue(aliceEvents.await(events -> events.containerClickRejections.stream()
                    .anyMatch(entry -> entry.contains("Container does not accept this item")), Duration.ofSeconds(10)));
            assertEquals(furnaceRevision, alice.state().openContainer().revision());
            assertEquals(1, alice.state().inventory().get(2).count());

            // 输入槽为空时炉子不会消耗燃料，因此输出槽拒绝检查期间容器修订保持稳定。
            alice.clickContainer(3 + 2, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().cursor().count() == 1, Duration.ofSeconds(10));
            alice.clickContainer(2, 0, ContainerClickMode.CLICK);
            assertTrue(aliceEvents.await(events -> events.containerClickRejections.stream()
                    .filter(entry -> entry.contains("Slot does not accept this item")).count() >= 2,
                    Duration.ofSeconds(10)));
            alice.clickContainer(3 + 2, 0, ContainerClickMode.CLICK);
            alice.await(snapshot -> snapshot.openContainer().cursor().isEmpty()
                    && snapshot.inventory().get(2).count() == 1, Duration.ofSeconds(10));

            // 最后加入可熔炼输入，验证输入槽接受与双观众同步；后续不再发送依赖修订号的点击。
            alice.clickContainer(3 + 1, 0, ContainerClickMode.SHIFT_CLICK);
            alice.await(snapshot -> snapshot.openContainer().slots().get(0).count() >= 1
                    && snapshot.openContainer().slots().get(0).item().equals(clientItem(
                            ResourceLocation.parse("modvoxel.minerals:raw_iron")))
                    && snapshot.inventory().get(1).isEmpty()
                    && snapshot.openContainer().revision() >= 2L, Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.openContainer().slots().get(0).count() >= 1
                    && snapshot.openContainer().slots().get(0).item().equals(clientItem(
                            ResourceLocation.parse("modvoxel.minerals:raw_iron"))),
                    Duration.ofSeconds(10));

            // 通过客户端请求关闭，然后无效/远开拒绝。
            alice.closeContainer();
            alice.await(snapshot -> snapshot.openContainer() == null, Duration.ofSeconds(10));
            assertTrue(aliceEvents.await(events -> events.containerClosed.stream()
                    .anyMatch(entry -> entry.contains("client close")), Duration.ofSeconds(10)));
            alice.openContainer(new BlockPos(10, spawnY + 1, 10));
            assertTrue(aliceEvents.await(events -> events.containerOpenRejections.stream()
                    .anyMatch(entry -> entry.contains("No container at target")), Duration.ofSeconds(10)));
            alice.openContainer(new BlockPos(100, spawnY, 100));
            assertTrue(aliceEvents.await(events -> events.containerOpenRejections.stream()
                    .anyMatch(entry -> entry.contains("out of reach")), Duration.ofSeconds(10)));
            assertNull(alice.state().openContainer());
            bob.closeContainer();
            bob.await(snapshot -> snapshot.openContainer() == null, Duration.ofSeconds(10));
            alice.close();
            bob.close();
            alice = null;
            bob = null;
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

}
