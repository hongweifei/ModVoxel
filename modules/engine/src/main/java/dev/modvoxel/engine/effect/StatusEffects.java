package dev.modvoxel.engine.effect;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.MobEffectInstance;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/** 状态效果对战斗与移动的数值查询辅助；效果由内容注册表路径标识。 */
public final class StatusEffects {

    private StatusEffects() {
    }

    /** 返回实体身上指定路径效果的有效等级（放大器 + 1），不存在时返回 0。 */
    public static int level(World world, Entity entity, String effectPath) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(effectPath, "effectPath");
        Registry<MobEffect> effects = world.registries().registry(Registries.MOB_EFFECT);
        int best = 0;
        for (MobEffectInstance instance : entity.effects()) {
            ResourceLocation location = effects.keyOf(instance.effect())
                    .map(key -> key.location())
                    .orElse(null);
            if (location != null && location.path().equals(effectPath)) {
                best = Math.max(best, instance.amplifier() + 1);
            }
        }
        return best;
    }

    public static boolean has(World world, Entity entity, String effectPath) {
        return level(world, entity, effectPath) > 0;
    }

    /** 力量/虚弱提供的额外基础伤害（可为负数）。 */
    public static double attackBonus(World world, Entity entity) {
        int strength = level(world, entity, "strength");
        int weakness = level(world, entity, "weakness");
        return strength * 3.0 - weakness * 4.0;
    }

    /** 抗性提升的减伤倍率，范围 [0.2, 1.0]。 */
    public static double resistanceMultiplier(World world, Entity entity) {
        int resistance = level(world, entity, "resistance");
        if (resistance <= 0) {
            return 1.0;
        }
        return Math.max(0.2, 1.0 - 0.2 * resistance);
    }

    /** 速度/缓慢的移动倍率（仅作为内容行为查询辅助）。 */
    public static double movementMultiplier(World world, Entity entity) {
        int speed = level(world, entity, "speed");
        int slowness = level(world, entity, "slowness");
        return Math.max(0.0, 1.0 + 0.2 * speed - 0.15 * slowness);
    }

    public static boolean fireResistant(World world, Entity entity) {
        return has(world, entity, "fire_resistance");
    }

    public static boolean waterBreathing(World world, Entity entity) {
        return has(world, entity, "water_breathing");
    }

    public static boolean nightVision(World world, Entity entity) {
        return has(world, entity, "night_vision");
    }

    public static boolean invisible(World world, Entity entity) {
        return has(world, entity, "invisibility");
    }
}
