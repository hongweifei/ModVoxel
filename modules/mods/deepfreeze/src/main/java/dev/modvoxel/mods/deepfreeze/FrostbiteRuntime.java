package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.ai.MeleeAttackGoal;
import dev.modvoxel.engine.ai.RangedAttackGoal;
import dev.modvoxel.engine.ai.TargetGoal;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.DamageResult;
import dev.modvoxel.engine.entity.EffectRuntime;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityDeathEvent;
import dev.modvoxel.engine.entity.Projectile;
import dev.modvoxel.engine.entity.ProjectileHit;
import dev.modvoxel.engine.entity.ProjectileProperties;
import dev.modvoxel.engine.entity.Projectiles;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.mods.kit.ContentIds;

import java.util.Objects;
import java.util.Optional;

/**
 * 运行时原始 {@code modvoxel.deepfreeze:frostbite} 生物及其冰球射弹的接线：16 方块内的目标选择，携带冰球进行远程投掷，接近或没有弹药时近战，近战攻击时冻结 3 秒，带有击退的速度缩放冰球伤害，免疫通过实体类型标签和确定性死亡掉落。
 */
public final class FrostbiteRuntime {

    public static final double TARGET_RANGE = 16.0;
    public static final double MELEE_REACH = 2.0;
    public static final int MELEE_COOLDOWN_TICKS = 20;
    public static final int MELEE_FREEZE_DURATION_TICKS = 60;
    public static final double MELEE_KNOCKBACK = 0.4;
    public static final double KNOCKBACK_VERTICAL = 0.15;

    public static final double ICE_BALL_SPEED = 0.8;
    public static final double ICE_BALL_GRAVITY = 0.02;
    public static final double ICE_BALL_DRAG = 0.99;
    public static final int ICE_BALL_MAX_AGE_TICKS = 100;
    public static final double ICE_BALL_BASE_DAMAGE = 2.0;
    public static final double ICE_BALL_VELOCITY_DAMAGE_FACTOR = 1.0;
    public static final double ICE_BALL_KNOCKBACK = 0.4;
    public static final ProjectileProperties ICE_BALL_PROPERTIES =
            new ProjectileProperties(ICE_BALL_GRAVITY, ICE_BALL_DRAG, ICE_BALL_MAX_AGE_TICKS);

    private FrostbiteRuntime() {
    }

    /**
     * 生成 {@code position} 处冻伤。大约 25% 的生成冻伤携带一个冰球，从世界种子中确定性选择并分配实体 id。
     */
    public static Optional<FrostbiteEntity> spawn(World world, Vec3 position, DeepFreezeContent content) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(content, "content");
        int id = world.allocateEntityId();
        boolean hasIceBall = (DeterministicRandom.mix(
                world.seed() ^ ((long) id * 0x9E3779B97F4A7C15L)) & 3L) == 0L;
        return spawnWithId(world, position, content, id, hasIceBall ? 1 : 0);
    }

    /** 生成冻伤，并具有明确的冰球数（0 表示仅限徒手近战）。 */
    public static Optional<FrostbiteEntity> spawn(
            World world, Vec3 position, DeepFreezeContent content, int iceBalls) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(content, "content");
        if (iceBalls < 0) {
            throw new IllegalArgumentException("iceBalls must be non-negative");
        }
        return spawnWithId(world, position, content, world.allocateEntityId(), iceBalls);
    }

    private static Optional<FrostbiteEntity> spawnWithId(
            World world,
            Vec3 position,
            DeepFreezeContent content,
            int id,
            int iceBalls) {
        EntityType frostbiteType = world.registries().registry(Registries.ENTITY_TYPE)
                .getOrThrow(content.frostbite.location());
        EntityType iceBallType = world.registries().registry(Registries.ENTITY_TYPE)
                .getOrThrow(content.iceBallEntity.location());
        FrostbiteEntity frostbite = new FrostbiteEntity(id, frostbiteType, position, iceBalls);
        configureGoals(frostbite, content, frostbiteType, iceBallType);
        if (!world.addEntity(frostbite)) {
            return Optional.empty();
        }
        return Optional.of(frostbite);
    }

    private static void configureGoals(
            FrostbiteEntity frostbite,
            DeepFreezeContent content,
            EntityType frostbiteType,
            EntityType iceBallType) {
        double speed = frostbiteType.settings().movementSpeed();
        frostbite.goals()
                .add(new TargetGoal(10, TARGET_RANGE, candidate ->
                        candidate.type() != frostbiteType && candidate.type() != iceBallType))
                .add(new RangedAttackGoal(
                        20,
                        MELEE_REACH,
                        TARGET_RANGE,
                        speed,
                        frostbiteType.settings().rangedIntervalTicks(),
                        entity -> entity instanceof FrostbiteEntity frost && frost.hasIceBall(),
                        (world, attacker, target) -> throwIceBall(world, attacker, target, content, iceBallType)))
                .add(new MeleeAttackGoal(
                        30,
                        speed,
                        MELEE_REACH,
                        TARGET_RANGE,
                        MELEE_COOLDOWN_TICKS,
                        (attacker, target) -> {
                            if (!(attacker instanceof FrostbiteEntity frost)) {
                                return false;
                            }
                            double distance = attacker.position().distanceTo(target.position());
                            return distance <= MELEE_REACH || frost.iceBalls() == 0;
                        },
                        (world, attacker, target) -> meleeAttack(world, attacker, target, content)));
    }

    private static void meleeAttack(World world, Entity attacker, Entity target, DeepFreezeContent content) {
        Vec3 knockback = horizontalKnockback(attacker.position(), target.position(), MELEE_KNOCKBACK, KNOCKBACK_VERTICAL);
        DamageResult result = Combat.damage(
                world,
                target,
                DamageSource.fromEntity(DamageKind.MELEE, attacker.id()),
                attacker.type().settings().attackDamage(),
                knockback);
        if (result.damaged() && target.isAlive()) {
            applyFreezing(world, target, MELEE_FREEZE_DURATION_TICKS, content);
        }
    }

    private static void throwIceBall(
            World world,
            Entity attacker,
            Entity target,
            DeepFreezeContent content,
            EntityType iceBallType) {
        if (!(attacker instanceof FrostbiteEntity frost) || !frost.consumeIceBall()) {
            return;
        }
        Vec3 from = attacker.position().add(0.0, attacker.type().settings().height() * 0.75, 0.0);
        Vec3 targetCenter = target.position().add(0.0, target.type().settings().height() * 0.5, 0.0);
        Vec3 velocity = aimVelocity(from, targetCenter);
        Projectiles.spawn(
                world,
                iceBallType,
                from,
                velocity,
                ICE_BALL_PROPERTIES,
                attacker.id(),
                (impactWorld, projectile, hit) -> onIceBallImpact(impactWorld, projectile, hit, content));
    }

    private static void onIceBallImpact(
            World world,
            Projectile projectile,
            ProjectileHit hit,
            DeepFreezeContent content) {
        Entity victim = hit.hitEntity().orElse(null);
        if (victim == null || victim.isDead()) {
            return;
        }
        double speed = projectile.velocity().length();
        Vec3 velocity = projectile.velocity();
        double horizontal = Math.sqrt(velocity.x() * velocity.x() + velocity.z() * velocity.z());
        Vec3 knockback = horizontal > 1.0e-6
                ? new Vec3(
                        velocity.x() / horizontal * ICE_BALL_KNOCKBACK,
                        KNOCKBACK_VERTICAL,
                        velocity.z() / horizontal * ICE_BALL_KNOCKBACK)
                : new Vec3(0.0, KNOCKBACK_VERTICAL, 0.0);
        Combat.damage(
                world,
                victim,
                DamageSource.projectile(projectile.ownerId(), projectile.id()),
                iceBallDamage(speed),
                knockback);
    }

    /** 冰球以 {@code projectileSpeed} 方块每刻移动造成的伤害。 */
    public static double iceBallDamage(double projectileSpeed) {
        if (!Double.isFinite(projectileSpeed) || projectileSpeed < 0.0) {
            throw new IllegalArgumentException("projectileSpeed must be finite and non-negative");
        }
        return ICE_BALL_BASE_DAMAGE + ICE_BALL_VELOCITY_DAMAGE_FACTOR * projectileSpeed;
    }

    /**
     * 对目标应用冻结，除非其实体类型标记为 {@link DeepFreezeContent#TAG_FREEZE_IMMUNE}。
     *
     * @return 应用效果时 true
     */
    public static boolean applyFreezing(
            World world, Entity target, int durationTicks, DeepFreezeContent content) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(content, "content");
        if (!target.isAlive()) {
            return false;
        }
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        RegistryKey<EntityType> typeKey = types.keyOf(target.type()).orElse(null);
        if (typeKey != null
                && world.registries().tags().isTagged(DeepFreezeContent.TAG_FREEZE_IMMUNE, typeKey)) {
            return false;
        }
        MobEffect freezing = world.registries().registry(Registries.MOB_EFFECT)
                .getOrThrow(content.freezing.location());
        return EffectRuntime.apply(world, target, freezing, durationTicks, 0, false, true);
    }

    /** 将冻伤死亡掉落处理订阅到共享事件总线。 */
    static void registerEvents(ModContext context, DeepFreezeContent content) {
        context.events().subscribe(EntityDeathEvent.class, event -> {
            World world = event.world();
            EntityType frostbiteType = world.registries().registry(Registries.ENTITY_TYPE)
                    .getOrThrow(content.frostbite.location());
            if (event.entity().type() != frostbiteType) {
                return;
            }
            long seed = DeterministicRandom.mix(
                    world.seed()
                            ^ ((long) event.entity().id() * 0x9E3779B97F4A7C15L)
                            ^ world.currentTick());
            DeterministicRandom random = new DeterministicRandom(seed);
            int rottenFlesh = random.nextInt(3);
            int iceBalls = random.nextInt(4);
            Registry<Item> items = world.registries().registry(Registries.ITEM);
            if (rottenFlesh > 0) {
                ResourceLocation rottenId = ContentIds.locateItem(world.registries(), "rotten_flesh");
                if (rottenId != null) {
                    event.addDrop(ItemStack.of(items.getOrThrow(rottenId), rottenFlesh));
                }
            }
            if (iceBalls > 0) {
                event.addDrop(ItemStack.of(items.getOrThrow(content.iceBall.location()), iceBalls));
            }
        });
    }

    private static Vec3 horizontalKnockback(Vec3 from, Vec3 to, double horizontalStrength, double vertical) {
        double dx = to.x() - from.x();
        double dz = to.z() - from.z();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0e-6) {
            return new Vec3(0.0, vertical, 0.0);
        }
        return new Vec3(dx / length * horizontalStrength, vertical, dz / length * horizontalStrength);
    }

    /**
     * 计算将冰球放置在 {@code to} 处（经过 {@link #ICE_BALL_SPEED} 处水平距离所需的整数刻后）的发射速度，并准确考虑弹丸阻力和重力。
     */
    static Vec3 aimVelocity(Vec3 from, Vec3 to) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double dz = to.z() - from.z();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        int ticks = Math.max(1, (int) Math.ceil(horizontal / ICE_BALL_SPEED));
        double d = ICE_BALL_DRAG;
        double displacementFactor = d * (1.0 - Math.pow(d, ticks)) / (1.0 - d);
        double gravityFactor = (ticks - displacementFactor) / (1.0 - d);
        double vx = dx / displacementFactor;
        double vz = dz / displacementFactor;
        double vy = (dy + ICE_BALL_GRAVITY * gravityFactor) / displacementFactor;
        return new Vec3(vx, vy, vz);
    }
}
