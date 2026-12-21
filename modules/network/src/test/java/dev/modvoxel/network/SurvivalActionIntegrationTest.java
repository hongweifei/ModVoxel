package dev.modvoxel.network;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.network.client.ClientState;
import dev.modvoxel.network.client.NetworkClient;
import dev.modvoxel.network.client.RespawnPoint;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.UseItemStatus;
import dev.modvoxel.network.server.DedicatedServer;
import dev.modvoxel.network.server.PlayerRespawnPoint;
import dev.modvoxel.network.server.PlayerSnapshot;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurvivalActionIntegrationTest extends NetworkIntegrationTestBase {

    private static final ResourceLocation APPLE = ResourceLocation.parse("modvoxel.farming:apple");
    private static final ResourceLocation RED_BED = ResourceLocation.parse("modvoxel.color:red_bed");

    @Test
    void consumableUseCompletesCancelsAndRejectsFullFood() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        NetworkClient bob = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10));
            bob = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "bob",
                    Duration.ofSeconds(10));
            assertTrue(server.awaitPlayerCount(2, Duration.ofSeconds(10)));
            long aliceId = alice.state().playerId();
            alice.await(snapshot -> snapshot.survival() != null
                    && snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE,
                    Duration.ofSeconds(10));

            server.setPlayerSurvival(aliceId, 20.0, 10, 0.0f, 0.0f, 300, false);
            setServerSlotAndAwait(server, alice, aliceId, 0,
                    ItemStack.of(serverItem(server, APPLE), 2));
            alice.await(snapshot -> snapshot.survival().food() == 10
                    && snapshot.inventory().get(0).count() == 2, Duration.ofSeconds(10));

            long sequence = alice.startUsingItem(0);
            ClientState consumed = alice.await(snapshot -> snapshot.itemUse() != null
                    && snapshot.itemUse().sequenceId() == sequence
                    && snapshot.itemUse().status() == UseItemStatus.CONSUMED
                    && snapshot.survival().food() == 14
                    && Math.abs(snapshot.survival().saturation() - 2.4f) < 1.0e-4f
                    && snapshot.inventory().get(0).count() == 1,
                    Duration.ofSeconds(10));
            assertEquals(32, consumed.itemUse().ticksUsed());
            assertEquals(32, consumed.itemUse().requiredTicks());
            assertFalse(consumed.usingItem());
            bob.await(snapshot -> snapshot.playerSurvival().get(aliceId).food() == 14,
                    Duration.ofSeconds(10));

            // 释放取消保持物品与食物值。
            setServerSlotAndAwait(server, alice, aliceId, 0,
                    ItemStack.of(serverItem(server, APPLE), 2));
            server.setPlayerSurvival(aliceId, 20.0, 10, 0.0f, 0.0f, 300, false);
            alice.await(snapshot -> snapshot.inventory().get(0).count() == 2
                    && snapshot.survival().food() == 10, Duration.ofSeconds(10));
            long cancelSequence = alice.startUsingItem(0);
            alice.stopUsingItem();
            alice.await(snapshot -> snapshot.itemUse() != null
                    && snapshot.itemUse().sequenceId() == cancelSequence
                    && snapshot.itemUse().status() == UseItemStatus.CANCELLED,
                    Duration.ofSeconds(10));
            assertEquals(2, alice.state().inventory().get(0).count());
            assertEquals(10, alice.state().survival().food());

            // 切换槽位取消使用。
            long switchSequence = alice.startUsingItem(0);
            alice.selectHeldSlot(1);
            alice.await(snapshot -> snapshot.heldSlot() == 1
                    && snapshot.itemUse() != null
                    && snapshot.itemUse().sequenceId() == switchSequence
                    && snapshot.itemUse().status() == UseItemStatus.CANCELLED
                    && snapshot.itemUse().reason().equals("slot_changed"),
                    Duration.ofSeconds(10));
            assertEquals(2, alice.state().inventory().get(0).count());
            assertEquals(10, alice.state().survival().food());

            // 食物已满时拒绝开始。
            alice.selectHeldSlot(0);
            server.setPlayerSurvival(aliceId, 20.0, 20, 5.0f, 0.0f, 300, false);
            alice.await(snapshot -> snapshot.heldSlot() == 0
                    && snapshot.survival().food() == 20, Duration.ofSeconds(10));
            long rejectedSequence = alice.startUsingItem(0);
            alice.await(snapshot -> snapshot.itemUse() != null
                    && snapshot.itemUse().sequenceId() == rejectedSequence
                    && snapshot.itemUse().status() == UseItemStatus.REJECTED,
                    Duration.ofSeconds(10));
            assertFalse(alice.state().usingItem());
            assertEquals(2, alice.state().inventory().get(0).count());
            assertInventoryInSync(server, alice, aliceId);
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
    void deathDropsItemsRespawningAtBedAndPersistsRespawnPoint() throws Exception {
        Path saveFile = workspace.resolve("survival-bed.mvxw");
        DedicatedServer server = startServer(saveFile, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        NetworkClient bob = null;
        double expectedRespawnY = Double.NaN;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10));
            bob = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "bob",
                    Duration.ofSeconds(10));
            assertTrue(server.awaitPlayerCount(2, Duration.ofSeconds(10)));
            long aliceId = alice.state().playerId();
            long bobId = bob.state().playerId();
            int spawnY = (int) Math.floor(alice.state().spawnY());
            expectedRespawnY = spawnY + 0.5625;
            BlockPos bedPos = new BlockPos(10, spawnY, 8);
            server.callOnServer(world -> {
                world.setBlockState(new BlockPos(10, spawnY - 1, 8),
                        world.registries().registry(dev.modvoxel.api.registry.Registries.BLOCK)
                                .getOrThrow(ResourceLocation.parse("modvoxel.stone:stone")).defaultState());
                world.setBlockState(bedPos, world.registries()
                        .registry(dev.modvoxel.api.registry.Registries.BLOCK)
                        .getOrThrow(RED_BED).defaultState());
                world.setBlockState(bedPos.x(), bedPos.y() + 1, bedPos.z(), world.emptyState());
                world.setBlockState(bedPos.x(), bedPos.y() + 2, bedPos.z(), world.emptyState());
                return null;
            });
            alice.await(snapshot -> snapshot.survival() != null, Duration.ofSeconds(10));
            long useSequence = alice.useBlock(bedPos);
            ClientState withBed = alice.await(snapshot -> snapshot.respawnPoint() != null
                    && snapshot.lastBlockUse() != null
                    && snapshot.lastBlockUse().sequenceId() == useSequence
                    && snapshot.lastBlockUse().accepted(),
                    Duration.ofSeconds(10));
            RespawnPoint expectedBed = new RespawnPoint(
                    DIMENSION, bedPos.x() + 0.5, bedPos.y() + 0.5625, bedPos.z() + 0.5);
            assertEquals(expectedBed, withBed.respawnPoint());
            PlayerRespawnPoint serverPoint = server.playerRespawnPoint(aliceId).orElseThrow();
            assertEquals(expectedBed.dimensionId(), serverPoint.dimensionId());
            assertEquals(expectedBed.x(), serverPoint.x(), 1.0e-9);
            assertEquals(expectedBed.y(), serverPoint.y(), 1.0e-9);
            assertEquals(expectedBed.z(), serverPoint.z(), 1.0e-9);

            // 死亡掉落库存、清空玩家槽位并广播，随后在床边重生。
            setServerSlotAndAwait(server, alice, aliceId, 0,
                    ItemStack.of(serverItem(server, STONE), 3));
            server.damagePlayer(aliceId, 100.0, "death");
            alice.await(snapshot -> snapshot.survival().dead()
                    && snapshot.inventory().stream().allMatch(ItemStack::isEmpty),
                    Duration.ofSeconds(10));
            bob.await(snapshot -> snapshot.playerSurvival().get(aliceId).dead(),
                    Duration.ofSeconds(10));
            boolean dropped = server.callOnServer(world -> world.entities().stream()
                    .anyMatch(ItemEntity.class::isInstance));
            assertTrue(dropped, "death must spawn item entities with dropped stacks");

            alice.respawn();
            ClientState respawned = alice.await(snapshot -> !snapshot.survival().dead()
                    && snapshot.survival().health() == 20.0
                    && snapshot.respawnPoint() != null,
                    Duration.ofSeconds(10));
            assertEquals(expectedBed, respawned.respawnPoint());
            PlayerSnapshot snapshot = server.playerSnapshot(aliceId);
            assertEquals(expectedBed.x(), snapshot.x(), 1.0e-9);
            assertEquals(expectedBed.y(), snapshot.y(), 1.0e-9);
            assertEquals(expectedBed.z(), snapshot.z(), 1.0e-9);
            assertEquals(expectedBed.dimensionId(), snapshot.respawnPoint().dimensionId());
            bob.await(snapshotState -> !snapshotState.playerSurvival().get(aliceId).dead()
                    && snapshotState.playerSurvival().get(aliceId).health() == 20.0,
                    Duration.ofSeconds(10));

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

        DedicatedServer restarted = startServer(saveFile, 4, 0, 5000, 30000);
        NetworkClient restored = null;
        try {
            restored = NetworkClient.connect("127.0.0.1", restarted.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10));
            ClientState state = restored.await(snapshot -> snapshot.survival() != null
                    && snapshot.respawnPoint() != null, Duration.ofSeconds(10));
            assertEquals(new RespawnPoint(DIMENSION, 10.5, expectedRespawnY, 8.5),
                    state.respawnPoint());
            PlayerRespawnPoint persisted = restarted.playerRespawnPoint(state.playerId()).orElseThrow();
            assertEquals(DIMENSION, persisted.dimensionId());
            assertEquals(10.5, persisted.x(), 1.0e-9);
            assertEquals(expectedRespawnY, persisted.y(), 1.0e-9);
            assertEquals(8.5, persisted.z(), 1.0e-9);
        } finally {
            if (restored != null) {
                restored.close();
            }
            restarted.close();
        }
    }

    @Test
    void keepInventoryPreservesDeadPlayersItems() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10));
            assertTrue(server.awaitPlayerCount(1, Duration.ofSeconds(10)));
            long aliceId = alice.state().playerId();
            server.setKeepInventory(true);
            alice.await(snapshot -> snapshot.survival() != null, Duration.ofSeconds(10));
            setServerSlotAndAwait(server, alice, aliceId, 0,
                    ItemStack.of(serverItem(server, STONE), 5));
            server.damagePlayer(aliceId, 100.0, "death");
            alice.await(snapshot -> snapshot.survival().dead()
                    && snapshot.inventory().get(0).count() == 5, Duration.ofSeconds(10));
            boolean dropped = server.callOnServer(world -> world.entities().stream()
                    .anyMatch(ItemEntity.class::isInstance));
            assertFalse(dropped, "keepInventory skips death item entities");
            alice.respawn();
            ClientState respawned = alice.await(snapshot -> !snapshot.survival().dead()
                    && snapshot.inventory().get(0).count() == 5, Duration.ofSeconds(10));
            assertEquals(5, respawned.inventory().get(0).count());
        } finally {
            if (alice != null) {
                alice.close();
            }
            server.close();
        }
    }

    @Test
    void authoritativeFallDamageHonorsHeightFlagsAndDeath() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10));
            assertTrue(server.awaitPlayerCount(1, Duration.ofSeconds(10)));
            long aliceId = alice.state().playerId();
            alice.await(snapshot -> snapshot.survival() != null, Duration.ofSeconds(10));
            double spawnY = alice.state().spawnY();
            double x = alice.state().spawnX();
            double z = alice.state().spawnZ();
            server.callOnServer(world -> {
                world.setBlockState(new BlockPos(8, (int) spawnY - 1, 8),
                        world.registries().registry(dev.modvoxel.api.registry.Registries.BLOCK)
                                .getOrThrow(ResourceLocation.parse("modvoxel.stone:stone")).defaultState());
                world.setBlockState(new BlockPos(8, (int) spawnY, 8), world.emptyState());
                world.setBlockState(new BlockPos(8, (int) spawnY + 1, 8), world.emptyState());
                return null;
            });

            // 4 格以内安全落地。
            alice.sendMove(x, spawnY + 2.0, z, 0.0f, 0.0f);
            alice.sendMove(x, spawnY, z, 0.0f, 0.0f);
            server.awaitServerTicks(2, Duration.ofSeconds(10));
            assertEquals(20.0, alice.state().survival().health(), 1.0e-9);

            // 8 格坠落造成 ceil(8 - 3) = 5 点伤害。
            alice.sendMove(x, spawnY + 8.0, z, 0.0f, 0.0f);
            alice.sendMove(x, spawnY, z, 0.0f, 0.0f);
            alice.await(snapshot -> Math.abs(snapshot.survival().health() - 15.0) < 1.0e-9,
                    Duration.ofSeconds(10));
            assertEquals(15.0, server.playerSnapshot(aliceId).survival().health(), 1.0e-9);

            // 飞行保护重置坠落累计。
            server.setPlayerSurvival(aliceId, 20.0, 20, 5.0f, 0.0f, 300, false);
            alice.await(snapshot -> snapshot.survival().health() == 20.0, Duration.ofSeconds(10));
            alice.sendMove(x, spawnY + 8.0, z, 0.0f, 0.0f, false, true);
            alice.sendMove(x, spawnY, z, 0.0f, 0.0f, true, false);
            server.awaitServerTicks(2, Duration.ofSeconds(10));
            assertEquals(20.0, alice.state().survival().health(), 1.0e-9);

            // 致命高度坠落会死亡并进入重生流程。
            alice.sendMove(x, spawnY + 30.0, z, 0.0f, 0.0f, false, false);
            alice.sendMove(x, spawnY, z, 0.0f, 0.0f, true, false);
            alice.await(snapshot -> snapshot.survival().dead()
                    && snapshot.survival().health() == 0.0, Duration.ofSeconds(10));
            alice.respawn();
            alice.await(snapshot -> !snapshot.survival().dead()
                    && snapshot.survival().health() == 20.0, Duration.ofSeconds(10));
        } finally {
            if (alice != null) {
                alice.close();
            }
            server.close();
        }
    }
}
