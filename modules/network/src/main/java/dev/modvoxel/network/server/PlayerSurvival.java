package dev.modvoxel.network.server;

import dev.modvoxel.network.protocol.Protocol;

/**
 * 服务端玩家的不可变生存快照。
 *
 * <p>健康值为半心点（0..20），食物 0..20，饱和度 0..20，疲惫有限非负，空气供应 0..300 刻。死亡玩家的生命值为 0 且 {@code dead=true}。</p>
 */
public record PlayerSurvival(
        double health,
        int food,
        float saturation,
        float exhaustion,
        int airSupply,
        boolean dead) {

    public PlayerSurvival {
        if (!Double.isFinite(health) || health < 0.0 || health > Protocol.MAX_HEALTH) {
            throw new IllegalArgumentException("health must be finite and in [0, 20]: " + health);
        }
        if (food < 0 || food > Protocol.MAX_FOOD) {
            throw new IllegalArgumentException("food must be in [0, 20]: " + food);
        }
        if (!Float.isFinite(saturation) || saturation < 0.0f || saturation > Protocol.MAX_SATURATION) {
            throw new IllegalArgumentException("saturation must be finite and in [0, 20]: " + saturation);
        }
        if (!Float.isFinite(exhaustion) || exhaustion < 0.0f) {
            throw new IllegalArgumentException("exhaustion must be finite and non-negative: " + exhaustion);
        }
        if (airSupply < 0 || airSupply > Protocol.MAX_AIR_SUPPLY) {
            throw new IllegalArgumentException("airSupply must be in [0, 300]: " + airSupply);
        }
        if (dead != (health == 0.0)) {
            throw new IllegalArgumentException(
                    "dead must be true exactly when health is 0 (health=" + health + ", dead=" + dead + ")");
        }
    }

    public static PlayerSurvival defaultState() {
        return new PlayerSurvival(Protocol.MAX_HEALTH, Protocol.MAX_FOOD, 5.0f, 0.0f,
                Protocol.MAX_AIR_SUPPLY, false);
    }

}
