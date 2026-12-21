package dev.modvoxel.render;

import java.util.Objects;

/**
 * 初始化设备报告的功能。
 */
public record RenderCapabilities(
        BackendKind backendKind,
        String adapterName,
        int maxTextureSize,
        int maxFramesInFlight,
        boolean supportsCompute,
        boolean supportsWireframe) {

    public RenderCapabilities {
        Objects.requireNonNull(backendKind, "backendKind");
        Objects.requireNonNull(adapterName, "adapterName");
        if (adapterName.isBlank()) {
            throw new IllegalArgumentException("adapterName must not be blank");
        }
        if (maxTextureSize < 256) {
            throw new IllegalArgumentException("maxTextureSize must be at least 256");
        }
        if (maxFramesInFlight < 1) {
            throw new IllegalArgumentException("maxFramesInFlight must be positive");
        }
    }
}
