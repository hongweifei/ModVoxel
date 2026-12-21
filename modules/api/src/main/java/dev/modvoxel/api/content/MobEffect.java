package dev.modvoxel.api.content;

import dev.modvoxel.api.gameplay.MobEffectBehavior;

import java.util.Objects;

/**
 * 不可变状态效果内容对象。
 *
 * <p>游戏行为由模组到 {@link MobEffectBehavior} 提供；引擎核心只知道如何刻影响实例并调度钩子。单参数构造函数使用 {@link MobEffectBehavior#NONE} 创建效果。</p>
 */
public final class MobEffect {

    private final MobEffectSettings settings;
    private final MobEffectBehavior behavior;

    public MobEffect(MobEffectSettings settings) {
        this(settings, MobEffectBehavior.NONE);
    }

    public MobEffect(MobEffectSettings settings, MobEffectBehavior behavior) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.behavior = Objects.requireNonNull(behavior, "behavior");
    }

    public MobEffectSettings settings() {
        return settings;
    }

    public MobEffectBehavior behavior() {
        return behavior;
    }
}
