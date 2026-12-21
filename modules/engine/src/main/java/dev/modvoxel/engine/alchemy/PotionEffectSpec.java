package dev.modvoxel.engine.alchemy;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/** 单个药水效果条目：效果注册 id、持续刻数与放大器。 */
public record PotionEffectSpec(ResourceLocation effectId, int durationTicks, int amplifier) {
    public PotionEffectSpec {
        Objects.requireNonNull(effectId, "effectId");
        if (durationTicks < 1 || durationTicks > 1_000_000) {
            throw new IllegalArgumentException("Potion effect duration outside [1, 1000000]");
        }
        if (amplifier < 0 || amplifier > 255) {
            throw new IllegalArgumentException("Potion effect amplifier outside [0, 255]");
        }
    }
}
