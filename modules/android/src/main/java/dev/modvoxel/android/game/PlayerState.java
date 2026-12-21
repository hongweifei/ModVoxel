package dev.modvoxel.android.game;

import dev.modvoxel.client.player.PlayerBody;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.engine.entity.Entity;

/**
 * Android 客户端玩家状态：脚部位置、方向、热选槽位、飞行、时间、生存/重生字段。
 * 规范构造器验证所有生存范围为有限值并限制方向与热栏索引。
 */
public record PlayerState(
        double x,
        double y,
        double z,
        float yawDegrees,
        float pitchDegrees,
        int selectedSlot,
        boolean flying,
        float timeOfDay,
        double health,
        int foodLevel,
        float saturation,
        float exhaustion,
        int airSupply,
        boolean dead,
        boolean hasRespawnPoint,
        double respawnX,
        double respawnY,
        double respawnZ) {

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
        if (!Double.isFinite(health) || health < 0.0 || health > 20.0) {
            throw new IllegalArgumentException("Health must be finite and in [0, 20]: " + health);
        }
        if (foodLevel < 0 || foodLevel > Entity.MAX_FOOD_LEVEL) {
            throw new IllegalArgumentException(
                    "Food level must be in [0, " + Entity.MAX_FOOD_LEVEL + "]: " + foodLevel);
        }
        if (!Float.isFinite(saturation) || saturation < 0.0f || saturation > Entity.MAX_SATURATION) {
            throw new IllegalArgumentException(
                    "Saturation must be finite and in [0, " + Entity.MAX_SATURATION + "]: " + saturation);
        }
        if (!Float.isFinite(exhaustion) || exhaustion < 0.0f) {
            throw new IllegalArgumentException("Exhaustion must be finite and non-negative: " + exhaustion);
        }
        if (airSupply < 0 || airSupply > Entity.MAX_AIR_SUPPLY) {
            throw new IllegalArgumentException(
                    "Air supply must be in [0, " + Entity.MAX_AIR_SUPPLY + "]: " + airSupply);
        }
        if (dead && health != 0.0) {
            throw new IllegalArgumentException("Dead players must have zero health");
        }
        if (!dead && health == 0.0) {
            throw new IllegalArgumentException("Health 0 requires dead=true");
        }
        if (hasRespawnPoint) {
            if (!Double.isFinite(respawnX) || !Double.isFinite(respawnY) || !Double.isFinite(respawnZ)) {
                throw new IllegalArgumentException("Respawn point must be finite");
            }
        }
    }
}
