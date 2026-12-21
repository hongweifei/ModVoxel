package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 在线或已保存玩家的床重生点。
 */
public record PlayerRespawnPoint(ResourceLocation dimensionId, double x, double y, double z) {

    public PlayerRespawnPoint {
        Objects.requireNonNull(dimensionId, "dimensionId");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Respawn point coordinates must be finite");
        }
    }
}
