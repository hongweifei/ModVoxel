package dev.modvoxel.engine.ai;

/**
 * 由 {@link GoalScheduler} 执行一个 AI 目标。不可变的配置存在于目标中；可变的每次激活状态在 {@link #start(AiContext)} 和 {@link #stop(AiContext)} 中重置。
 */
public interface Goal {

    /** 当较低优先级的活动目标可以开始时，较高优先级会中断它们。 */
    default int priority() {
        return 0;
    }

    /** 当此目标想要激活时返回 true。 */
    default boolean canStart(AiContext context) {
        return false;
    }

    /** 当目标变为活动状态时调用一次。 */
    default void start(AiContext context) {
    }

    /** 在第一个之后调用每个活动刻；返回 false 会停用目标。 */
    default boolean shouldContinue(AiContext context) {
        return true;
    }

    /** 当目标处于活动状态时，每刻调用一次，包括激活刻。 */
    default void tick(AiContext context) {
    }

    /** 当目标停用时调用一次，无论目标已完成、被中断还是被删除。 */
    default void stop(AiContext context) {
    }
}
