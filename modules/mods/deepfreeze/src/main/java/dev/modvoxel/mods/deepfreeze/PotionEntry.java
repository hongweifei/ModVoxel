package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/** 冰冻药水数据条目（效果、持续时间与等级），供酿造/数据消费者使用。 */
public record PotionEntry(ResourceLocation effect, int durationTicks, int amplifier) {
    public PotionEntry {
        Objects.requireNonNull(effect, "effect");
        if (durationTicks < 1 || durationTicks > 72_000) {
            throw new IllegalArgumentException("Potion durationTicks must be in [1, 72000]");
        }
        if (amplifier < 0 || amplifier > 255) {
            throw new IllegalArgumentException("Potion amplifier must be in [0, 255]");
        }
    }
}
