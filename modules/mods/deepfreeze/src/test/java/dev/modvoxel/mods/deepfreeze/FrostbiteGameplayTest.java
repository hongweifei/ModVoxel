package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.mods.base.BaseTestHarness;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.DamageResult;
import dev.modvoxel.engine.entity.EffectRuntime;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityDamageEvent;
import dev.modvoxel.engine.entity.ProjectileHit;
import dev.modvoxel.engine.entity.ProjectileHitEvent;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.mods.deepfreeze.DeepFreezeContent;
import dev.modvoxel.mods.deepfreeze.FrostbiteEntity;
import dev.modvoxel.mods.deepfreeze.FrostbiteRuntime;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrostbiteGameplayTest {

    private static final int FLOOR_Y = 110;
    private static final double FEET_Y = FLOOR_Y + 1.0;

    private static void buildPlatform(World world, BaseTestHarness harness) {
        Block stone = harness.registries.registry(Registries.BLOCK).getOrThrow(harness.id("stone"));
        for (int x = 0; x <= 12; x++) {
            for (int z = 0; z <= 6; z++) {
                world.setBlockState(x, FLOOR_Y, z, stone.defaultState());
            }
        }
    }

    private static EntityType driftCube(BaseTestHarness harness) {
        return harness.registries.registry(Registries.ENTITY_TYPE).getOrThrow(harness.id("drift_cube"));
    }

    @Test
    void spawnRangedAndMeleeCombatUseDeterministicOfficialEntities() {
        spawnIsDeterministicAndCarriesAmmoInAboutAQuarterOfCases();
        rangedThrowHitsTargetWithVelocityScaledDamageAndKnockback();
        meleeAppliesFreezingAndFrostbiteIsImmuneToFreezing();
    }

    @Test
    void freezingLifecycleAndDeathDropsAreDeterministic() {
        freezingSlowsShakesDamagesPeriodicallyAndExpires();
        deathDropsRottenFleshAndIceBallsDeterministically();
    }

    private void spawnIsDeterministicAndCarriesAmmoInAboutAQuarterOfCases() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World first = harness.newWorld(404L);
        World second = harness.newWorld(404L);
        int armed = 0;
        for (int index = 0; index < 32; index++) {
            Vec3 position = new Vec3(index, 100.0, 0.0);
            FrostbiteEntity a = FrostbiteRuntime.spawn(first, position, content).orElseThrow();
            FrostbiteEntity b = FrostbiteRuntime.spawn(second, position, content).orElseThrow();
            assertEquals(a.iceBalls(), b.iceBalls());
            assertEquals(a.id(), b.id());
            assertEquals(24.0, a.health(), 1.0e-9);
            assertEquals(3, a.goals().goals().size());
            armed += a.iceBalls();
        }
        assertTrue(armed > 0, "some deterministic spawns carry an ice ball");
        assertTrue(armed < 32, "not every deterministic spawn carries an ice ball");
    }

    private void rangedThrowHitsTargetWithVelocityScaledDamageAndKnockback() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World world = harness.newWorld(101L);
        buildPlatform(world, harness);
        Entity target = new Entity(2, driftCube(harness), new Vec3(8.5, FEET_Y, 2.5));
        assertTrue(world.addEntity(target));
        List<EntityDamageEvent> damageEvents = new ArrayList<>();
        List<ProjectileHitEvent> hitEvents = new ArrayList<>();
        harness.events.subscribe(EntityDamageEvent.class, damageEvents::add);
        harness.events.subscribe(ProjectileHitEvent.class, hitEvents::add);

        FrostbiteEntity frostbite = FrostbiteRuntime.spawn(
                world, new Vec3(2.5, FEET_Y, 2.5), content, 1).orElseThrow();
        assertEquals(1, frostbite.iceBalls());

        long tick = 0;
        while (tick < 80 && damageEvents.isEmpty()) {
            world.tick(++tick);
        }

        assertFalse(damageEvents.isEmpty(), "ice ball should hit the target");
        assertEquals(1, hitEvents.size(), "ranged goal throws once per carried ice ball");
        ProjectileHit hit = hitEvents.get(0).hit();
        assertEquals(2, hit.hitEntity().orElseThrow().id());
        double speedAtImpact = hitEvents.get(0).projectile().velocity().length();
        EntityDamageEvent damage = damageEvents.get(0);
        assertEquals(2, damage.entity().id());
        assertEquals(DamageKind.RANGED, damage.source().kind());
        assertEquals(frostbite.id(), damage.source().causingEntityId());
        assertEquals(hitEvents.get(0).projectile().id(), damage.source().directEntityId());
        assertEquals(FrostbiteRuntime.iceBallDamage(speedAtImpact), damage.amount(), 1.0e-9);
        assertTrue(damage.amount() > FrostbiteRuntime.ICE_BALL_BASE_DAMAGE,
                "velocity adds damage above the base amount");
        assertEquals(20.0 - damage.amount(), target.health(), 1.0e-9);
        assertTrue(target.velocity().x() > 0.0, "knockback follows the projectile direction");
        assertEquals(0, frostbite.iceBalls());
        EntityType iceBallType = harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(harness.id("ice_ball"));
        assertTrue(world.entities().stream().noneMatch(entity -> entity.type() == iceBallType));
    }

    private void meleeAppliesFreezingAndFrostbiteIsImmuneToFreezing() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World world = harness.newWorld(102L);
        buildPlatform(world, harness);
        Entity target = new Entity(2, driftCube(harness), new Vec3(3.5, FEET_Y, 2.5));
        assertTrue(world.addEntity(target));
        FrostbiteEntity frostbite = FrostbiteRuntime.spawn(
                world, new Vec3(2.5, FEET_Y, 2.5), content, 0).orElseThrow();

        long tick = 0;
        while (tick < 40 && target.health() == 20.0) {
            world.tick(++tick);
        }
        assertEquals(17.0, target.health(), 1.0e-9);
        MobEffect freezing = harness.get(Registries.MOB_EFFECT, content.freezing);
        assertTrue(target.hasEffect(freezing));
        assertEquals(60, target.effect(freezing).orElseThrow().durationTicks());
        assertTrue(target.hasVisualFlag(DeepFreezeContent.FREEZING_SHAKING_FLAG));
        assertTrue(target.velocity().x() > 0.0);

        assertFalse(FrostbiteRuntime.applyFreezing(world, frostbite, 100, content));
        assertFalse(frostbite.hasEffect(freezing));
        assertTrue(EffectRuntime.apply(world, frostbite, freezing, 200, 0, false, true));
        BaseTestHarness.tick(world, 200);
        assertEquals(24.0, frostbite.health(), 1.0e-9);
        assertFalse(frostbite.hasVisualFlag(DeepFreezeContent.FREEZING_SHAKING_FLAG));
    }

    private void freezingSlowsShakesDamagesPeriodicallyAndExpires() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World world = harness.newWorld(202L);
        Entity target = new Entity(1, driftCube(harness), new Vec3(0.0, 100.0, 0.0));
        target.setFoodLevel(10);
        assertTrue(world.addEntity(target));
        target.setVelocity(new Vec3(1.0, 0.0, 0.0));
        MobEffect freezing = harness.get(Registries.MOB_EFFECT, content.freezing);

        assertTrue(EffectRuntime.apply(world, target, freezing, 200, 0, false, true));
        assertEquals(0, target.effect(freezing).orElseThrow().elapsedTicks());
        assertTrue(target.hasVisualFlag(DeepFreezeContent.FREEZING_SHAKING_FLAG));

        BaseTestHarness.tick(world, 140);
        assertEquals(140, target.effect(freezing).orElseThrow().elapsedTicks());
        assertEquals(20.0, target.health(), 1.0e-9);
        assertEquals(0.5, target.velocity().x(), 1.0e-6, "slow ramps to 50% over 140 ticks");

        BaseTestHarness.tick(world, 1);
        assertEquals(18.5, target.health(), 1.0e-9, "first freeze damage at elapsed 140");
        BaseTestHarness.tick(world, 40);
        assertEquals(17.0, target.health(), 1.0e-9, "freeze damage repeats every 40 ticks");
        BaseTestHarness.tick(world, 19);
        assertEquals(200, world.currentTick());
        assertFalse(target.hasEffect(freezing), "effect expires after 200 ticks");
        assertFalse(target.hasVisualFlag(DeepFreezeContent.FREEZING_SHAKING_FLAG));
        assertEquals(17.0, target.health(), 1.0e-9);
    }

    private void deathDropsRottenFleshAndIceBallsDeterministically() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World first = harness.newWorld(303L);
        World second = harness.newWorld(303L);
        Item rottenFlesh = harness.get(Registries.ITEM, content.rottenFlesh);
        Item iceBall = harness.get(Registries.ITEM, content.iceBall);
        List<String> firstDrops = new ArrayList<>();
        List<String> secondDrops = new ArrayList<>();
        int totalDrops = 0;

        for (int index = 0; index < 8; index++) {
            Vec3 position = new Vec3(index, 100.0, 0.0);
            FrostbiteEntity a = FrostbiteRuntime.spawn(first, position, content, 0).orElseThrow();
            FrostbiteEntity b = FrostbiteRuntime.spawn(second, position, content, 0).orElseThrow();
            DamageResult resultA = Combat.damage(first, a, DamageSource.of(DamageKind.GENERIC), 1000.0);
            DamageResult resultB = Combat.damage(second, b, DamageSource.of(DamageKind.GENERIC), 1000.0);
            assertTrue(resultA.killed());
            assertTrue(resultB.killed());
            assertEquals(describe(resultA.drops(), rottenFlesh, iceBall),
                    describe(resultB.drops(), rottenFlesh, iceBall));
            for (ItemStack stack : resultA.drops()) {
                assertTrue(stack.item() == rottenFlesh || stack.item() == iceBall);
                if (stack.item() == rottenFlesh) {
                    assertTrue(stack.count() >= 1 && stack.count() <= 2);
                } else {
                    assertTrue(stack.count() >= 1 && stack.count() <= 3);
                }
                totalDrops += stack.count();
            }
            firstDrops.add(describe(resultA.drops(), rottenFlesh, iceBall));
            secondDrops.add(describe(resultB.drops(), rottenFlesh, iceBall));
        }
        assertTrue(totalDrops > 0, "frostbite drops rotten flesh and/or ice balls");
        assertEquals(firstDrops, secondDrops);
    }

    private static String describe(List<ItemStack> drops, Item rottenFlesh, Item iceBall) {
        List<String> parts = new ArrayList<>();
        for (ItemStack stack : drops) {
            String name = stack.item() == rottenFlesh ? "rotten_flesh"
                    : stack.item() == iceBall ? "ice_ball" : "other";
            parts.add(name + "x" + stack.count());
        }
        return String.join(",", parts);
    }
}
