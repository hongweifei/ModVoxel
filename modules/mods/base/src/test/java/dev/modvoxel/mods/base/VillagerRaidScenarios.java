package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.ai.AiContext;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.raid.Raid;
import dev.modvoxel.engine.raid.RaidOutcome;
import dev.modvoxel.engine.spawn.AnimalBreeding;
import dev.modvoxel.engine.trade.MerchantData;
import dev.modvoxel.engine.trade.TradeExecutor;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class VillagerRaidScenarios {

    private VillagerRaidScenarios() {
    }

    static void run(BaseTestHarness harness) {
        List<Runnable> scenarios = new ArrayList<>();
        scenarios.add(() -> allThirteenWorkstationsMapToDistinctProfessionsAndOffersExist(harness));
        scenarios.add(() -> villagerClaimsWorkstationTradesRestocksSleepsPanicsAndSpawnsTrader(harness));
        scenarios.add(() -> villagersBreedAndBabiesGrowIntoAdults(harness));
        scenarios.add(() -> raidWavesSpawnAllRequiredRaidersAndResolveVictoryAndDefeat(harness));
        scenarios.add(() -> evokerFangsFactoryDamagesTargetThenDespawns(harness));
        for (Runnable scenario : scenarios) {
            scenario.run();
        }
    }

    private static final List<String> PROFESSIONS = List.of(
            "armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman", "fletcher",
            "leatherworker", "librarian", "mason", "shepherd", "toolsmith", "weaponsmith");
    private static final Map<String, String> WORKSTATIONS = Map.ofEntries(
            Map.entry("blast_furnace", "armorer"),
            Map.entry("smoker", "butcher"),
            Map.entry("cartography_table", "cartographer"),
            Map.entry("brewing_stand", "cleric"),
            Map.entry("composter", "farmer"),
            Map.entry("barrel", "fisherman"),
            Map.entry("fletching_table", "fletcher"),
            Map.entry("cauldron", "leatherworker"),
            Map.entry("lectern", "librarian"),
            Map.entry("stonecutter", "mason"),
            Map.entry("loom", "shepherd"),
            Map.entry("smithing_table", "toolsmith"),
            Map.entry("grindstone", "weaponsmith"));

    private static void allThirteenWorkstationsMapToDistinctProfessionsAndOffersExist(BaseTestHarness harness) {
        World world = harness.newWorld(9301L);
        BlockPos position = new BlockPos(1, 100, 1);
        world.setBlockState(position, harness.block("stone").defaultState());
        Set<String> professionNames = new LinkedHashSet<>();
        for (Map.Entry<String, String> entry : WORKSTATIONS.entrySet()) {
            Block workstation = harness.block(entry.getKey());
            world.setBlockState(position, workstation.defaultState());
            var profession = VillagerRuntime.professionForWorkstation(world, position).orElseThrow();
            assertEquals(entry.getValue(), profession.path(),
                    "workstation " + entry.getKey() + " must map to " + entry.getValue());
            professionNames.add(profession.path());
        }
        assertEquals(PROFESSIONS.size(), professionNames.size());
        assertTrue(professionNames.containsAll(PROFESSIONS));

        EntityType villagerType = entityType(world, "villager");
        Entity villager = world.spawnEntity(villagerType, new Vec3(2.5, 101.0, 2.5)).orElseThrow();
        MerchantData data = MerchantData.of(villager);
        for (String profession : PROFESSIONS) {
            data.setProfession(ResourceLocation.of(BaseMod.NAMESPACE, profession));
            data.setLevel(5);
            data.setOffers(List.of(), world.registries());
            var offers = VillagerRuntime.offersFor(world, villager);
            assertFalse(offers.isEmpty(), "profession " + profession + " must have deterministic offers");
            int firstSize = offers.size();
            data.setOffers(List.of(), world.registries());
            assertEquals(offers, VillagerRuntime.offersFor(world, villager),
                    "offer generation must be deterministic for " + profession);
            assertTrue(firstSize >= 4, "profession " + profession + " should expose multiple offers");
        }
    }

    private static void villagerClaimsWorkstationTradesRestocksSleepsPanicsAndSpawnsTrader(BaseTestHarness harness) {
        World world = harness.newWorld(9302L);
        fillPlatform(world, harness.block("stone"), 0, 15, 0, 15, 100);
        world.setBlockState(new BlockPos(3, 100, 3), harness.block("composter").defaultState());
        EntityType villagerType = entityType(world, "villager");
        Entity villager = world.spawnEntity(villagerType, new Vec3(2.5, 101.0, 2.5)).orElseThrow();
        MerchantData data = MerchantData.of(villager);
        assertEquals("farmer", data.profession().path());
        assertEquals(new BlockPos(3, 100, 3), data.workstation().orElseThrow());
        assertFalse(data.offers(world.registries()).isEmpty());
        assertTrue(villager.hasVisualFlag(ResourceLocation.of(BaseMod.NAMESPACE, "profession_farmer")));

        Inventory inventory = new Inventory(36);
        inventory.setStack(0, ItemStack.of(harness.item("wheat"), 20));
        TradeExecutor.Result result = TradeExecutor.trade(world, villager, inventory, 0, 30, false);
        assertTrue(result.success(), result.rejection());
        assertEquals(30, result.reputationUsed());
        assertEquals(1, data.offers(world.registries()).get(0).uses());
        assertTrue(data.xp() > 0);

        int initialOffers = data.offers(world.registries()).size();
        data.setXp(70);
        assertEquals(3, data.level());
        assertTrue(VillagerRuntime.restock(world, villager));
        assertEquals(0, data.offers(world.registries()).get(0).uses());
        assertEquals(0, data.fatigueTicks());
        assertTrue(data.offers(world.registries()).size() >= initialOffers);
        assertEquals(3, data.level());

        Combat.damage(world, villager, DamageSource.of(DamageKind.GENERIC), 1.0);
        assertTrue(villager.getLong("panic_until", 0L) > world.currentTick());
        assertTrue(villager.hasVisualFlag(ResourceLocation.of(BaseMod.NAMESPACE, "panic")));
        world.setTimeOfDay(15_000L);
        for (int tick = 0; tick < 25; tick++) {
            world.tick(world.currentTick() + 1);
        }
        assertTrue(villager.hasVisualFlag(ResourceLocation.of(BaseMod.NAMESPACE, "sleeping")));
        world.setTimeOfDay(6_000L);
        for (int tick = 0; tick < 25; tick++) {
            world.tick(world.currentTick() + 1);
        }
        assertFalse(villager.hasVisualFlag(ResourceLocation.of(BaseMod.NAMESPACE, "sleeping")));

        assertTrue(harness.item("villager_spawn_egg").settings().spawnEntity().isPresent());
        assertTrue(harness.item("wandering_trader_spawn_egg").settings().spawnEntity().isPresent());
        assertTrue(harness.item("pillager_spawn_egg").settings().spawnEntity().isPresent());
        Entity trader = world.spawnEntity(
                entityType(world, "wandering_trader"), new Vec3(8.5, 101.0, 8.5)).orElseThrow();
        MerchantData traderData = MerchantData.of(trader);
        assertEquals("wandering_trader", traderData.profession().path());
        assertFalse(traderData.offers(world.registries()).isEmpty());
        assertTrue(trader.hasVisualFlag(ResourceLocation.of(BaseMod.NAMESPACE, "wandering_trader")));
    }

    private static void villagersBreedAndBabiesGrowIntoAdults(BaseTestHarness harness) {
        World world = harness.newWorld(9303L);
        fillPlatform(world, harness.block("stone"), 0, 15, 0, 15, 100);
        EntityType villagerType = entityType(world, "villager");
        Entity first = world.spawnEntity(villagerType, new Vec3(4.5, 101.0, 4.5)).orElseThrow();
        Entity second = world.spawnEntity(villagerType, new Vec3(6.5, 101.0, 4.5)).orElseThrow();
        Entity baby = VillagerRuntime.breed(world, first, second).orElseThrow();
        assertTrue(AnimalBreeding.isBaby(baby));
        assertTrue(baby.getLong(AnimalBreeding.KEY_BREED_COOLDOWN, 0L)
                == 0L || first.getLong(AnimalBreeding.KEY_BREED_COOLDOWN, 0L) > world.currentTick());
        baby.putInt(AnimalBreeding.KEY_GROWTH_TICKS, 2);
        for (int tick = 0; tick < 2; tick++) {
            world.tick(world.currentTick() + 1);
        }
        assertFalse(AnimalBreeding.isBaby(baby));
    }

    private static void raidWavesSpawnAllRequiredRaidersAndResolveVictoryAndDefeat(BaseTestHarness harness) {
        World world = harness.newWorld(9304L);
        fillPlatform(world, harness.block("stone"), 0, 15, 0, 15, 100);
        long raidId = world.raids().startRaid(new BlockPos(8, 101, 8), 2).orElseThrow();
        Raid first = world.raids().raid(raidId).orElseThrow();
        assertEquals(1, first.currentWave());
        assertEquals(4, first.totalWaves());
        assertTrue(first.raidersAlive() > 0);

        Set<String> seen = new LinkedHashSet<>();
        for (int tick = 0; tick < 400 && world.raids().raid(raidId).isPresent(); tick++) {
            Raid raid = world.raids().raid(raidId).orElse(null);
            if (raid != null) {
                for (int entityId : raid.raiderIds()) {
                    Entity raider = world.entityOrNull(entityId);
                    if (raider != null && raider.isAlive()) {
                        seen.add(entityTypePath(world, raider.type()));
                        Combat.damage(world, raider,
                                DamageSource.of(DamageKind.GENERIC).bypassingInvulnerability(), 1000);
                    }
                }
            }
            world.tick(world.currentTick() + 1);
        }
        assertTrue(world.raids().raid(raidId).isEmpty(), "raid should finish after clearing all waves");
        assertTrue(seen.containsAll(Set.of("pillager", "vindicator", "evoker", "witch", "ravager")),
                "raid waves must spawn all required raiders, saw " + seen);
        List<RaidOutcome> outcomes = world.raids().drainOutcomes();
        assertEquals(1, outcomes.size());
        assertTrue(outcomes.get(0).victory());

        World defeatWorld = harness.newWorld(9305L);
        fillPlatform(defeatWorld, harness.block("stone"), 0, 15, 0, 15, 100);
        Entity defender = defeatWorld.spawnEntity(
                entityType(defeatWorld, "villager"), new Vec3(8.5, 101.0, 8.5)).orElseThrow();
        long defeatId = defeatWorld.raids().startRaid(new BlockPos(8, 101, 8), 1).orElseThrow();
        Combat.damage(defeatWorld, defender,
                DamageSource.of(DamageKind.GENERIC).bypassingInvulnerability(), 1000);
        defeatWorld.tick(1);
        assertTrue(defeatWorld.raids().raid(defeatId).isEmpty());
        List<RaidOutcome> defeatOutcomes = defeatWorld.raids().drainOutcomes();
        assertEquals(1, defeatOutcomes.size());
        assertFalse(defeatOutcomes.get(0).victory());
    }

    private static void evokerFangsFactoryDamagesTargetThenDespawns(BaseTestHarness harness) {
        World world = harness.newWorld(9306L);
        fillPlatform(world, harness.block("stone"), 0, 15, 0, 15, 100);
        Entity victim = world.spawnEntity(
                entityType(world, "cow"), new Vec3(5.5, 101.0, 5.5)).orElseThrow();
        victim.goals().clear(new AiContext(world, victim, world.currentTick()));
        double before = victim.health();
        Entity fangs = world.spawnEntity(
                entityType(world, "evoker_fangs"), victim.position()).orElseThrow();
        assertNotNull(fangs);
        for (int tick = 0; tick < 25; tick++) {
            world.tick(world.currentTick() + 1);
        }
        assertTrue(victim.health() < before, "evoker fangs should damage overlapping target");
        assertTrue(world.entity(fangs.id()).isEmpty(), "fangs should despawn after their active window");
    }

    private static EntityType entityType(World world, String path) {
        return world.registries().registry(Registries.ENTITY_TYPE)
                .getOrThrow(ResourceLocation.of(BaseMod.NAMESPACE, path));
    }

    private static String entityTypePath(World world, EntityType type) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        return types.keyOf(type).map(key -> key.location().path()).orElse("");
    }

    private static void fillPlatform(
            World world, Block stone, int minX, int maxX, int minZ, int maxZ, int y) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                world.setBlockState(x, y, z, stone.defaultState());
            }
        }
    }
}
