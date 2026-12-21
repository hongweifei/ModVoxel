package dev.modvoxel.client.target;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;

import java.util.Objects;

/**
 * 确定性方块突破性进度跟踪器。只有当方块位置和状态保持目标不变时，进展才会累积；改变目标、释放按钮或重置都会清除进度。每个目标都会报告一次完成情况，因此调用者可以恰好调用 {@code BlockActions.breakBlock} 一次。
 */
public final class BlockBreakProgress {

    /** 将突破进度推进 1 帧的结果。 */
    public enum Status {
        /** 没有目标、不可破坏的目标或已完成的目标等待重置。 */
        IDLE,
        /** 进展不断积累，但方块尚未突破。 */
        PROGRESSING,
        /** 方块达到了本次通话的休息时间；只打破一次。 */
        COMPLETED
    }

    private BlockPos targetPosition;
    private BlockState targetState;
    private float elapsedSeconds;
    private float durationSeconds;
    private boolean completed;

    /**
     * 推进 {@code target} 的进度。通过 null 或不可打破的目标会重置进度。
     *
     * @param deltaSeconds 经过帧时间，有限且非负
     * @param target 当前光线投射目标，或者当没有任何目标时为 null
     * @param heldStack 当前持有的工具/空堆栈
     */
    public Status update(float deltaSeconds, Targeting.RayHit target, ItemStack heldStack) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds < 0.0f) {
            throw new IllegalArgumentException(
                    "deltaSeconds must be finite and non-negative, got " + deltaSeconds);
        }
        Objects.requireNonNull(heldStack, "heldStack");
        if (target == null || !target.state().block().settings().breakable()) {
            reset();
            return Status.IDLE;
        }
        boolean sameTarget = targetPosition != null
                && targetPosition.equals(target.block())
                && targetState.equals(target.state());
        if (!sameTarget) {
            targetPosition = target.block();
            targetState = target.state();
            elapsedSeconds = 0.0f;
            durationSeconds = Targeting.breakDurationSeconds(target.state(), heldStack);
            completed = false;
        } else {
            durationSeconds = Targeting.breakDurationSeconds(target.state(), heldStack);
        }
        if (!Float.isFinite(durationSeconds) || durationSeconds <= 0.0f) {
            reset();
            return Status.IDLE;
        }
        if (completed) {
            return Status.IDLE;
        }
        elapsedSeconds = Math.min(durationSeconds, elapsedSeconds + deltaSeconds);
        if (elapsedSeconds >= durationSeconds) {
            completed = true;
            return Status.COMPLETED;
        }
        return Status.PROGRESSING;
    }

    /** 明确目标和进度。 */
    public void reset() {
        targetPosition = null;
        targetState = null;
        elapsedSeconds = 0.0f;
        durationSeconds = 0.0f;
        completed = false;
    }

    /** 当目标处于活动状态且尚未完成时为真。 */
    public boolean isBreaking() {
        return targetPosition != null && !completed;
    }

    /** 完成后为真，直到 {@link #reset()} 或提供不同的目标。 */
    public boolean isCompleted() {
        return completed;
    }

    public BlockPos targetPosition() {
        return targetPosition;
    }

    public BlockState targetState() {
        return targetState;
    }

    public float durationSeconds() {
        return durationSeconds;
    }

    public float progress() {
        if (durationSeconds <= 0.0f) {
            return completed ? 1.0f : 0.0f;
        }
        return Math.max(0.0f, Math.min(1.0f, elapsedSeconds / durationSeconds));
    }

    /** {@code [0, 3]} 中的裂纹叠加阶段：0 表示没有进度，1..3 表示进度增加。 */
    public int crackStage() {
        float progress = progress();
        if (progress <= 0.0f) {
            return 0;
        }
        if (progress < 0.34f) {
            return 1;
        }
        if (progress < 0.67f) {
            return 2;
        }
        return 3;
    }
}
