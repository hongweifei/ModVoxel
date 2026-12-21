package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.gameplay.MobEffectBehavior;

import java.util.Objects;

/**
 * 一种状态对一个实体的影响是不可变的运行时状态。
 *
 * @param effect 注册效应定义
 * @param durationTicks 剩余持续时间刻，活动时至少 1
 * @param elapsedTicks 自应用（或升级）实例以来已完成活动刻
 * @param amplifier 效果放大器，I 级为零，最多 {@code effect.settings().maxAmplifier()}
 * @param ambient 效果是否来自环境源
 * @param showParticles 该效果是否应该发射可见粒子
 */
public record MobEffectInstance(
        MobEffect effect,
        int durationTicks,
        int elapsedTicks,
        int amplifier,
        boolean ambient,
        boolean showParticles) {

    public MobEffectInstance {
        Objects.requireNonNull(effect, "effect");
        if (durationTicks < 1) {
            throw new IllegalArgumentException("Effect duration must be at least 1 tick, got " + durationTicks);
        }
        if (elapsedTicks < 0) {
            throw new IllegalArgumentException("Effect elapsed ticks must be non-negative, got " + elapsedTicks);
        }
        int maxAmplifier = effect.settings().maxAmplifier();
        if (amplifier < 0 || amplifier > maxAmplifier) {
            throw new IllegalArgumentException(
                    "Effect amplifier " + amplifier + " outside [0, " + maxAmplifier + "]");
        }
    }

    public MobEffectBehavior behavior() {
        return effect.behavior();
    }

    public MobEffectInstance withDuration(int newDurationTicks) {
        return new MobEffectInstance(effect, newDurationTicks, elapsedTicks, amplifier, ambient, showParticles);
    }

    public MobEffectInstance withElapsed(int newElapsedTicks) {
        return new MobEffectInstance(effect, durationTicks, newElapsedTicks, amplifier, ambient, showParticles);
    }

    public MobEffectInstance withAmplifier(int newAmplifier) {
        return new MobEffectInstance(effect, durationTicks, elapsedTicks, newAmplifier, ambient, showParticles);
    }

    public MobEffectInstance withFlags(boolean newAmbient, boolean newShowParticles) {
        return new MobEffectInstance(effect, durationTicks, elapsedTicks, amplifier, newAmbient, newShowParticles);
    }
}
