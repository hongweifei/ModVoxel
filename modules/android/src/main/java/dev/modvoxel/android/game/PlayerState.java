package dev.modvoxel.android.game;

import dev.modvoxel.client.player.PlayerBody;
import dev.modvoxel.client.scene.SceneState;

/**
 * 保留的 Android 客户端播放器状态与 MVXW 世界保存互补：脚部位置、方向、选定的热键槽位、飞行模式和标准化时间。规范构造函数验证有限性并限制方向、热键槽位和时间范围。
 */
public record PlayerState(
        double x,
        double y,
        double z,
        float yawDegrees,
        float pitchDegrees,
        int selectedSlot,
        boolean flying,
        float timeOfDay) {

    public PlayerState {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Player feet position must be finite");
        }
        if (!Float.isFinite(yawDegrees)) {
            throw new IllegalArgumentException("Player yaw must be finite");
        }
        if (!Float.isFinite(pitchDegrees)) {
            throw new IllegalArgumentException("Player pitch must be finite");
        }
        if (!Float.isFinite(timeOfDay)) {
            throw new IllegalArgumentException("Time of day must be finite");
        }
        pitchDegrees = Math.max(-PlayerBody.MAX_PITCH_DEGREES,
                Math.min(PlayerBody.MAX_PITCH_DEGREES, pitchDegrees));
        selectedSlot = Math.max(0, Math.min(SceneState.HOTBAR_SLOTS - 1, selectedSlot));
        timeOfDay = timeOfDay - (float) Math.floor(timeOfDay);
    }
}
