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

class SurvivalIntegrationTest extends NetworkIntegrationTestBase {
    @Test
    void survivalEquipmentDamageArmorDeathAndRespawn() throws Exception {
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
            long bobId = bob.state().playerId();
            SurvivalState defaultSurvival = new SurvivalState(20.0, 20, 5.0f, 0.0f, 300, false);

            ClientState initial = alice.await(snapshot ->
                    snapshot.survival() != null && snapshot.survival().equals(defaultSurvival)
                            && snapshot.equipment().size() == 6
                            && snapshot.playerSurvival().containsKey(aliceId)
                            && snapshot.playerSurvival().containsKey(bobId),
                    Duration.ofSeconds(10));
            assertEquals(0L, initial.survivalRevision());
            assertEquals(0L, initial.equipmentRevision());
            for (ItemStack stack : initial.equipment().values()) {
                assertTrue(stack.isEmpty());
            }
            assertTrue(initial.playerSurvival().get(bobId).equals(defaultSurvival));
            bob.await(snapshot -> snapshot.survival() != null
                    && snapshot.survival().equals(defaultSurvival)
                    && snapshot.playerSurvival().containsKey(aliceId), Duration.ofSeconds(10));

            // 显式的生存更新被广播到两个客户端。
            server.setPlayerSurvival(aliceId, 13.5, 15, 7.5f, 2.0f, 300, false);
            SurvivalState custom = new SurvivalState(13.5, 15, 7.5f, 2.0f, 300, false);
            alice.await(snapshot -> snapshot.survival().equals(custom)
                    && snapshot.survivalRevision() > 0, Duration.ofSeconds(10));
            bob.await(snapshot -> custom.equals(snapshot.playerSurvival().get(aliceId)), Duration.ofSeconds(10));
            assertTrue(aliceEvents.await(listener ->
                    custom.equals(listener.survivalEvents.get(aliceId)), Duration.ofSeconds(10)));
            assertTrue(bobEvents.await(listener ->
                    custom.equals(listener.survivalEvents.get(aliceId)), Duration.ofSeconds(10)));

            // 无护甲伤害。测试时食物 10 可防止 80-刻再生/饥饿。
            server.setPlayerSurvival(aliceId, 20.0, 10, 5.0f, 0.0f, 300, false);
            alice.await(snapshot -> snapshot.survival().health() == 20.0, Duration.ofSeconds(10));
            server.damagePlayer(aliceId, 4.0, "test");
            alice.await(snapshot -> snapshot.survival().health() == 16.0, Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.playerSurvival().get(aliceId).health() == 16.0, Duration.ofSeconds(10));

            // 通过 EquipRequest 装备盔甲；护甲可以减轻并增加耐久度。
            Item serverChestplate = serverItem(server, ResourceLocation.parse("modvoxel.equipment:iron_chestplate"));
            Item clientChestplate = clientItem(ResourceLocation.parse("modvoxel.equipment:iron_chestplate"));
            setServerSlotAndAwait(server, alice, aliceId, 5, ItemStack.of(serverChestplate, 1));
            long equipmentRevisionBefore = alice.state().equipmentRevision();
            alice.equip(EquipmentSlot.CHEST, 5);
            ClientState equipped = alice.await(snapshot ->
                    snapshot.equipment().get(EquipmentSlot.CHEST) != null
                            && !snapshot.equipment().get(EquipmentSlot.CHEST).isEmpty()
                            && snapshot.inventory().get(5).isEmpty(),
                    Duration.ofSeconds(10));
            assertEquals(clientChestplate, equipped.equipment().get(EquipmentSlot.CHEST).item());
            assertTrue(equipped.equipmentRevision() > equipmentRevisionBefore);
            assertTrue(bobEvents.await(listener -> {
                Map<EquipmentSlot, ItemStack> equipment = listener.equipmentByPlayer.get(aliceId);
                return equipment != null && !equipment.get(EquipmentSlot.CHEST).isEmpty();
            }, Duration.ofSeconds(10)));
            ItemStack serverEquipped = server.equipment(aliceId).get(EquipmentSlot.CHEST);
            assertEquals(ResourceLocation.parse("modvoxel.equipment:iron_chestplate"),
                    server.registries().registry(Registries.ITEM).keyOfOrThrow(serverEquipped.item()).location());

            server.damagePlayer(aliceId, 10.0, "armor");
            // 6 点护甲，0 点韧性，数量 10：有效=1.2 -> 10*（1-1.2/25）=9.52。
            ClientState afterArmorHit = alice.await(snapshot ->
                    Math.abs(snapshot.survival().health() - 6.48) < 1.0e-6, Duration.ofSeconds(10));
            assertEquals(2, afterArmorHit.equipment().get(EquipmentSlot.CHEST).damage());
            assertEquals(2, server.equipment(aliceId).get(EquipmentSlot.CHEST).damage());
            assertTrue(afterArmorHit.equipmentRevision() > equipped.equipmentRevision());

            // 损坏的头盔在下一个耐久度刻时破裂；胸甲也穿。
            server.setPlayerSurvival(aliceId, 20.0, 10, 5.0f, 0.0f, 300, false);
            alice.await(snapshot -> snapshot.survival().health() == 20.0, Duration.ofSeconds(10));
            Item serverHelmet = serverItem(server, ResourceLocation.parse("modvoxel.equipment:iron_helmet"));
            setServerSlotAndAwait(server, alice, aliceId, 6,
                    ItemStack.of(serverHelmet, 1, serverHelmet.maxDamage()));
            alice.equip(EquipmentSlot.HEAD, 6);
            alice.await(snapshot -> !snapshot.equipment().get(EquipmentSlot.HEAD).isEmpty()
                    && snapshot.inventory().get(6).isEmpty(), Duration.ofSeconds(10));
            server.damagePlayer(aliceId, 1.0, "armor-break");
            // 护甲 8，数量 1：有效=7.5 -> 0.7 伤害，生命值 19.3；头盔破损、胸部损伤 3.
            ClientState afterBreak = alice.await(snapshot ->
                    snapshot.equipment().get(EquipmentSlot.HEAD).isEmpty()
                            && snapshot.equipment().get(EquipmentSlot.CHEST).damage() == 3
                            && Math.abs(snapshot.survival().health() - 19.3) < 1.0e-6,
                    Duration.ofSeconds(10));
            assertTrue(afterBreak.equipment().get(EquipmentSlot.HEAD).isEmpty());
            assertTrue(server.equipment(aliceId).get(EquipmentSlot.HEAD).isEmpty());
            assertTrue(aliceEvents.await(listener -> {
                Map<EquipmentSlot, ItemStack> equipment = listener.equipmentByPlayer.get(aliceId);
                return equipment != null
                        && equipment.get(EquipmentSlot.HEAD).isEmpty()
                        && equipment.get(EquipmentSlot.CHEST).damage() == 3;
            }, Duration.ofSeconds(10)));

            // 不兼容的装甲槽位被拒绝，并且权威重新同步不变。
            setServerSlotAndAwait(server, alice, aliceId, 0,
                    ItemStack.of(serverItem(server, STONE), 1));
            int equipmentEventsBeforeInvalid = aliceEvents.equipmentEvents.get();
            alice.equip(EquipmentSlot.HEAD, 0);
            assertTrue(aliceEvents.await(listener ->
                    listener.equipmentEvents.get() > equipmentEventsBeforeInvalid,
                    Duration.ofSeconds(10)));
            assertEquals(1, alice.state().inventory().get(0).count());
            assertTrue(server.equipment(aliceId).get(EquipmentSlot.HEAD).isEmpty());

            // 手槽位接受普通物品；库存保留死亡/重生时的剩余部分。
            alice.equip(EquipmentSlot.MAIN_HAND, 0);
            alice.await(snapshot -> !snapshot.equipment().get(EquipmentSlot.MAIN_HAND).isEmpty()
                    && snapshot.inventory().get(0).isEmpty(), Duration.ofSeconds(10));
            assertEquals(STONE, clientRegistries().registry(Registries.ITEM)
                    .keyOfOrThrow(alice.state().equipment().get(EquipmentSlot.MAIN_HAND).item()).location());
            setServerSlotAndAwait(server, alice, aliceId, 1,
                    ItemStack.of(serverItem(server, STONE), 2));

            // 死亡掉落库存/设备、关闭容器并广播；RespawnRequest 恢复生成状态。
            server.damagePlayer(aliceId, 100.0, "death");
            alice.await(snapshot -> snapshot.survival().dead() && snapshot.survival().health() == 0.0,
                    Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.playerSurvival().get(aliceId).dead(), Duration.ofSeconds(10));
            alice.await(snapshot -> snapshot.inventory().stream().allMatch(ItemStack::isEmpty)
                    && snapshot.equipment().values().stream().allMatch(ItemStack::isEmpty),
                    Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.equipment().values().stream()
                    .allMatch(ItemStack::isEmpty), Duration.ofSeconds(10));
            boolean droppedItems = server.callOnServer(world -> world.entities().stream()
                    .anyMatch(ItemEntity.class::isInstance));
            assertTrue(droppedItems, "death must spawn item drops");
            alice.openContainer(new BlockPos(8, (int) Math.floor(alice.state().spawnY()), 8));
            assertTrue(aliceEvents.await(listener -> listener.containerOpenRejections.stream()
                    .anyMatch(entry -> entry.contains("Player is dead")), Duration.ofSeconds(10)));
            alice.respawn();
            ClientState respawned = alice.await(snapshot ->
                    !snapshot.survival().dead() && snapshot.survival().equals(defaultSurvival),
                    Duration.ofSeconds(10));
            assertTrue(respawned.equipment().get(EquipmentSlot.MAIN_HAND).isEmpty());
            assertTrue(respawned.inventory().get(1).isEmpty());
            PlayerSnapshot snapshotAfterRespawn = server.playerSnapshot(aliceId);
            assertEquals(8.5, snapshotAfterRespawn.x());
            assertEquals(8.5, snapshotAfterRespawn.z());
            assertEquals(0.0f, snapshotAfterRespawn.yaw());
            assertTrue(snapshotAfterRespawn.survival().equals(PlayerSurvival.defaultState()));
            bob.await(snapshot -> snapshot.playerSurvival().get(aliceId).equals(defaultSurvival),
                    Duration.ofSeconds(10));

            // 确定性耗尽会消耗下一次生存刻。
            server.setPlayerSurvival(aliceId, 20.0, 20, 5.0f, 4.5f, 300, false);
            alice.await(snapshot ->
                    Math.abs(snapshot.survival().exhaustion() - 0.5f) < 1.0e-4
                            && Math.abs(snapshot.survival().saturation() - 4.0f) < 1.0e-4,
                    Duration.ofSeconds(10));

            // 溺水会排出液体中的空气，并在离开液体时恢复。
            int headY = (int) Math.floor(alice.state().spawnY() + 1.8 * 0.85);
            BlockPos headPos = new BlockPos(8, headY, 8);
            server.callOnServer(world -> {
                Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
                world.setBlockState(headPos, blocks.getOrThrow(ResourceLocation.parse("modvoxel.base:water")).defaultState());
                return null;
            });
            alice.await(snapshot -> snapshot.survival().airSupply() < 300, Duration.ofSeconds(10));
            server.callOnServer(world -> {
                world.setBlockState(headPos, world.emptyState());
                return null;
            });
            alice.await(snapshot -> snapshot.survival().airSupply() == 300, Duration.ofSeconds(10));

            // 自然再生和饥饿遵循 80-刻的生存区间。
            server.setPlayerSurvival(aliceId, 10.0, 18, 5.0f, 0.0f, 300, false);
            alice.await(snapshot -> snapshot.survival().health() >= 11.0, Duration.ofSeconds(20));
            server.setPlayerSurvival(aliceId, 20.0, 0, 5.0f, 0.0f, 300, false);
            alice.await(snapshot -> snapshot.survival().health() < 20.0, Duration.ofSeconds(20));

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
