package dev.modvoxel.network.client;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 客户端同步的玩家床重生点。
 */
public record RespawnPoint(ResourceLocation dimensionId, double x, double y, double z) {

    public RespawnPoint {
        Objects.requireNonNull(dimensionId, "dimensionId");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Respawn point coordinates must be finite");
        }
    }
}
