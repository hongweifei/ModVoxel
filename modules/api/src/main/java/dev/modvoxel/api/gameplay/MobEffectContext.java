package dev.modvoxel.api.gameplay;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.TagKey;

/**
 * 引擎提供的一种活动状态对一个实体效果的视图。效果行为从 {@link MobEffectBehavior} 回调接收此上下文，并可能损坏实体、更改其速度或通过它切换命名空间视觉标志。
 *
 * <p>上下文仅在收到它们的回调期间有效。</p>
 */
public interface MobEffectContext {

    /** 当前逻辑世界刻。 */
    long currentTick();

    /** 受影响的 ID 实体。 */
    int entityId();

    /** 受影响的实体的当前位置（底部中心）。 */
    Vec3 position();

    /** 受影响的当前速度实体。 */
    Vec3 velocity();

    /** 替换受影响的实体的速度。 */
    void setVelocity(Vec3 velocity);

    /** 将 {@code delta} 添加到受影响的实体的速度，例如击退脉冲。 */
    void applyKnockback(Vec3 delta);

    /** 效果放大器，I 级为零。 */
    int amplifier();

    /** 剩余效果持续时间为刻，效果激活期间至少为 1。 */
    int remainingTicks();

    /** 自首次应用（或升级）此效果实例以来已过去刻。 */
    int elapsedTicks();

    /** 受影响的实体是否还活着。 */
    boolean isAlive();

    /** 受影响实体的当前生命值；自定义上下文可返回 0 表示未知。 */
    default double health() {
        return 0.0;
    }

    /** 治疗受影响的实体；默认不执行任何操作。 */
    default void heal(double amount) {
    }

    /**
     * 通过正常战斗管线对受影响的实体造成伤害。伤害源应使用效果自身的 {@link DamageKind}（例如 {@link DamageKind#FREEZE}）。
     */
    void damage(double amount, DamageSource source);

    /** 切换受影响的实体上的命名空间视觉标志。 */
    void setVisualFlag(ResourceLocation flag, boolean active);

    /** 返回当前是否在受影响的实体上设置了命名空间视觉标志。 */
    boolean hasVisualFlag(ResourceLocation flag);

    /** 返回受影响的实体的注册类型是否属于给定的实体类型标签。 */
    boolean isEntityTypeTagged(TagKey<EntityType> tag);
}
