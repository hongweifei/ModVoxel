package dev.modvoxel.engine;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.MobEffectSettings;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.gameplay.MobEffectBehavior;
import dev.modvoxel.api.gameplay.MobEffectContext;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.DamageResult;
import dev.modvoxel.engine.entity.EffectRuntime;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.simulation.Simulation;
import dev.modvoxel.engine.entity.EntityDamageEvent;
import dev.modvoxel.engine.entity.EntityDeathEvent;
import dev.modvoxel.engine.entity.MobEffectInstance;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatAndEffectsTest {

    @Test
    void combatDamageEffectsHooksAndSimulationTicksBehaveDeterministically() {
        damageAppliesKnockbackHonorsInvulnerabilityAndResolvesDeathEvents();
        effectsStackRefreshUpgradeExpireAndDispatchHooks();
        effectContextCanDamageKnockbackAndToggleVisualFlags();
        simulationTickDrivesEntityEffectsWithMatchingWorldTick();
    }

    void damageAppliesKnockbackHonorsInvulnerabilityAndResolvesDeathEvents() {
        TestContent content = TestContent.create();
        World world = content.newWorld(1L);
        Entity entity = new Entity(1, content.walker, new Vec3(2.5, 1.0, 2.5));
        assertTrue(world.addEntity(entity));

        DamageResult first = Combat.damage(
                world, entity, DamageSource.of(DamageKind.GENERIC), 5.0, new Vec3(0.5, 0.25, -0.25));
        assertTrue(first.damaged());
        assertFalse(first.killed());
        assertEquals(5.0, first.appliedDamage(), 1.0e-9);
        assertEquals(15.0, entity.health(), 1.0e-9);
        assertEquals(0.5, entity.velocity().x(), 1.0e-9);
        assertEquals(0.25, entity.velocity().y(), 1.0e-9);
        assertEquals(-0.25, entity.velocity().z(), 1.0e-9);
        assertEquals(Combat.INVULNERABILITY_TICKS, entity.invulnerabilityTicks());

        DamageResult ignored = Combat.damage(world, entity, DamageSource.of(DamageKind.GENERIC), 5.0);
        assertFalse(ignored.damaged());
        assertEquals(15.0, entity.health(), 1.0e-9);

        DamageResult bypass = Combat.damage(
                world,
                entity,
                DamageSource.of(DamageKind.FREEZE).bypassingInvulnerability(),
                2.0);
        assertTrue(bypass.damaged());
        assertEquals(13.0, entity.health(), 1.0e-9);

        world.tick(1);
        assertEquals(Combat.INVULNERABILITY_TICKS - 1, entity.invulnerabilityTicks());

        Subscription cancelDamage = content.events.subscribe(EntityDamageEvent.class, event -> event.cancel());
        entity.setInvulnerabilityTicks(0);
        assertFalse(Combat.damage(world, entity, DamageSource.of(DamageKind.GENERIC), 3.0).damaged());
        assertEquals(13.0, entity.health(), 1.0e-9);
        cancelDamage.unsubscribe();

        Subscription adjustDamage = content.events.subscribe(EntityDamageEvent.class, event -> event.setAmount(1.0));
        entity.setInvulnerabilityTicks(0);
        DamageResult adjusted = Combat.damage(world, entity, DamageSource.of(DamageKind.GENERIC), 3.0);
        assertEquals(1.0, adjusted.appliedDamage(), 1.0e-9);
        assertEquals(12.0, entity.health(), 1.0e-9);
        adjustDamage.unsubscribe();

        Subscription cancelDeath = content.events.subscribe(EntityDeathEvent.class, event -> {
            event.addDrop(ItemStack.of(content.stoneItem, 1));
            event.cancel();
        });
        entity.setInvulnerabilityTicks(0);
        DamageResult survived = Combat.damage(world, entity, DamageSource.of(DamageKind.GENERIC), 100.0);
        assertTrue(survived.damaged());
        assertFalse(survived.killed());
        assertTrue(entity.isAlive());
        assertEquals(1.0, entity.health(), 1.0e-9);
        assertTrue(world.entity(entity.id()).isPresent());
        cancelDeath.unsubscribe();

        Subscription deathDrops = content.events.subscribe(EntityDeathEvent.class,
                event -> event.addDrop(ItemStack.of(content.stoneItem, 2)));
        entity.setInvulnerabilityTicks(0);
        DamageResult killed = Combat.damage(world, entity, DamageSource.of(DamageKind.GENERIC), 100.0);
        assertTrue(killed.killed());
        assertFalse(entity.isAlive());
        assertEquals(0.0, entity.health(), 1.0e-9);
        assertEquals(1, killed.drops().size());
        assertSame(content.stoneItem, killed.drops().get(0).item());
        assertEquals(2, killed.drops().get(0).count());
        assertTrue(world.entity(entity.id()).isEmpty());
        deathDrops.unsubscribe();
    }

    void effectsStackRefreshUpgradeExpireAndDispatchHooks() {
        TestContent content = TestContent.create();
        World world = content.newWorld(2L);
        Entity entity = new Entity(1, content.walker, new Vec3(0.0, 10.0, 0.0));
        world.addEntity(entity);
        List<String> log = new ArrayList<>();
        MobEffect effect = new MobEffect(new MobEffectSettings(0x112233, 2, true), new MobEffectBehavior() {
            @Override
            public void onApplied(MobEffectContext context) {
                log.add("apply:" + context.amplifier() + ":" + context.remainingTicks());
            }

            @Override
            public void onRemoved(MobEffectContext context) {
                log.add("remove:" + context.elapsedTicks());
            }

            @Override
            public void onTick(MobEffectContext context) {
                log.add("tick:" + context.elapsedTicks() + ":" + context.remainingTicks());
            }
        });

        assertTrue(EffectRuntime.apply(world, entity, effect, 3, 0));
        assertTrue(entity.hasEffect(effect));
        assertEquals(List.of("apply:0:3"), log);

        world.tick(1);
        world.tick(2);
        assertEquals(List.of("apply:0:3", "tick:0:3", "tick:1:2"), log);

        // 相同的放大器刷新可延长持续时间，而无需重置已过去或重新发射 onApplied。
        assertTrue(EffectRuntime.apply(world, entity, effect, 5, 0, true, false));
        MobEffectInstance refreshed = entity.effect(effect).orElseThrow();
        assertEquals(5, refreshed.durationTicks());
        assertEquals(2, refreshed.elapsedTicks());
        assertEquals(0, refreshed.amplifier());
        assertTrue(refreshed.ambient());
        assertEquals(3, log.size(), "same-level refresh must not call onApplied");

        world.tick(3);
        assertEquals("tick:2:5", log.get(log.size() - 1));

        // 更高的放大器取代实例，重置已过去并触发 onApplied。
        assertTrue(EffectRuntime.apply(world, entity, effect, 2, 1, true, false));
        MobEffectInstance upgraded = entity.effect(effect).orElseThrow();
        assertEquals(1, upgraded.amplifier());
        assertEquals(0, upgraded.elapsedTicks());
        assertEquals(2, upgraded.durationTicks());
        assertTrue(upgraded.ambient());
        assertTrue(upgraded.showParticles(), "existing particle flag is combined on amplifier upgrade");
        assertEquals("apply:1:2", log.get(log.size() - 1));

        assertTrue(EffectRuntime.remove(world, entity, effect));
        assertFalse(entity.hasEffect(effect));
        assertEquals("remove:0", log.get(log.size() - 1));
        assertFalse(EffectRuntime.remove(world, entity, effect));

        // 持续时间到期在最终刻回调后自动删除。
        assertTrue(EffectRuntime.apply(world, entity, effect, 2, 0));
        world.tick(4);
        assertTrue(entity.hasEffect(effect));
        MobEffectInstance nearlyExpired = entity.effect(effect).orElseThrow();
        assertEquals(1, nearlyExpired.durationTicks());
        assertEquals(1, nearlyExpired.elapsedTicks());
        world.tick(5);
        assertFalse(entity.hasEffect(effect));
        assertTrue(log.get(log.size() - 2).equals("tick:1:1"));
        assertTrue(log.get(log.size() - 1).equals("remove:1"));
    }

    void effectContextCanDamageKnockbackAndToggleVisualFlags() {
        TestContent content = TestContent.create();
        World world = content.newWorld(3L);
        Entity entity = new Entity(1, content.walker, new Vec3(0.0, 10.0, 0.0));
        world.addEntity(entity);
        ResourceLocation flag = ResourceLocation.of("test", "shaking");
        AtomicInteger ticks = new AtomicInteger();
        MobEffect effect = new MobEffect(new MobEffectSettings(0xFFFFFF, 0, false), new MobEffectBehavior() {
            @Override
            public void onApplied(MobEffectContext context) {
                context.setVisualFlag(flag, true);
            }

            @Override
            public void onRemoved(MobEffectContext context) {
                context.setVisualFlag(flag, false);
            }

            @Override
            public void onTick(MobEffectContext context) {
                ticks.incrementAndGet();
                if (context.elapsedTicks() == 1) {
                    context.damage(2.5, DamageSource.of(DamageKind.FREEZE).bypassingInvulnerability());
                    context.applyKnockback(new Vec3(0.2, 0.0, 0.0));
                }
            }
        });

        assertTrue(EffectRuntime.apply(world, entity, effect, 5, 0));
        assertTrue(entity.hasVisualFlag(flag));
        world.tick(1);
        assertEquals(20.0, entity.health(), 1.0e-9);
        world.tick(2);
        assertEquals(17.5, entity.health(), 1.0e-9);
        assertEquals(0.2, entity.velocity().x(), 1.0e-9);
        assertEquals(2, ticks.get());
        world.tick(3);
        world.tick(4);
        world.tick(5);
        assertFalse(entity.hasEffect(effect));
        assertFalse(entity.hasVisualFlag(flag));
        assertEquals(5, ticks.get());
    }

    void simulationTickDrivesEntityEffectsWithMatchingWorldTick() {
        TestContent content = TestContent.create();
        World world = content.newWorld(4L);
        Entity entity = new Entity(1, content.walker, new Vec3(0.0, 10.0, 0.0));
        world.addEntity(entity);
        Simulation simulation = new Simulation(world, content.events);
        assertTrue(EffectRuntime.apply(world, entity, content.chill, 5, 0));

        assertEquals(1L, simulation.tick());
        assertEquals(1L, world.currentTick());
        assertEquals(1, entity.effect(content.chill).orElseThrow().elapsedTicks());
        assertEquals(4, entity.effect(content.chill).orElseThrow().durationTicks());
        assertEquals(2L, simulation.tick());
        assertEquals(2L, world.currentTick());
        assertEquals(2, entity.effect(content.chill).orElseThrow().elapsedTicks());
    }

    @Test
    void entityHealthEffectsVelocityAndFlagsSurviveSaveLoad() {
        try (EngineWorkspace workspace = EngineWorkspace.create()) {
            TestContent content = TestContent.create();
            BinaryWorldStorage storage = new BinaryWorldStorage();
            World world = content.newWorld(9L);
            Entity entity = new Entity(7, content.walker, new Vec3(1.25, 20.5, -3.75));
            world.addEntity(entity);
            entity.setHealth(11.5);
            entity.setVelocity(new Vec3(0.1, 0.2, 0.3));
            entity.setYaw(45.0f);
            entity.setPitch(-15.0f);
            entity.setOnGround(true);
            entity.setVisualFlag(ResourceLocation.of("test", "glow"), true);
            assertTrue(EffectRuntime.apply(
                    world, entity, content.chill, 100, 2, true, false));

            Path saveFile = workspace.path("combat.mvxw");
            storage.save(world, saveFile);
            World loaded = storage.load(saveFile, content.registries, content.events, content.newPipeline());

            assertEquals(1, loaded.entityCount());
            Entity restored = loaded.entity(7).orElseThrow();
            assertSame(content.walker, restored.type());
            assertEquals(new Vec3(1.25, 20.5, -3.75), restored.position());
            assertEquals(new Vec3(0.1, 0.2, 0.3), restored.velocity());
            assertEquals(45.0f, restored.yaw());
            assertEquals(-15.0f, restored.pitch());
            assertTrue(restored.isOnGround());
            assertEquals(11.5, restored.health(), 1.0e-9);
            assertTrue(restored.hasVisualFlag(ResourceLocation.of("test", "glow")));
            MobEffectInstance effect = restored.effect(content.chill).orElseThrow();
            assertSame(content.chill, effect.effect());
            assertEquals(100, effect.durationTicks());
            assertEquals(0, effect.elapsedTicks());
            assertEquals(2, effect.amplifier());
            assertTrue(effect.ambient());
            assertFalse(effect.showParticles());
        }
    }
}
