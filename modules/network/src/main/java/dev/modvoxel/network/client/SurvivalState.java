package dev.modvoxel.network.client;

import dev.modvoxel.network.protocol.Protocol;

/**
 * 本地或远程玩家的不可变生存快照。
 */
public record SurvivalState(
        double health,
        int food,
        float saturation,
        float exhaustion,
        int airSupply,
        boolean dead) {

    public SurvivalState {
        if (!Double.isFinite(health) || health < 0.0 || health > Protocol.MAX_HEALTH) {
            throw new IllegalArgumentException("Invalid health: " + health);
        }
        if (food < 0 || food > Protocol.MAX_FOOD) {
            throw new IllegalArgumentException("Invalid food: " + food);
        }
        if (!Float.isFinite(saturation) || saturation < 0.0f || saturation > Protocol.MAX_SATURATION) {
            throw new IllegalArgumentException("Invalid saturation: " + saturation);
        }
        if (!Float.isFinite(exhaustion) || exhaustion < 0.0f) {
            throw new IllegalArgumentException("Invalid exhaustion: " + exhaustion);
        }
        if (airSupply < 0 || airSupply > Protocol.MAX_AIR_SUPPLY) {
            throw new IllegalArgumentException("Invalid air supply: " + airSupply);
        }
    }
}
