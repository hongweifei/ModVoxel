package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.ai.AiContext;
import dev.modvoxel.engine.ai.AiMovement;
import dev.modvoxel.engine.ai.Goal;
import dev.modvoxel.engine.ai.MeleeAttackGoal;
import dev.modvoxel.engine.ai.RangedAttackGoal;
import dev.modvoxel.engine.ai.TargetGoal;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntitySpawnEvent;
import dev.modvoxel.engine.entity.Projectile;
import dev.modvoxel.engine.entity.ProjectileHit;
import dev.modvoxel.engine.entity.ProjectileProperties;
import dev.modvoxel.engine.entity.Projectiles;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.World;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * {@link ParityContent} 注册的奇偶实体类型的轻量级共享行为：敌对生物获取附近的目标并使用近战或简单的远程攻击，而被动生物则确定性地徘徊。所有移动和战斗都通过公共 AI/projectile API。
 */
final class ParityMobRuntime {

    private static final ProjectileProperties ARROW_PROPERTIES =
            new ProjectileProperties(0.02, 0.99, 100);

    private ParityMobRuntime() {
    }

    static void registerEvents(ModContext context, List<EntityType> hostileTypes, List<EntityType> passiveTypes) {
        Set<EntityType> hostiles = identitySet(hostileTypes);
        Set<EntityType> passives = identitySet(passiveTypes);
        context.events().subscribe(EntitySpawnEvent.class, event -> {
            Entity entity = event.entity();
            if (hostiles.contains(entity.type())) {
                configureHostile(event.world(), entity);
            } else if (passives.contains(entity.type())) {
                configurePassive(entity);
            }
        });
    }

    private static Set<EntityType> identitySet(List<EntityType> types) {
        Set<EntityType> set = Collections.newSetFromMap(new IdentityHashMap<>());
        set.addAll(types);
        return set;
    }

    private static void configureHostile(World world, Entity entity) {
        double speed = entity.type().settings().movementSpeed();
        double attack = entity.type().settings().attackDamage();
        entity.goals().add(new TargetGoal(1, 16.0, candidate ->
                candidate != entity && candidate.isAlive()
                        && candidate.type().settings().category() != EntityCategory.HOSTILE));
        EntityType arrowType = entity.type().settings().rangedDamage() > 0.0
                ? world.registries().registry(Registries.ENTITY_TYPE)
                        .get(ResourceLocation.of(BaseMod.NAMESPACE, "arrow"))
                        .orElse(null)
                : null;
        if (arrowType != null) {
            double damage = entity.type().settings().rangedDamage();
            int interval = entity.type().settings().rangedIntervalTicks();
            entity.goals().add(new RangedAttackGoal(
                    2,
                    4.0,
                    16.0,
                    speed * 0.5,
                    interval,
                    candidate -> true,
                    (fireWorld, attacker, target) -> fireArrow(
                            fireWorld, attacker, target, arrowType, damage)));
            entity.goals().add(new MeleeAttackGoal(
                    3,
                    speed,
                    2.5,
                    3.0,
                    20,
                    (attacker, target) -> true,
                    (attackWorld, attacker, target) -> melee(attackWorld, attacker, target, attack)));
        } else {
            entity.goals().add(new MeleeAttackGoal(
                    2,
                    speed,
                    2.5,
                    16.0,
                    20,
                    (attacker, target) -> true,
                    (attackWorld, attacker, target) -> melee(attackWorld, attacker, target, attack)));
        }
    }

    private static void melee(World world, Entity attacker, Entity target, double damage) {
        Combat.damage(
                world,
                target,
                DamageSource.fromEntity(DamageKind.MELEE, attacker.id()),
                damage);
    }

    private static void fireArrow(
            World world, Entity attacker, Entity target, EntityType arrowType, double damage) {
        Vec3 from = attacker.position().add(0.0, attacker.type().settings().height() * 0.75, 0.0);
        Vec3 to = target.position().add(0.0, target.type().settings().height() * 0.5, 0.0);
        Vec3 delta = to.subtract(from);
        double length = Math.sqrt(delta.x() * delta.x() + delta.y() * delta.y() + delta.z() * delta.z());
        if (length < 1.0e-6) {
            return;
        }
        double speed = 0.8;
        Vec3 velocity = new Vec3(
                delta.x() / length * speed,
                delta.y() / length * speed + 0.02,
                delta.z() / length * speed);
        Projectiles.spawn(
                world,
                arrowType,
                from,
                velocity,
                ARROW_PROPERTIES,
                attacker.id(),
                (impactWorld, projectile, hit) -> applyArrowDamage(impactWorld, projectile, hit, damage));
    }

    private static void applyArrowDamage(
            World world, Projectile projectile, ProjectileHit hit, double damage) {
        Entity victim = hit.hitEntity().orElse(null);
        if (victim == null || !victim.isAlive()) {
            return;
        }
        Combat.damage(
                world,
                victim,
                DamageSource.fromEntity(DamageKind.RANGED, projectile.ownerId()),
                damage);
    }

    private static void configurePassive(Entity entity) {
        entity.goals().add(new WanderGoal(entity.type().settings().movementSpeed()));
    }

    /** 通用被动平价生物使用的确定性短程徘徊。 */
    private static final class WanderGoal implements Goal {

        private final double speed;
        private long nextDecisionTick;
        private double targetX;
        private double targetZ;
        private boolean hasTarget;

        private WanderGoal(double speed) {
            this.speed = speed;
        }

        @Override
        public boolean canStart(AiContext context) {
            return true;
        }

        @Override
        public void start(AiContext context) {
            hasTarget = false;
            nextDecisionTick = 0L;
        }

        @Override
        public void tick(AiContext context) {
            Entity entity = context.entity();
            long tick = context.currentTick();
            if (!hasTarget || tick >= nextDecisionTick) {
                long mixed = DeterministicRandom.mix(
                        context.world().seed()
                                ^ ((long) entity.id() * 0x9E3779B97F4A7C15L)
                                ^ (tick * 0xBF58476D1CE4E5B9L));
                double angle = ((mixed >>> 11) & 0xFFFFL) / 65536.0 * Math.PI * 2.0;
                double radius = 2.0 + ((mixed >>> 35) & 0xFFL) / 255.0 * 3.0;
                Vec3 position = entity.position();
                targetX = position.x() + Math.cos(angle) * radius;
                targetZ = position.z() + Math.sin(angle) * radius;
                nextDecisionTick = tick + 60L + (entity.id() & 31);
                hasTarget = true;
            }
            Vec3 position = entity.position();
            double dx = targetX - position.x();
            double dz = targetZ - position.z();
            if (dx * dx + dz * dz < 0.16) {
                AiMovement.stop(context.world(), entity);
                hasTarget = false;
                return;
            }
            AiMovement.travelToward(
                    context.world(), entity, targetX, position.y(), targetZ, speed);
        }

        @Override
        public void stop(AiContext context) {
            hasTarget = false;
            AiMovement.stop(context.world(), context.entity());
        }
    }
}
