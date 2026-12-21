package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 线路上使用的注册表独立方块状态参考：方块 id 加上其变体索引。
 */
public record WireBlockState(ResourceLocation block, int variant) {

    public WireBlockState {
        Objects.requireNonNull(block, "block");
        if (variant < 0) {
            throw new IllegalArgumentException("Block variant must not be negative: " + variant);
        }
    }
}
