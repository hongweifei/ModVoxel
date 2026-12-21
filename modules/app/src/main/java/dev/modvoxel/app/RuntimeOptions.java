package dev.modvoxel.app;

import dev.modvoxel.api.ResourceLocation;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * 打开无头 {@link GameRuntime} 的选项。
 *
 * @param modsDirectory 扫描目录中的模组 jar 并爆炸模组
 * @param seed 世界生成种子
 * @param dimensionId 显式维度 ID；当为空且仅注册一维时
 * 被自动选择
 */
public record RuntimeOptions(Path modsDirectory, long seed, Optional<ResourceLocation> dimensionId) {

    public RuntimeOptions {
        Objects.requireNonNull(modsDirectory, "modsDirectory");
        modsDirectory = modsDirectory.toAbsolutePath().normalize();
        Objects.requireNonNull(dimensionId, "dimensionId");
    }

    public static RuntimeOptions of(Path modsDirectory, long seed) {
        return new RuntimeOptions(modsDirectory, seed, Optional.empty());
    }

    public RuntimeOptions withDimension(ResourceLocation dimensionId) {
        return new RuntimeOptions(modsDirectory, seed, Optional.of(Objects.requireNonNull(dimensionId, "dimensionId")));
    }

    public RuntimeOptions withSeed(long newSeed) {
        return new RuntimeOptions(modsDirectory, newSeed, dimensionId);
    }
}
