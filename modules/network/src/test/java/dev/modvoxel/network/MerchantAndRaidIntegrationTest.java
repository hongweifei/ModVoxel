package dev.modvoxel.network;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.trade.MerchantData;
import dev.modvoxel.engine.trade.TradeOffer;
import dev.modvoxel.network.client.ClientState;
import dev.modvoxel.network.client.NetworkClient;
import dev.modvoxel.network.client.OpenTrade;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.server.DedicatedServer;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MerchantAndRaidIntegrationTest extends NetworkIntegrationTestBase {

    @Test
    void merchantOpenSelectTradeBulkStockAndReachCloseAreAuthoritative() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        AtomicReference<String> tradeReject = new AtomicReference<>();
        AtomicReference<String> openReject = new AtomicReference<>();
        RecordingListener listener = new RecordingListener() {
            @Override
            public void onTradeRejected(long tradeId, int offerIndex, String reason) {
                tradeReject.set(reason);
            }

            @Override
            public void onTradeOpenRejected(int entityId, String reason) {
                openReject.set(reason);
            }
        };
        NetworkClient alice = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10), listener);
            alice.await(snapshot -> snapshot.survival() != null
                    && snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE,
                    Duration.ofSeconds(10));
            long playerId = alice.state().playerId();
            PlayerSnapshotView player = PlayerSnapshotView.capture(server.playerSnapshot(playerId));
            Item wheat = server.callOnServer(world -> itemByPath(world.registries(), "wheat"));
            Item emerald = server.callOnServer(world -> itemByPath(world.registries(), "emerald"));
            assertNotNull(wheat);
            assertNotNull(emerald);

            int villagerId = server.callOnServer(world -> {
                Block stone = blockByPath(world.registries(), "stone");
                int baseX = (int) Math.floor(player.x());
                int baseY = (int) Math.floor(player.y()) - 1;
                int baseZ = (int) Math.floor(player.z());
                for (int dx = -3; dx <= 5; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        world.setBlockState(new BlockPos(baseX + dx, baseY, baseZ + dz),
                                stone.defaultState());
                    }
                }
                EntityType villagerType = world.registries().registry(Registries.ENTITY_TYPE)
                        .getOrThrow(ResourceLocation.parse("modvoxel.base:villager"));
                Entity villager = world.spawnEntity(
                        villagerType, new Vec3(player.x() + 2.0, player.y(), player.z()))
                        .orElseThrow();
                MerchantData data = MerchantData.of(villager);
                data.setProfession(ResourceLocation.parse("modvoxel.base:farmer"));
                data.setLevel(1);
                data.setXp(0);
                data.setReputation(0);
                data.setOffers(List.of(
                        new TradeOffer(ItemStack.of(wheat, 2), ItemStack.EMPTY,
                                ItemStack.of(emerald, 1), 2, 0, 2, 0.0, 0),
                        new TradeOffer(ItemStack.of(wheat, 1), ItemStack.EMPTY,
                                ItemStack.of(wheat, 1), 1, 0, 1, 0.0, 0)),
                        world.registries());
                return villager.id();
            });

            setServerSlotAndAwait(server, alice, playerId, 0, ItemStack.of(wheat, 4));
            alice.openTrade(villagerId);
            ClientState opened = alice.await(snapshot -> snapshot.openTrade() != null,
                    Duration.ofSeconds(10));
            OpenTrade trade = opened.openTrade();
            assertEquals(villagerId, trade.entityId());
            assertEquals("farmer", trade.profession().path());
            assertEquals(1, trade.level());
            assertEquals(2, trade.offers().size());
            assertEquals(2, trade.offers().get(0).costA());
            assertEquals(0, trade.selectedIndex());

            alice.selectTradeOffer(1);
            alice.await(snapshot -> snapshot.openTrade() != null
                    && snapshot.openTrade().selectedIndex() == 1, Duration.ofSeconds(10));
            alice.selectTradeOffer(0);
            alice.await(snapshot -> snapshot.openTrade() != null
                    && snapshot.openTrade().selectedIndex() == 0, Duration.ofSeconds(10));

            alice.tradeOffer(0, false);
            alice.await(snapshot -> snapshot.openTrade() != null
                    && snapshot.openTrade().offers().get(0).uses() == 1
                    && countByPath(clientRegistries(), snapshot.inventory(), "wheat") == 2
                    && countByPath(clientRegistries(), snapshot.inventory(), "emerald") == 1,
                    Duration.ofSeconds(10));

            alice.tradeOffer(0, true);
            ClientState bulk = alice.await(snapshot -> snapshot.openTrade() != null
                    && snapshot.openTrade().offers().get(0).outOfStock()
                    && countByPath(clientRegistries(), snapshot.inventory(), "wheat") == 0
                    && countByPath(clientRegistries(), snapshot.inventory(), "emerald") == 2,
                    Duration.ofSeconds(10));
            assertEquals(2, bulk.openTrade().offers().get(0).uses());
            assertTrue(server.playerInventory(playerId).stream()
                    .allMatch(stack -> stack.isEmpty() || stack.item() != wheat),
                    "wheat must be consumed server-side");

            alice.tradeOffer(0, false);
            long waitDeadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
            while (tradeReject.get() == null && System.nanoTime() < waitDeadline) {
                Thread.sleep(10L);
            }
            assertTrue(tradeReject.get() != null && tradeReject.get().contains("out of stock"),
                    "server must reject trading an out-of-stock offer: " + tradeReject.get());

            alice.closeTrade();
            alice.await(snapshot -> snapshot.openTrade() == null, Duration.ofSeconds(10));

            alice.openTrade(villagerId);
            alice.await(snapshot -> snapshot.openTrade() != null, Duration.ofSeconds(10));
            alice.sendMove(player.x() + 60.0, player.y(), player.z(), 0.0f, 0.0f);
            alice.await(snapshot -> snapshot.openTrade() == null, Duration.ofSeconds(10));

            // 非商人实体必须被明确拒绝且不打开交易界面。
            int cowId = server.callOnServer(world -> {
                EntityType cowType = world.registries().registry(Registries.ENTITY_TYPE)
                        .getOrThrow(ResourceLocation.parse("modvoxel.base:cow"));
                return world.spawnEntity(cowType, new Vec3(player.x() - 2.0, player.y(), player.z()))
                        .orElseThrow().id();
            });
            alice.openTrade(cowId);
            long openDeadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
            while (openReject.get() == null && System.nanoTime() < openDeadline) {
                Thread.sleep(10L);
            }
            assertTrue(openReject.get() != null && openReject.get().contains("not a merchant"),
                    "non-merchant interaction must be rejected: " + openReject.get());
            assertTrue(alice.state().openTrade() == null);
        } finally {
            if (alice != null) {
                alice.close();
            }
            server.close();
        }
    }

    @Test
    void badOmenTriggersRaidAndClearingWavesGrantsHeroEffect() throws Exception {
        DedicatedServer server = startServer(null, 4, 0, 5000, 30000);
        NetworkClient alice = null;
        try {
            alice = NetworkClient.connect("127.0.0.1", server.port(), clientRegistries(), "alice",
                    Duration.ofSeconds(10));
            alice.await(snapshot -> snapshot.survival() != null
                    && snapshot.inventory().size() == Protocol.PLAYER_INVENTORY_SIZE,
                    Duration.ofSeconds(10));
            long playerId = alice.state().playerId();
            PlayerSnapshotView player = PlayerSnapshotView.capture(server.playerSnapshot(playerId));
            server.callOnServer(world -> {
                Block stone = blockByPath(world.registries(), "stone");
                int baseX = (int) Math.floor(player.x());
                int baseY = (int) Math.floor(player.y()) - 1;
                int baseZ = (int) Math.floor(player.z());
                for (int dx = -8; dx <= 12; dx++) {
                    for (int dz = -8; dz <= 8; dz++) {
                        world.setBlockState(new BlockPos(baseX + dx, baseY, baseZ + dz),
                                stone.defaultState());
                    }
                }
                EntityType villagerType = world.registries().registry(Registries.ENTITY_TYPE)
                        .getOrThrow(ResourceLocation.parse("modvoxel.base:villager"));
                world.spawnEntity(villagerType,
                        new Vec3(player.x() + 2.0, player.y(), player.z())).orElseThrow();
                return null;
            });
            server.addPlayerEffect(playerId,
                    ResourceLocation.parse("modvoxel.base:bad_omen"), 400, 0);
            alice.await(snapshot -> snapshot.effects().stream()
                            .anyMatch(effect -> effect.effectId().path().equals("bad_omen")),
                    Duration.ofSeconds(10));

            ClientState started = alice.await(snapshot -> !snapshot.raids().isEmpty(),
                    Duration.ofSeconds(10));
            long raidId = started.raids().get(0).raidId();
            assertEquals("ACTIVE", started.raids().get(0).status());
            assertTrue(started.raids().get(0).totalWaves() >= 3);
            alice.await(snapshot -> snapshot.effects().stream()
                            .noneMatch(effect -> effect.effectId().path().equals("bad_omen")),
                    Duration.ofSeconds(10));

            // 逐波清除灾厄村民，直到袭击胜利；使用刻线程上的引擎调度器推进波次间隔。
            for (int guard = 0; guard < 600; guard++) {
                boolean finished = server.callOnServer(world -> world.raids().raid(raidId).isEmpty());
                if (finished) {
                    break;
                }
                server.callOnServer(world -> {
                    var raid = world.raids().raid(raidId).orElse(null);
                    if (raid != null) {
                        for (int entityId : raid.raiderIds()) {
                            Entity raider = world.entityOrNull(entityId);
                            if (raider != null && raider.isAlive()) {
                                Combat.damage(world, raider,
                                        DamageSource.of(DamageKind.GENERIC)
                                                .bypassingInvulnerability(), 1000);
                            }
                        }
                        world.raids().tick();
                    }
                    return null;
                });
            }
            alice.await(snapshot -> snapshot.raids().isEmpty(), Duration.ofSeconds(10));
            ClientState rewarded = alice.await(snapshot -> snapshot.effects().stream()
                            .anyMatch(effect -> effect.effectId().path().equals("hero_of_the_village")),
                    Duration.ofSeconds(10));
            assertFalse(rewarded.effects().isEmpty());
            assertEquals(1, server.playerRaidsWon(playerId));
        } finally {
            if (alice != null) {
                alice.close();
            }
            server.close();
        }
    }

    private record PlayerSnapshotView(double x, double y, double z) {
        static PlayerSnapshotView capture(dev.modvoxel.network.server.PlayerSnapshot snapshot) {
            return new PlayerSnapshotView(snapshot.x(), snapshot.y(), snapshot.z());
        }
    }

    private static Item itemByPath(RegistryAccess registries, String path) {
        Registry<Item> items = registries.registry(Registries.ITEM);
        for (ResourceLocation id : items.locations()) {
            if (path.equals(id.path())) {
                return items.getOrThrow(id);
            }
        }
        throw new IllegalStateException("No item with path " + path);
    }

    private static Block blockByPath(RegistryAccess registries, String path) {
        Registry<Block> blocks = registries.registry(Registries.BLOCK);
        for (ResourceLocation id : blocks.locations()) {
            if (path.equals(id.path())) {
                return blocks.getOrThrow(id);
            }
        }
        throw new IllegalStateException("No block with path " + path);
    }

    private static int countByPath(
            RegistryAccess registries, List<ItemStack> inventory, String path) {
        int count = 0;
        Registry<Item> items = registries.registry(Registries.ITEM);
        for (ItemStack stack : inventory) {
            if (stack.isEmpty()) {
                continue;
            }
            String itemPath = items.keyOf(stack.item())
                    .map(key -> key.location().path()).orElse("");
            if (path.equals(itemPath)) {
                count += stack.count();
            }
        }
        return count;
    }
}
