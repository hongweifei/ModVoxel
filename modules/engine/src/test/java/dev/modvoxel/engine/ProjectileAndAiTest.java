package dev.modvoxel.engine;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.ai.Goal;
import dev.modvoxel.engine.ai.GoalScheduler;
import dev.modvoxel.engine.ai.MeleeAttackGoal;
import dev.modvoxel.engine.ai.RangedAttackGoal;
import dev.modvoxel.engine.ai.TargetGoal;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.Projectile;
import dev.modvoxel.engine.entity.ProjectileHit;
import dev.modvoxel.engine.entity.ProjectileHitEvent;
import dev.modvoxel.engine.entity.ProjectileProperties;
import dev.modvoxel.engine.entity.Projectiles;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectileAndAiTest {

    @Test
    void projectilesApplyGravityHitBlocksEntitiesAndHonorSpawnCancellation() {
        projectileAppliesGravityDragHitsBlocksAndDespawns();
        projectileHitsEntitiesExcludesOwnerAndHonorsSpawnCancellation();
    }

    @Test
    void goalSchedulerPrioritiesInterruptionsAndCombatGoalsAreDeterministic() {
        goalSchedulerRunsPrioritiesInterruptsAndContinues();
        targetRangedAndMeleeGoalsChooseModeByDistanceAndAmmo();
    }

    void projectileAppliesGravityDragHitsBlocksAndDespawns() {
        TestContent content = TestContent.create();
        World world = content.newWorld(1L);
        world.setBlockState(3, 0, 2, content.stone.defaultState());
        List<ProjectileHit> hits = new ArrayList<>();
        AtomicInteger events = new AtomicInteger();
        content.events.subscribe(ProjectileHitEvent.class, event -> events.incrementAndGet());

        Optional<Projectile> spawned = Projectiles.spawn(
                world,
                content.walker,
                new Vec3(2.5, 0.6, 2.5),
                new Vec3(2.0, 0.0, 0.0),
                new ProjectileProperties(0.0, 1.0, 50),
                -1,
                (impactWorld, projectile, hit) -> hits.add(hit));
        assertTrue(spawned.isPresent());
        Projectile projectile = spawned.get();
        assertEquals(1, world.entityCount());

        for (int tick = 1; tick <= 10 && world.entity(projectile.id()).isPresent(); tick++) {
            world.tick(tick);
        }

        assertEquals(1, hits.size());
        assertEquals(new BlockPos(3, 0, 2), hits.get(0).blockPos());
        assertTrue(hits.get(0).hitEntity().isEmpty());
        assertEquals(1, events.get());
        assertTrue(world.entity(projectile.id()).isEmpty(), "projectile must despawn after impact");

        // 重力和阻力会在移动前修改速度。
        Optional<Projectile> flying = Projectiles.spawn(
                world,
                content.walker,
                new Vec3(2.5, 10.0, 2.5),
                new Vec3(0.0, 1.0, 0.0),
                new ProjectileProperties(0.05, 0.5, 50),
                -1,
                (impactWorld, p, hit) -> {
                });
        Projectile flyer = flying.orElseThrow();
        world.tick(world.currentTick() + 1);
        assertEquals(0.45, flyer.velocity().y(), 1.0e-9);
        assertEquals(10.45, flyer.position().y(), 1.0e-9);
    }

    void projectileHitsEntitiesExcludesOwnerAndHonorsSpawnCancellation() {
        TestContent content = TestContent.create();
        World world = content.newWorld(2L);
        Entity target = new Entity(2, content.walker, new Vec3(5.0, 0.0, 2.5));
        assertTrue(world.addEntity(target));
        List<ProjectileHit> hits = new ArrayList<>();

        Projectile projectile = Projectiles.spawn(
                world,
                content.walker,
                new Vec3(2.5, 1.0, 2.5),
                new Vec3(1.0, 0.0, 0.0),
                new ProjectileProperties(0.0, 1.0, 50),
                -1,
                (impactWorld, p, hit) -> {
                    hits.add(hit);
                    if (hit.hitEntity().isPresent()) {
                        Combat.damage(impactWorld, hit.hitEntity().get(),
                                DamageSource.projectile(p.ownerId(), p.id()), 2.0, new Vec3(0.2, 0.0, 0.0));
                    }
                }).orElseThrow();
        for (int tick = 1; tick <= 20 && world.entity(projectile.id()).isPresent(); tick++) {
            world.tick(tick);
        }
        assertEquals(1, hits.size());
        assertTrue(hits.get(0).hitEntity().isPresent());
        assertEquals(2, hits.get(0).hitEntity().get().id());
        assertEquals(18.0, target.health(), 1.0e-9);
        assertEquals(0.2, target.velocity().x(), 1.0e-9);
        assertTrue(world.entity(projectile.id()).isEmpty());

        // 所有者 ID 将所有者排除在实体碰撞之外。
        Projectile owned = Projectiles.spawn(
                world,
                content.walker,
                new Vec3(2.5, 1.0, 2.5),
                new Vec3(1.0, 0.0, 0.0),
                new ProjectileProperties(0.0, 1.0, 50),
                target.id(),
                (impactWorld, p, hit) -> {
                }).orElseThrow();
        long tick = world.currentTick();
        for (int step = 0; step < 10; step++) {
            world.tick(++tick);
        }
        assertTrue(world.entity(owned.id()).isPresent(), "owner must not be hit by own projectile");
        assertTrue(owned.position().x() > 5.0);

        var cancel = content.events.subscribe(dev.modvoxel.engine.entity.EntitySpawnEvent.class,
                event -> event.cancel());
        Optional<Projectile> canceled = Projectiles.spawn(
                world,
                content.walker,
                new Vec3(0.0, 10.0, 0.0),
                Vec3.ZERO,
                ProjectileProperties.DEFAULT,
                -1,
                (impactWorld, p, hit) -> {
                });
        assertTrue(canceled.isEmpty());
        cancel.unsubscribe();
    }

    void goalSchedulerRunsPrioritiesInterruptsAndContinues() {
        TestContent content = TestContent.create();
        World world = content.newWorld(3L);
        Entity entity = new Entity(1, content.walker, new Vec3(0.0, 10.0, 0.0));
        world.addEntity(entity);
        List<String> log = new ArrayList<>();
        boolean[] allowHigh = {false};
        Goal low = new Goal() {
            @Override
            public int priority() {
                return 1;
            }

            @Override
            public boolean canStart(dev.modvoxel.engine.ai.AiContext context) {
                return true;
            }

            @Override
            public void start(dev.modvoxel.engine.ai.AiContext context) {
                log.add("low-start");
            }

            @Override
            public void tick(dev.modvoxel.engine.ai.AiContext context) {
                log.add("low-tick");
            }

            @Override
            public void stop(dev.modvoxel.engine.ai.AiContext context) {
                log.add("low-stop");
            }
        };
        Goal high = new Goal() {
            @Override
            public int priority() {
                return 5;
            }

            @Override
            public boolean canStart(dev.modvoxel.engine.ai.AiContext context) {
                return allowHigh[0];
            }

            @Override
            public void start(dev.modvoxel.engine.ai.AiContext context) {
                log.add("high-start");
            }

            @Override
            public boolean shouldContinue(dev.modvoxel.engine.ai.AiContext context) {
                return allowHigh[0];
            }

            @Override
            public void tick(dev.modvoxel.engine.ai.AiContext context) {
                log.add("high-tick");
            }

            @Override
            public void stop(dev.modvoxel.engine.ai.AiContext context) {
                log.add("high-stop");
            }
        };
        GoalScheduler scheduler = entity.goals();
        scheduler.add(low).add(high);
        assertEquals(List.of(high, low), scheduler.goals());

        world.tick(1);
        assertEquals(List.of("low-start", "low-tick"), log);
        assertTrue(scheduler.activeGoal().orElseThrow() == low);

        allowHigh[0] = true;
        world.tick(2);
        assertEquals(List.of("low-start", "low-tick", "low-stop", "high-start", "high-tick"), log);
        assertTrue(scheduler.activeGoal().orElseThrow() == high);

        allowHigh[0] = false;
        world.tick(3);
        assertEquals("high-stop", log.get(log.size() - 3));
        assertEquals("low-start", log.get(log.size() - 2));
        assertEquals("low-tick", log.get(log.size() - 1));
    }

    void targetRangedAndMeleeGoalsChooseModeByDistanceAndAmmo() {
        TestContent content = TestContent.create();
        World world = content.newWorld(4L);
        for (int x = 0; x <= 12; x++) {
            for (int z = 0; z <= 4; z++) {
                world.setBlockState(x, 0, z, content.stone.defaultState());
            }
        }
        Entity attacker = new Entity(1, content.walker, new Vec3(0.5, 1.0, 2.5));
        Entity target = new Entity(2, content.walker, new Vec3(8.5, 1.0, 2.5));
        assertTrue(world.addEntity(attacker));
        assertTrue(world.addEntity(target));
        boolean[] hasAmmo = {true};
        AtomicInteger rangedShots = new AtomicInteger();
        AtomicInteger meleeHits = new AtomicInteger();
        attacker.goals()
                .add(new TargetGoal(10, 16.0, candidate -> candidate.id() == 2))
                .add(new RangedAttackGoal(20, 2.0, 16.0, 0.1, 5, entity -> hasAmmo[0],
                        (w, a, t) -> {
                            rangedShots.incrementAndGet();
                            hasAmmo[0] = false;
                        }))
                .add(new MeleeAttackGoal(30, 0.25, 2.0, 16.0, 10,
                        (a, t) -> !hasAmmo[0] || a.position().distanceTo(t.position()) <= 2.0,
                        (w, a, t) -> meleeHits.incrementAndGet()));

        world.tick(1);
        assertTrue(attacker.target(world).isPresent());
        assertEquals(2, attacker.target(world).orElseThrow().id());
        assertEquals(0, rangedShots.get());

        world.tick(2);
        assertEquals(1, rangedShots.get(), "ranged goal fires once when in range with ammo");
        assertFalse(hasAmmo[0]);

        long tick = 2;
        for (int step = 0; step < 80 && meleeHits.get() == 0; step++) {
            world.tick(++tick);
        }
        assertTrue(meleeHits.get() >= 1, "melee goal takes over after ammo is spent and chases the target");
        assertTrue(attacker.position().distanceTo(target.position()) <= 2.5);
    }
}
