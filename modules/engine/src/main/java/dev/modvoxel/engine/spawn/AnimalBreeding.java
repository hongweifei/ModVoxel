package dev.modvoxel.engine.spawn;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 通用动物幼体与繁殖基础助手：使用实体持久化数据键 {@code baby}、{@code growth_ticks} 与
 * {@code breed_cooldown}。繁殖要求同类型、存活、成年、冷却结束且距离不超过 4 格，并在两者中点生成幼体。
 */
public final class AnimalBreeding {

    public static final String KEY_BABY = "baby";
    public static final String KEY_GROWTH_TICKS = "growth_ticks";
    public static final String KEY_BREED_COOLDOWN = "breed_cooldown";
    public static final int DEFAULT_GROWTH_TICKS = 24_000;
    public static final int BREED_COOLDOWN_TICKS = 600;
    private static final ResourceLocation BABY_FLAG =
            ResourceLocation.of("modvoxel.base", "baby");

    private AnimalBreeding() {
    }

    public static boolean isBaby(Entity entity) {
        Objects.requireNonNull(entity, "entity");
        return entity.getBoolean(KEY_BABY, false);
    }

    /** 将实体标记为幼体并设置剩余生长刻；同时设置 {@code baby} 视觉标志。 */
    public static void makeBaby(Entity entity, int growthTicks) {
        Objects.requireNonNull(entity, "entity");
        if (growthTicks < 1) {
            throw new IllegalArgumentException("growthTicks must be positive");
        }
        entity.putBoolean(KEY_BABY, true);
        entity.putInt(KEY_GROWTH_TICKS, growthTicks);
        entity.setVisualFlag(BABY_FLAG, true);
        entity.setHealth(Math.max(1.0, entity.maxHealth() * 0.5));
    }

    /** 在父本中点生成同类型幼体，并为双亲设置繁殖冷却。 */
    public static Optional<Entity> breed(
            World world, Entity parentA, Entity parentB, int growthTicks) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(parentA, "parentA");
        Objects.requireNonNull(parentB, "parentB");
        if (growthTicks < 1) {
            throw new IllegalArgumentException("growthTicks must be positive");
        }
        if (parentA == parentB || parentA.type() != parentB.type()
                || !parentA.isAlive() || !parentB.isAlive()
                || isBaby(parentA) || isBaby(parentB)) {
            return Optional.empty();
        }
        double distance = parentA.position().distanceTo(parentB.position());
        if (!(distance <= 4.0)) {
            return Optional.empty();
        }
        long cooldownA = parentA.getLong(KEY_BREED_COOLDOWN, 0L);
        long cooldownB = parentB.getLong(KEY_BREED_COOLDOWN, 0L);
        if (cooldownA > world.currentTick() || cooldownB > world.currentTick()) {
            return Optional.empty();
        }
        EntityType type = parentA.type();
        var midpoint = parentA.position().add(parentB.position()).scale(0.5);
        Optional<Entity> baby = world.spawnEntity(type, midpoint);
        if (baby.isEmpty()) {
            return Optional.empty();
        }
        makeBaby(baby.get(), growthTicks);
        parentA.putLong(KEY_BREED_COOLDOWN, world.currentTick() + BREED_COOLDOWN_TICKS);
        parentB.putLong(KEY_BREED_COOLDOWN, world.currentTick() + BREED_COOLDOWN_TICKS);
        return baby;
    }

    /** 推进世界中所有幼体的生长计时；归零时恢复成年。 */
    public static void tick(World world) {
        Objects.requireNonNull(world, "world");
        for (Entity entity : world.entities()) {
            if (!isBaby(entity)) {
                continue;
            }
            int remaining = entity.getInt(KEY_GROWTH_TICKS, 0) - 1;
            if (remaining <= 0) {
                entity.putBoolean(KEY_BABY, false);
                entity.putInt(KEY_GROWTH_TICKS, 0);
                entity.setVisualFlag(BABY_FLAG, false);
            } else {
                entity.putInt(KEY_GROWTH_TICKS, remaining);
            }
        }
    }
}
