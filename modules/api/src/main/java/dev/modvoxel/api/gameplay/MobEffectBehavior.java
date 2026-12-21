package dev.modvoxel.api.gameplay;

/**
 * 模组定义的状态效果行为。引擎在刻更新实体时调用这些钩子；冻结、燃烧或再生等效果由模组通过此接口实现，不依赖效果标识上的引擎开关。
 *
 * <p>所有方法都有空的默认值，因此行为只会覆盖它需要的挂钩。</p>
 */
public interface MobEffectBehavior {

    /** 没有任何作用的共享行为。 */
    MobEffectBehavior NONE = new MobEffectBehavior() {
    };

    /**
     * 当新应用效果或增加其放大器时调用。刷新相同或较低放大器的现有实例不会再次调用此挂钩。
     */
    default void onApplied(MobEffectContext context) {
    }

    /**
     * 在效果被删除后调用，要么是因为其持续时间已过期，要么是因为它被显式删除。当实体死亡时不会调用（死亡实体会掉落所有效果状态）。
     */
    default void onRemoved(MobEffectContext context) {
    }

    /**
     * 当效果处于活动状态时，在剩余持续时间递减之前，每世界刻调用一次。{@link MobEffectContext#elapsedTicks()} 是已完成的活动刻的数量，{@link MobEffectContext#remainingTicks()} 包括当前的刻。
     */
    default void onTick(MobEffectContext context) {
    }
}
