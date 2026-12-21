package dev.modvoxel.android.input;

/**
 * 玩家和循环消耗的每个帧输入快照是不可变的。外观增量是应用于当前姿势的绝对变化；Break/place/cycle/fly/selected-槽位是已经从底层指针状态消耗掉的一次性边缘。
 *
 * @param forward 沿视线方向 {@code [-1, 1]} 的移动（正为向前）
 * @param strafe 在 {@code [-1, 1]} 中向视图方向右侧移动
 * @param lookYawDegrees 偏航度数变化
 * @param lookPitchDegrees 以度为单位的音调变化
 * @param upHeld 垂直向上/跳跃按钮保持
 * @param downHeld 垂直向下/潜行按钮举行
 * @param breakPressed 自上一个快照以来排队的中断边缘
 * @param placePressed 将边缘从上一个快照开始排队
 * @param selectedSlot 自上一个快照或 {@code -1} 之后点击了快捷栏槽位
 * @param cycleHotbar 自上一个快照开始排队的 hotbar-cycle 边缘
 * @param flyToggled 通过 FLY 按钮或双击 UP 排队的飞行切换边缘
 */
public record TouchSnapshot(
        float forward,
        float strafe,
        float lookYawDegrees,
        float lookPitchDegrees,
        boolean upHeld,
        boolean downHeld,
        boolean breakPressed,
        boolean placePressed,
        int selectedSlot,
        boolean cycleHotbar,
        boolean flyToggled) {

    /** 中性快照，无保持输入且无待处理边沿。 */
    public static final TouchSnapshot EMPTY = new TouchSnapshot(
            0.0f, 0.0f, 0.0f, 0.0f, false, false, false, false, -1, false, false);

    public TouchSnapshot {
        if (!Float.isFinite(forward) || !Float.isFinite(strafe)) {
            throw new IllegalArgumentException("Movement input must be finite");
        }
        if (!Float.isFinite(lookYawDegrees) || !Float.isFinite(lookPitchDegrees)) {
            throw new IllegalArgumentException("Look deltas must be finite");
        }
        if (selectedSlot < -1 || selectedSlot > 8) {
            throw new IllegalArgumentException("selectedSlot must be -1 or in [0, 8], got " + selectedSlot);
        }
    }
}
