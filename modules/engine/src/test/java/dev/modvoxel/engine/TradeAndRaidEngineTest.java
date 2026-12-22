package dev.modvoxel.engine;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.raid.Raid;
import dev.modvoxel.engine.raid.RaidCreateEvent;
import dev.modvoxel.engine.raid.RaidEndedEvent;
import dev.modvoxel.engine.raid.RaidOutcome;
import dev.modvoxel.engine.raid.RaidStatus;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.trade.MerchantData;
import dev.modvoxel.engine.trade.MerchantOfferCodec;
import dev.modvoxel.engine.trade.TradeExecutor;
import dev.modvoxel.engine.trade.TradeOffer;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeAndRaidEngineTest {

    @Test
    void tradeOfferPricingAndDeterministicPersistenceRoundTrip() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(31L);
        TradeOffer offer = new TradeOffer(
                ItemStack.of(fixture.stoneItem, 10), ItemStack.EMPTY,
                ItemStack.of(fixture.dirtItem, 2), 4, 0, 5, 0.1, 0);
        assertEquals(10, offer.adjustedInputA(0));
        assertEquals(7, offer.adjustedInputA(30));
        assertEquals(12, offer.withDemand(2).adjustedInputA(0));
        assertEquals(10, offer.adjustedInputA(-50));
        TradeOffer used = offer.consumed(2);
        assertEquals(2, used.uses());
        assertEquals(2, used.demand());
        assertFalse(used.isOutOfStock());
        assertTrue(used.withAdditionalUses(2).isOutOfStock());
        assertEquals(0, used.restocked().uses());
        assertEquals(0, used.restocked().demand());

        MerchantData data = MerchantData.of(world.spawnEntity(
                fixture.walker, new Vec3(4.5, 10.0, 4.5)).orElseThrow());
        data.setProfession(GameplayFixture.id("merchant"));
        data.setLevel(1);
        data.addXp(70);
        assertEquals(3, data.level());
        data.setReputation(35);
        data.setOffers(List.of(offer, used), fixture.registries);
        List<TradeOffer> decoded = MerchantOfferCodec.decode(
                MerchantOfferCodec.encode(data.offers(fixture.registries), fixture.registries),
                fixture.registries);
        assertEquals(data.offers(fixture.registries), decoded);
        assertEquals(3, data.level());
        assertEquals(35, data.reputation());
    }

    @Test
    void tradeExecutionConsumesInputsAwardsXpDecaysUsesAndDropsOverflow() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(41L);
        Entity merchant = world.spawnEntity(fixture.walker, new Vec3(2.5, 10.0, 2.5)).orElseThrow();
        MerchantData data = MerchantData.of(merchant);
        data.setProfession(GameplayFixture.id("merchant"));
        data.setOffers(List.of(new TradeOffer(
                ItemStack.of(fixture.stoneItem, 10), ItemStack.EMPTY,
                ItemStack.of(fixture.dirtItem, 20), 4, 0, 5, 0.0, 0)), fixture.registries);
        Inventory inventory = new Inventory(36);
        inventory.setStack(0, ItemStack.of(fixture.stoneItem, 64));

        TradeExecutor.Result single = TradeExecutor.trade(world, merchant, inventory, 0, 0, false);
        assertTrue(single.success(), single.rejection());
        assertEquals(1, single.tradesExecuted());
        assertEquals(5, single.xpAwarded());
        assertEquals(54, inventory.getStack(0).count());
        assertEquals(ItemStack.of(fixture.dirtItem, 20), inventory.getStack(1));
        assertEquals(1, MerchantData.of(merchant).offers(fixture.registries).get(0).uses());
        assertEquals(5, MerchantData.of(merchant).xp());

        MerchantData.of(merchant).setOffers(List.of(new TradeOffer(
                ItemStack.of(fixture.stoneItem, 1), ItemStack.EMPTY,
                ItemStack.of(fixture.dirtItem, 64), 4, 0, 5, 0.0, 0)), fixture.registries);
        Inventory full = new Inventory(36);
        for (int slot = 0; slot < 36; slot++) {
            full.setStack(slot, ItemStack.of(fixture.bigItem, 99));
        }
        full.setStack(0, ItemStack.of(fixture.stoneItem, 4));
        TradeExecutor.Result overflow = TradeExecutor.trade(world, merchant, full, 0, 0, true);
        assertTrue(overflow.success(), overflow.rejection());
        assertEquals(4, overflow.tradesExecuted(), "bulk trade should consume all four stone");
        assertTrue(overflow.drops().stream()
                .anyMatch(stack -> stack.item() == fixture.dirtItem), "overflow output must become drops");
    }

    @Test
    void raidWavesClearingDefeatAndPersistenceWorkEndToEnd() throws Exception {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(51L);
        AtomicInteger ended = new AtomicInteger();
        world.events().subscribe(RaidCreateEvent.class, event -> {
            event.builder().radius(32.0)
                    .addDefenderType(GameplayFixture.id("item"))
                    .addWave(List.of(GameplayFixture.id("walker")))
                    .addWave(List.of(GameplayFixture.id("walker"), GameplayFixture.id("walker")));
        });
        world.events().subscribe(RaidEndedEvent.class, event -> ended.incrementAndGet());
        Entity defender = world.spawnEntity(
                fixture.itemType, new Vec3(0.5, 20.0, 0.5)).orElseThrow();
        long raidId = world.raids().startRaid(new BlockPos(0, 20, 0), 2).orElseThrow();
        List<Raid> active = world.raids().activeRaids();
        assertEquals(1, active.size());
        assertEquals(raidId, active.get(0).id());
        assertEquals(1, active.get(0).currentWave());
        assertEquals(2, active.get(0).totalWaves());
        assertEquals(1, active.get(0).raidersAlive());
        assertEquals(1, active.get(0).defendersAlive());
        assertEquals(RaidStatus.ACTIVE, active.get(0).status());

        // 持久化：活动袭击的波次、生成实体 id 与中心随 MVXW v4 世界数据往返。
        try (EngineWorkspace workspace = EngineWorkspace.create()) {
            Path file = workspace.path("raid.mvxw");
            BinaryWorldStorage storage = new BinaryWorldStorage();
            storage.save(world, file);
            World loaded = storage.load(file, fixture.registries, fixture.events, fixture.newPipeline());
            List<Raid> restored = loaded.raids().activeRaids();
            assertEquals(1, restored.size());
            assertEquals(raidId, restored.get(0).id());
            assertEquals(active.get(0).raiderIds(), restored.get(0).raiderIds());
            assertEquals(2, restored.get(0).totalWaves());
        }

        // 清除第一波，等待间隔后第二波生成。
        List<Integer> firstWaveIds = new ArrayList<>(active.get(0).raiderIds());
        for (int id : firstWaveIds) {
            Entity raider = world.entity(id).orElseThrow();
            Combat.damage(world, raider, DamageSource.of(DamageKind.GENERIC).bypassingInvulnerability(), 1000);
        }
        world.tick(1);
        Raid preparing = world.raids().raid(raidId).orElseThrow();
        assertEquals(RaidStatus.PREPARING, preparing.status());
        for (int index = 0; index < dev.modvoxel.engine.raid.RaidManager.WAVE_DELAY_TICKS; index++) {
            world.tick(world.currentTick() + 1);
        }
        Raid secondWave = world.raids().raid(raidId).orElseThrow();
        assertEquals(2, secondWave.currentWave());
        assertEquals(2, secondWave.raidersAlive());
        for (int id : secondWave.raiderIds()) {
            Combat.damage(world, world.entity(id).orElseThrow(),
                    DamageSource.of(DamageKind.GENERIC).bypassingInvulnerability(), 1000);
        }
        world.tick(world.currentTick() + 1);
        assertTrue(world.raids().activeRaids().isEmpty());
        assertEquals(1, ended.get());
        List<RaidOutcome> outcomes = world.raids().drainOutcomes();
        assertEquals(1, outcomes.size());
        assertTrue(outcomes.get(0).victory());
        assertEquals(2, outcomes.get(0).wavesCleared());

        // 防守方全部倒下 -> 失败。
        World defeatWorld = fixture.newWorld(52L);
        defeatWorld.events().subscribe(RaidCreateEvent.class, event -> event.builder()
                .radius(32.0).addDefenderType(GameplayFixture.id("item"))
                .addWave(List.of(GameplayFixture.id("walker"))));
        Entity victim = defeatWorld.spawnEntity(
                fixture.itemType, new Vec3(0.5, 20.0, 0.5)).orElseThrow();
        long defeatId = defeatWorld.raids().startRaid(new BlockPos(0, 20, 0), 1).orElseThrow();
        Combat.damage(defeatWorld, victim,
                DamageSource.of(DamageKind.GENERIC).bypassingInvulnerability(), 1000);
        defeatWorld.tick(1);
        assertTrue(defeatWorld.raids().raid(defeatId).isEmpty());
        List<RaidOutcome> defeatOutcomes = defeatWorld.raids().drainOutcomes();
        assertEquals(1, defeatOutcomes.size());
        assertFalse(defeatOutcomes.get(0).victory());
        assertEquals(0, defeatOutcomes.get(0).wavesCleared());
        // 防止未使用局部变量警告并确认原世界防守方仍存在。
        assertTrue(defender.isAlive());
    }
}
