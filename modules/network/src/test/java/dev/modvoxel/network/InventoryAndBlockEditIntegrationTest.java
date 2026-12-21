package dev.modvoxel.network;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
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

class InventoryAndBlockEditIntegrationTest extends NetworkIntegrationTestBase {
    @Test
    void inventoryBlockEditsAndSequenceRejections() throws Exception {
        inventorySnapshotHeldSlotValidationAndAuthoritativeSync();
        authoritativeBlockEditsBreakPlaceValidationAndCancellation();
        duplicateSequenceIdsAndMalformedBlockEditPacketsAreRejected();
    }

    private void inventorySnapshotHeldSlotValidationAndAuthoritativeSync() throws Exception {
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

            ClientState initial = alice.await(
                    snapshot -> snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                            && snapshot.inventoryRevision() == 0L
                            && snapshot.heldSlot() == 0,
                    Duration.ofSeconds(10));
            assertEquals(Protocol.PLAYER_INVENTORY_SIZE, initial.inventory().size());
            for (ItemStack stack : initial.inventory()) {
                assertTrue(stack.isEmpty());
            }
            assertNull(initial.lastEditResult());
            assertTrue(initial.editResults().isEmpty());
            assertEquals(Protocol.PLAYER_INVENTORY_SIZE, server.playerInventory(aliceId).size());
            assertTrue(server.playerInventory(aliceId).stream().allMatch(ItemStack::isEmpty));
            assertTrue(aliceEvents.await(events -> events.inventoryChanges.get() == 1,
                    Duration.ofSeconds(10)));
            assertTrue(bobEvents.await(events -> events.inventoryChanges.get() == 1,
                    Duration.ofSeconds(10)));

            alice.selectHeldSlot(3);
            alice.await(snapshot -> snapshot.heldSlot() == 3 && snapshot.inventoryRevision() == 1L,
                    Duration.ofSeconds(10));
            assertTrue(aliceEvents.await(events -> events.heldSlotEvents.contains(aliceId + ":3"),
                    Duration.ofSeconds(10)));
            assertTrue(bobEvents.await(events -> events.heldSlotEvents.contains(aliceId + ":3"),
                    Duration.ofSeconds(10)));
            assertTrue(aliceEvents.heldSlotEvents.contains(aliceId + ":3"));
            final NetworkClient connectedAlice = alice;
            assertThrows(IllegalArgumentException.class, () -> connectedAlice.selectHeldSlot(9));
            assertThrows(IllegalArgumentException.class, () -> connectedAlice.selectHeldSlot(-1));

            Item serverTorch = server.registries().registry(Registries.ITEM).getOrThrow(TORCH);
            int bobInventoryEventsBefore = bobEvents.inventoryChanges.get();
            server.setPlayerSlot(aliceId, 0, ItemStack.of(serverTorch, 2));
            ClientState afterSlot = alice.await(
                    snapshot -> snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                            && !snapshot.inventory().get(0).isEmpty()
                            && snapshot.inventory().get(0).count() == 2
                            && snapshot.inventoryRevision() == 2L,
                    Duration.ofSeconds(10));
            Item clientTorch = clientRuntime.registries().registry(Registries.ITEM).getOrThrow(TORCH);
            assertEquals(clientTorch, afterSlot.inventory().get(0).item());
            assertEquals(2, afterSlot.inventory().get(0).count());
            assertEquals(bobInventoryEventsBefore, bobEvents.inventoryChanges.get(),
                    "inventory updates are private to the owning player");
            assertInventoryInSync(server, alice, aliceId);
            assertEquals(2, server.playerInventory(aliceId).get(0).count());
            assertEquals(TORCH, server.registries().registry(Registries.ITEM)
                    .keyOfOrThrow(server.playerInventory(aliceId).get(0).item()).location());

            assertThrows(IllegalArgumentException.class,
                    () -> server.setPlayerSlot(aliceId, 36, ItemStack.EMPTY));
            assertThrows(IllegalArgumentException.class,
                    () -> server.setPlayerSlot(999L, 0, ItemStack.EMPTY));

            // 原始客户端发送超出范围的 HeldSlot 会因协议错误而关闭。
            try (RawConnection raw = new RawConnection(server.port())) {
                raw.send(hello("rawheld"));
                assertInstanceOf(Packet.LoginAccepted.class, raw.read());
                raw.readUntil(Packet.InventorySnapshot.class);
                PacketWriter body = new PacketWriter();
                body.writeVarInt(PacketIds.HELD_SLOT);
                body.writeVarInt(9);
                raw.sendRaw(prefix(body.toByteArray()));
                Packet.Disconnect disconnect = raw.readUntil(Packet.Disconnect.class);
                assertNotNull(disconnect);
                assertTrue(disconnect.reason().toLowerCase().contains("heldslot")
                        || disconnect.reason().contains("Protocol error"), disconnect.reason());
            }
            assertTrue(server.awaitPlayerCount(2, Duration.ofSeconds(10)));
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

    private void authoritativeBlockEditsBreakPlaceValidationAndCancellation() throws Exception {
        DedicatedServer server = startServer(null, 4, 1, 5000, 30000);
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
            ClientState ready = alice.await(snapshot ->
                    snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                            && snapshot.chunks().containsKey(new ChunkPos(0, 0)), Duration.ofSeconds(15));
            int spawnY = (int) Math.floor(ready.spawnY());
            BlockPos groundPos = new BlockPos(8, spawnY - 1, 8);
            BlockPos supportPlace = new BlockPos(9, spawnY, 8);
            BlockPos placementTarget = new BlockPos(9, spawnY + 1, 8);
            BlockPos supportAabb = new BlockPos(7, spawnY, 8);
            BlockPos aabbTarget = new BlockPos(8, spawnY, 8);
            BlockPos thirdTarget = new BlockPos(10, spawnY + 1, 8);
            BlockState clientAir = clientBlock(AIR);
            BlockState clientStone = clientBlock(STONE);

            server.callOnServer(world -> {
                Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
                BlockState stone = blocks.getOrThrow(STONE).defaultState();
                BlockState air = blocks.getOrThrow(AIR).defaultState();
                world.setBlockState(groundPos, stone);
                world.setBlockState(supportPlace, stone);
                world.setBlockState(placementTarget, air);
                world.setBlockState(thirdTarget, air);
                world.setBlockState(supportAabb, stone);
                world.setBlockState(aabbTarget, air);
                world.setBlockState(new BlockPos(7, spawnY - 1, 8), stone);
                world.setBlockState(new BlockPos(9, spawnY - 1, 8), stone);
                world.setBlockState(new BlockPos(8, spawnY - 1, 7), stone);
                world.setBlockState(new BlockPos(8, spawnY - 1, 9), stone);
                world.setBlockState(new BlockPos(8, spawnY - 2, 8), stone);
                return null;
            });
            assertEquals(STONE, serverBlockId(server, groundPos));
            BlockPos setupMarker = new BlockPos(6, spawnY, 8);
            server.setBlock(setupMarker, serverBlock(server, STONE));
            alice.await(snapshot -> clientStone.equals(snapshot.blockChanges().get(setupMarker)),
                    Duration.ofSeconds(10));
            bob.await(snapshot -> clientStone.equals(snapshot.blockChanges().get(setupMarker)),
                    Duration.ofSeconds(10));
            aliceEvents.blockChanges.set(0);
            bobEvents.blockChanges.set(0);

            Item serverStone = server.registries().registry(Registries.ITEM).getOrThrow(STONE);
            Item serverPickaxe = server.registries().registry(Registries.ITEM)
                    .getOrThrow(ResourceLocation.parse("modvoxel.equipment:stone_pickaxe"));
            setServerSlotAndAwait(server, alice, aliceId, 0, ItemStack.of(serverPickaxe, 1));
            setServerSlotAndAwait(server, alice, aliceId, 1, ItemStack.of(serverStone, 2));
            assertEquals(0, aliceEvents.blockChanges.get());
            assertEquals(0, bobEvents.blockChanges.get());

            // 接受突破：向每个客户端发出一次权威广播，掉落进入物品栏。
            long revisionBeforeBreak = alice.state().inventoryRevision();
            long seqBreak = alice.requestBreak(groundPos, 0);
            ClientState afterBreak = alice.await(snapshot ->
                    snapshot.editResults().containsKey(seqBreak)
                            && clientAir.equals(snapshot.blockChanges().get(groundPos)),
                    Duration.ofSeconds(10));
            BlockEditOutcome breakOutcome = afterBreak.editResults().get(seqBreak);
            assertTrue(breakOutcome.accepted());
            assertEquals(groundPos, breakOutcome.position());
            assertEquals("", breakOutcome.reason());
            assertNull(breakOutcome.correctedState());
            bob.await(snapshot -> clientAir.equals(snapshot.blockChanges().get(groundPos)), Duration.ofSeconds(10));
            assertTrue(aliceEvents.await(events -> events.blockChanges.get() == 1,
                    Duration.ofSeconds(10)));
            assertTrue(bobEvents.await(events -> events.blockChanges.get() == 1,
                    Duration.ofSeconds(10)));
            assertTrue(afterBreak.inventoryRevision() > revisionBeforeBreak);
            assertInventoryInSync(server, alice, aliceId);
            assertEquals(AIR, serverBlockId(server, groundPos));
            assertTrue(server.awaitServerTicks(3, Duration.ofSeconds(15)));
            assertEquals(1, aliceEvents.blockChanges.get(), "break must broadcast exactly once");
            assertEquals(1, bobEvents.blockChanges.get(), "break must broadcast exactly once");

            // 预期状态不匹配：拒绝，权威更正状态，不播出。
            long revisionBeforeMismatch = alice.state().inventoryRevision();
            long seqMismatch = alice.requestBreak(supportAabb, 0, clientAir);
            ClientState afterMismatch = alice.await(snapshot ->
                    snapshot.editResults().containsKey(seqMismatch), Duration.ofSeconds(10));
            BlockEditOutcome mismatch = afterMismatch.editResults().get(seqMismatch);
            assertFalse(mismatch.accepted());
            assertTrue(mismatch.reason().contains("Expected block state"), mismatch.reason());
            assertEquals(clientStone, mismatch.correctedState());
            assertEquals(clientStone, afterMismatch.blockChanges().get(supportAabb));
            assertEquals(revisionBeforeMismatch, alice.state().inventoryRevision());
            assertEquals(STONE, serverBlockId(server, supportAabb));
            assertTrue(aliceEvents.await(events -> events.blockChanges.get() == 1,
                    Duration.ofSeconds(10)));
            assertTrue(bobEvents.await(events -> events.blockChanges.get() == 1,
                    Duration.ofSeconds(10)));

            // 超出范围且超出世界范围的拒绝。
            BlockPos farTarget = new BlockPos(100, spawnY, 100);
            long seqFar = alice.requestBreak(farTarget, 0);
            ClientState afterFar = alice.await(snapshot -> snapshot.editResults().containsKey(seqFar),
                    Duration.ofSeconds(10));
            BlockEditOutcome far = afterFar.editResults().get(seqFar);
            assertFalse(far.accepted());
            assertTrue(far.reason().contains("reach"), far.reason());
            assertNull(far.correctedState());
            BlockPos voidTarget = new BlockPos(8, 99999, 8);
            long seqVoid = alice.requestBreak(voidTarget, 0);
            ClientState afterVoid = alice.await(snapshot -> snapshot.editResults().containsKey(seqVoid),
                    Duration.ofSeconds(10));
            BlockEditOutcome voidOutcome = afterVoid.editResults().get(seqVoid);
            assertFalse(voidOutcome.accepted());
            assertTrue(voidOutcome.reason().contains("outside world bounds"), voidOutcome.reason());
            assertNull(voidOutcome.correctedState());
            assertEquals(1, aliceEvents.blockChanges.get());

            // 将热栏堆栈（上面的中断掉落合并到槽位 1）重置为已知计数。
            server.setPlayerSlot(aliceId, 1, ItemStack.of(serverStone, 2));
            alice.await(snapshot -> snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                    && !snapshot.inventory().get(1).isEmpty()
                    && snapshot.inventory().get(1).count() == 2, Duration.ofSeconds(10));

            // 从真实持有的方块物品接受位置，消耗一个物品。
            alice.selectHeldSlot(1);
            alice.await(snapshot -> snapshot.heldSlot() == 1 && snapshot.inventoryRevision() >= 2,
                    Duration.ofSeconds(10));
            assertTrue(bobEvents.await(events -> events.heldSlotEvents.contains(aliceId + ":1"),
                    Duration.ofSeconds(10)));
            long revisionBeforePlace = alice.state().inventoryRevision();
            long seqPlace = alice.requestPlace(placementTarget, Direction.UP.ordinal(), 1, clientAir);
            ClientState afterPlace = alice.await(snapshot ->
                    snapshot.editResults().containsKey(seqPlace)
                            && clientStone.equals(snapshot.blockChanges().get(placementTarget)),
                    Duration.ofSeconds(10));
            BlockEditOutcome place = afterPlace.editResults().get(seqPlace);
            assertTrue(place.accepted());
            assertEquals(placementTarget, place.position());
            assertNull(place.correctedState());
            assertEquals(1, afterPlace.inventory().get(1).count());
            assertTrue(afterPlace.inventoryRevision() > revisionBeforePlace);
            bob.await(snapshot -> clientStone.equals(snapshot.blockChanges().get(placementTarget)),
                    Duration.ofSeconds(10));
            assertTrue(aliceEvents.await(events -> events.blockChanges.get() == 2,
                    Duration.ofSeconds(10)));
            assertTrue(bobEvents.await(events -> events.blockChanges.get() == 2,
                    Duration.ofSeconds(10)));
            assertInventoryInSync(server, alice, aliceId);
            assertEquals(STONE, serverBlockId(server, placementTarget));
            assertTrue(server.awaitServerTicks(3, Duration.ofSeconds(15)));
            assertEquals(2, aliceEvents.blockChanges.get(), "place must broadcast exactly once");
            assertEquals(2, bobEvents.blockChanges.get(), "place must broadcast exactly once");

            // 清空快捷栏槽位拒绝。
            long revisionBeforeEmpty = alice.state().inventoryRevision();
            long seqEmpty = alice.requestPlace(thirdTarget, Direction.EAST.ordinal(), 2, clientAir);
            ClientState afterEmpty = alice.await(snapshot -> snapshot.editResults().containsKey(seqEmpty),
                    Duration.ofSeconds(10));
            BlockEditOutcome empty = afterEmpty.editResults().get(seqEmpty);
            assertFalse(empty.accepted());
            assertTrue(empty.reason().contains("empty"), empty.reason());
            assertEquals(clientAir, empty.correctedState());
            assertEquals(revisionBeforeEmpty, alice.state().inventoryRevision());
            assertEquals(2, aliceEvents.blockChanges.get());
            assertEquals(AIR, serverBlockId(server, thirdTarget));

            // 已占用安置位置拒绝。
            long seqOccupied = alice.requestPlace(placementTarget, Direction.UP.ordinal(), 1, null);
            ClientState afterOccupied = alice.await(snapshot -> snapshot.editResults().containsKey(seqOccupied),
                    Duration.ofSeconds(10));
            BlockEditOutcome occupied = afterOccupied.editResults().get(seqOccupied);
            assertFalse(occupied.accepted());
            assertTrue(occupied.reason().contains("replaceable"), occupied.reason());
            assertEquals(clientStone, occupied.correctedState());
            assertEquals(1, alice.state().inventory().get(1).count());
            assertEquals(revisionBeforeEmpty, alice.state().inventoryRevision());

            // 超出范围的放置将被拒绝而不发生突变。
            BlockPos farPlacement = new BlockPos(100, spawnY + 1, 100);
            long seqFarPlacement = alice.requestPlace(farPlacement, Direction.UP.ordinal(), 1, null);
            ClientState afterFarPlacement = alice.await(snapshot ->
                    snapshot.editResults().containsKey(seqFarPlacement), Duration.ofSeconds(10));
            BlockEditOutcome farPlacementOutcome = afterFarPlacement.editResults().get(seqFarPlacement);
            assertFalse(farPlacementOutcome.accepted());
            assertTrue(farPlacementOutcome.reason().contains("reach"), farPlacementOutcome.reason());
            assertNull(farPlacementOutcome.correctedState());
            assertEquals(1, alice.state().inventory().get(1).count());
            assertEquals(revisionBeforeEmpty, alice.state().inventoryRevision());
            assertEquals(2, aliceEvents.blockChanges.get());

            // 在播放器 AABB 内的放置被拒绝。
            long seqAabb = alice.requestPlace(aabbTarget, Direction.EAST.ordinal(), 1, null);
            ClientState afterAabb = alice.await(snapshot -> snapshot.editResults().containsKey(seqAabb),
                    Duration.ofSeconds(10));
            BlockEditOutcome aabb = afterAabb.editResults().get(seqAabb);
            assertFalse(aabb.accepted());
            assertTrue(aabb.reason().contains("intersects player"), aabb.reason());
            assertEquals(clientAir, aabb.correctedState());
            assertEquals(1, alice.state().inventory().get(1).count());
            assertEquals(revisionBeforeEmpty, alice.state().inventoryRevision());

            // 取消 BlockPlaceEvent 防止变异、消费和广播。
            Subscription placeCancel = server.callOnServer(world ->
                    world.events().subscribe(BlockPlaceEvent.class, event -> {
                        event.cancel();
                    }));
            try {
                long seqCancelPlace = alice.requestPlace(thirdTarget, Direction.EAST.ordinal(), 1, clientAir);
                ClientState afterCancel = alice.await(snapshot ->
                        snapshot.editResults().containsKey(seqCancelPlace), Duration.ofSeconds(10));
                BlockEditOutcome canceled = afterCancel.editResults().get(seqCancelPlace);
                assertFalse(canceled.accepted());
                assertTrue(canceled.reason().contains("canceled"), canceled.reason());
                assertEquals(AIR, serverBlockId(server, thirdTarget));
                assertEquals(1, alice.state().inventory().get(1).count());
                assertEquals(revisionBeforeEmpty, alice.state().inventoryRevision());
                assertEquals(2, aliceEvents.blockChanges.get());
                assertEquals(2, bobEvents.blockChanges.get());
                assertInventoryInSync(server, alice, aliceId);
            } finally {
                placeCancel.close();
            }

            // 取消 BlockBreakEvent 防止突变和广播。
            Subscription breakCancel = server.callOnServer(world ->
                    world.events().subscribe(BlockBreakEvent.class, event -> {
                        event.cancel();
                    }));
            try {
                long seqCancelBreak = alice.requestBreak(supportAabb, 1, clientStone);
                ClientState afterCancel = alice.await(snapshot ->
                        snapshot.editResults().containsKey(seqCancelBreak), Duration.ofSeconds(10));
                BlockEditOutcome canceled = afterCancel.editResults().get(seqCancelBreak);
                assertFalse(canceled.accepted());
                assertTrue(canceled.reason().contains("canceled"), canceled.reason());
                assertEquals(clientStone, canceled.correctedState());
                assertEquals(STONE, serverBlockId(server, supportAabb));
                assertEquals(revisionBeforeEmpty, alice.state().inventoryRevision());
                assertEquals(2, aliceEvents.blockChanges.get());
                assertEquals(2, bobEvents.blockChanges.get());
            } finally {
                breakCancel.close();
            }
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

    @Test
    void placementReplacesWaterAndLavaSourceAndFlowingStates() throws Exception {
        DedicatedServer server = startServer(null, 4, 1, 5000, 30000);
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
            ClientState ready = alice.await(snapshot ->
                    snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                            && snapshot.chunks().containsKey(new ChunkPos(0, 0)), Duration.ofSeconds(15));
            int spawnY = (int) Math.floor(ready.spawnY());
            ResourceLocation lava = ResourceLocation.parse("modvoxel.base:lava");
            BlockPos waterSource = new BlockPos(10, spawnY + 1, 5);
            BlockPos waterFlowing = new BlockPos(11, spawnY + 1, 5);
            BlockPos lavaSource = new BlockPos(10, spawnY + 1, 11);
            BlockPos lavaFlowing = new BlockPos(11, spawnY + 1, 11);
            BlockPos liquidSupportProbe = new BlockPos(10, spawnY + 2, 5);
            BlockState clientAir = clientBlock(AIR);
            BlockState clientStone = clientBlock(STONE);
            BlockState clientWater = clientBlock(WATER);
            BlockState clientLava = clientBlock(lava);
            BlockState clientFlowingWater = fluidState(clientRegistries(), WATER, 7, false);
            BlockState clientFlowingLava = fluidState(clientRegistries(), lava, 7, false);

            server.callOnServer(world -> {
                Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
                BlockState stone = blocks.getOrThrow(STONE).defaultState();
                BlockState air = blocks.getOrThrow(AIR).defaultState();
                List<BlockPos> stonePositions = List.of(
                        new BlockPos(10, spawnY, 5), new BlockPos(11, spawnY, 5),
                        new BlockPos(9, spawnY + 1, 5), new BlockPos(12, spawnY + 1, 5),
                        new BlockPos(10, spawnY + 1, 4), new BlockPos(11, spawnY + 1, 4),
                        new BlockPos(10, spawnY + 1, 6), new BlockPos(11, spawnY + 1, 6),
                        new BlockPos(10, spawnY, 11), new BlockPos(11, spawnY, 11),
                        new BlockPos(9, spawnY + 1, 11), new BlockPos(12, spawnY + 1, 11),
                        new BlockPos(10, spawnY + 1, 10), new BlockPos(11, spawnY + 1, 10),
                        new BlockPos(10, spawnY + 1, 12), new BlockPos(11, spawnY + 1, 12));
                for (BlockPos position : stonePositions) {
                    world.setBlockState(position, stone);
                }
                world.setBlockState(liquidSupportProbe, air);
                world.setBlockState(waterSource, fluidState(world.registries(), WATER, 8, false));
                world.setBlockState(waterFlowing, fluidState(world.registries(), WATER, 7, false));
                world.setBlockState(lavaSource, fluidState(world.registries(), lava, 8, false));
                world.setBlockState(lavaFlowing, fluidState(world.registries(), lava, 7, false));
                return null;
            });
            BlockPos setupMarker = new BlockPos(6, spawnY + 1, 8);
            server.setBlock(setupMarker, serverBlock(server, STONE));
            alice.await(snapshot -> clientStone.equals(snapshot.blockChanges().get(setupMarker)),
                    Duration.ofSeconds(10));
            bob.await(snapshot -> clientStone.equals(snapshot.blockChanges().get(setupMarker)),
                    Duration.ofSeconds(10));
            aliceEvents.blockChanges.set(0);
            bobEvents.blockChanges.set(0);

            Item serverStone = server.registries().registry(Registries.ITEM).getOrThrow(STONE);
            setServerSlotAndAwait(server, alice, aliceId, 1, ItemStack.of(serverStone, 4));
            alice.selectHeldSlot(1);
            alice.await(snapshot -> snapshot.heldSlot() == 1
                    && !snapshot.inventory().get(1).isEmpty()
                    && snapshot.inventory().get(1).count() == 4, Duration.ofSeconds(10));

            List<ResourceLocation> replacedBlocks = new CopyOnWriteArrayList<>();
            Subscription capturePlacement = server.callOnServer(world -> world.events().subscribe(
                    BlockPlaceEvent.class, event -> replacedBlocks.add(
                            world.registries().registry(Registries.BLOCK)
                                    .keyOfOrThrow(event.previousState().block()).location())));
            try {
                // 液体不能作为支撑方块：目标为水面上方空气，且点击面指向水格。
                long seqSupport = alice.requestPlace(liquidSupportProbe, Direction.UP.ordinal(), 1, clientAir);
                ClientState afterSupport = alice.await(snapshot ->
                        snapshot.editResults().containsKey(seqSupport), Duration.ofSeconds(10));
                BlockEditOutcome supportOutcome = afterSupport.editResults().get(seqSupport);
                assertFalse(supportOutcome.accepted());
                assertTrue(supportOutcome.reason().contains("support"), supportOutcome.reason());
                assertEquals(AIR, serverBlockId(server, liquidSupportProbe));
                assertEquals(4, afterSupport.inventory().get(1).count());
                assertEquals(0, aliceEvents.blockChanges.get());

                record LiquidCase(BlockPos target, BlockState clientExpected) {
                }
                List<LiquidCase> cases = List.of(
                        new LiquidCase(waterFlowing, clientFlowingWater),
                        new LiquidCase(waterSource, clientWater),
                        new LiquidCase(lavaFlowing, clientFlowingLava),
                        new LiquidCase(lavaSource, clientLava));
                int remaining = cases.size();
                for (int index = 0; index < cases.size(); index++) {
                    LiquidCase liquidCase = cases.get(index);
                    long sequence = alice.requestPlace(
                            liquidCase.target(), Direction.UP.ordinal(), 1, liquidCase.clientExpected());
                    ClientState after = alice.await(snapshot ->
                            snapshot.editResults().containsKey(sequence)
                                    && clientStone.equals(snapshot.blockChanges().get(liquidCase.target())),
                            Duration.ofSeconds(10));
                    BlockEditOutcome outcome = after.editResults().get(sequence);
                    assertTrue(outcome.accepted(), outcome.reason());
                    assertNull(outcome.correctedState());
                    remaining--;
                    assertEquals(remaining, after.inventory().get(1).count());
                    bob.await(snapshot -> clientStone.equals(snapshot.blockChanges().get(liquidCase.target())),
                            Duration.ofSeconds(10));
                    final int expectedChanges = index + 1;
                    assertTrue(aliceEvents.await(events -> events.blockChanges.get() >= expectedChanges,
                            Duration.ofSeconds(10)));
                    assertTrue(bobEvents.await(events -> events.blockChanges.get() >= expectedChanges,
                            Duration.ofSeconds(10)));
                    assertEquals(STONE, serverBlockId(server, liquidCase.target()));
                    assertInventoryInSync(server, alice, aliceId);
                }
                assertTrue(server.awaitServerTicks(3, Duration.ofSeconds(15)));
                assertEquals(4, aliceEvents.blockChanges.get());
                assertEquals(4, bobEvents.blockChanges.get());
                assertEquals(List.of(WATER, WATER, lava, lava), replacedBlocks);
            } finally {
                capturePlacement.close();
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

    @Test
    void placingIntoWaterSourceUpdatesNeighborFluidAndClientChunks() throws Exception {
        DedicatedServer server = startServer(null, 4, 1, 5000, 30000);
        NetworkClient alice = null;
        try {
            RecordingListener aliceEvents = new RecordingListener();
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10), aliceEvents);
            assertTrue(server.awaitPlayerCount(1, Duration.ofSeconds(10)));
            long aliceId = alice.state().playerId();
            ClientState ready = alice.await(snapshot ->
                    snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE
                            && snapshot.chunks().containsKey(new ChunkPos(0, 0)), Duration.ofSeconds(15));
            int spawnY = (int) Math.floor(ready.spawnY());
            BlockPos waterSource = new BlockPos(10, spawnY + 1, 5);
            BlockPos waterFlowing = new BlockPos(11, spawnY + 1, 5);
            BlockState clientAir = clientBlock(AIR);
            BlockState clientStone = clientBlock(STONE);
            BlockState clientWater = clientBlock(WATER);
            Block clientWaterBlock = clientRuntime.registries().registry(Registries.BLOCK).getOrThrow(WATER);

            server.callOnServer(world -> {
                Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
                BlockState stone = blocks.getOrThrow(STONE).defaultState();
                BlockState air = blocks.getOrThrow(AIR).defaultState();
                List<BlockPos> stonePositions = List.of(
                        new BlockPos(10, spawnY, 5), new BlockPos(11, spawnY, 5),
                        new BlockPos(9, spawnY + 1, 5), new BlockPos(12, spawnY + 1, 5),
                        new BlockPos(10, spawnY + 1, 4), new BlockPos(11, spawnY + 1, 4),
                        new BlockPos(10, spawnY + 1, 6), new BlockPos(11, spawnY + 1, 6));
                for (BlockPos position : stonePositions) {
                    world.setBlockState(position, stone);
                }
                world.setBlockState(waterFlowing, air);
                world.setBlockState(waterSource, fluidState(world.registries(), WATER, 8, false));
                return null;
            });
            alice.await(snapshot -> {
                BlockState flowing = snapshot.blockChanges().get(waterFlowing);
                return flowing != null && flowing.block() == clientWaterBlock;
            }, Duration.ofSeconds(10));
            assertEquals(WATER, serverBlockId(server, waterFlowing));

            Item serverStone = server.registries().registry(Registries.ITEM).getOrThrow(STONE);
            setServerSlotAndAwait(server, alice, aliceId, 1, ItemStack.of(serverStone, 1));
            alice.selectHeldSlot(1);
            alice.await(snapshot -> snapshot.heldSlot() == 1
                    && !snapshot.inventory().get(1).isEmpty(), Duration.ofSeconds(10));

            long sequence = alice.requestPlace(waterSource, Direction.UP.ordinal(), 1, clientWater);
            ClientState after = alice.await(snapshot ->
                    snapshot.editResults().containsKey(sequence)
                            && clientStone.equals(snapshot.blockChanges().get(waterSource)),
                    Duration.ofSeconds(10));
            BlockEditOutcome outcome = after.editResults().get(sequence);
            assertTrue(outcome.accepted(), outcome.reason());
            assertInventoryInSync(server, alice, aliceId);
            assertEquals(STONE, serverBlockId(server, waterSource));

            ClientState drained = alice.await(snapshot ->
                    clientAir.equals(snapshot.blockChanges().get(waterFlowing)), Duration.ofSeconds(10));
            assertNotNull(drained);
            assertEquals(AIR, serverBlockId(server, waterFlowing));
            assertEquals(STONE, serverBlockId(server, waterSource));
            assertInventoryInSync(server, alice, aliceId);
        } finally {
            if (alice != null) {
                alice.close();
            }
            server.close();
        }
    }

    private static BlockState fluidState(RegistryAccess registries, ResourceLocation blockId, int level, boolean falling) {
        Block block = registries.registry(Registries.BLOCK).getOrThrow(blockId);
        return block.defaultState()
                .with(intProperty(block, "level"), level)
                .with(boolProperty(block, "falling"), falling);
    }

    @SuppressWarnings("unchecked")
    private static BlockProperty<Integer> intProperty(Block block, String name) {
        return (BlockProperty<Integer>) block.property(name).orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private static BlockProperty<Boolean> boolProperty(Block block, String name) {
        return (BlockProperty<Boolean>) block.property(name).orElseThrow();
    }

    private void duplicateSequenceIdsAndMalformedBlockEditPacketsAreRejected() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        try {
            BlockPos ground;
            try (RawConnection raw = new RawConnection(server.port())) {
                raw.send(hello("duplicator"));
                Packet.LoginAccepted accepted = assertInstanceOf(Packet.LoginAccepted.class, raw.read());
                raw.readUntil(Packet.InventorySnapshot.class);
                ground = new BlockPos(8, (int) Math.floor(accepted.spawnY()) - 1, 8);
                BlockState targetStone = serverBlock(server, STONE);
                server.callOnServer(world -> {
                    world.setBlockState(ground, targetStone);
                    return null;
                });
                Packet.BlockEditRequest request = new Packet.BlockEditRequest(
                        77L, BlockEditAction.BREAK, ground, 0, 0, null);
                raw.send(request);
                Packet.BlockEditResult first = assertInstanceOf(Packet.BlockEditResult.class,
                        raw.readUntil(packet -> packet instanceof Packet.BlockEditResult result
                                && result.sequenceId() == 77L));
                assertTrue(first.accepted(), first.reason());
                raw.send(request);
                Packet.BlockEditResult second = assertInstanceOf(Packet.BlockEditResult.class,
                        raw.readUntil(packet -> packet instanceof Packet.BlockEditResult result
                                && result.sequenceId() == 77L));
                assertFalse(second.accepted());
                assertTrue(second.reason().contains("Duplicate sequence id"), second.reason());
                assertEquals(AIR, serverBlockId(server, ground));
            }
            assertTrue(server.awaitPlayerCount(0, Duration.ofSeconds(10)));

            // 在登录状态更改之前，原始 BlockEditRequest 中超出范围的热栏槽位是一个协议错误。
            try (RawConnection raw = new RawConnection(server.port())) {
                raw.send(hello("badhotbar"));
                assertInstanceOf(Packet.LoginAccepted.class, raw.read());
                raw.readUntil(Packet.InventorySnapshot.class);
                PacketWriter body = new PacketWriter();
                body.writeVarInt(PacketIds.BLOCK_EDIT_REQUEST);
                body.writeLong(5L);
                body.writeByte(BlockEditAction.BREAK.wireId());
                body.writeBlockPos(ground);
                body.writeVarInt(0);
                body.writeVarInt(9);
                body.writeBoolean(false);
                raw.sendRaw(prefix(body.toByteArray()));
                Packet.Disconnect disconnect = raw.readUntil(Packet.Disconnect.class);
                assertNotNull(disconnect);
                assertTrue(disconnect.reason().contains("hotbarSlot"), disconnect.reason());
            }
            assertTrue(server.awaitPlayerCount(0, Duration.ofSeconds(10)));
        } finally {
            server.close();
        }
    }

}
