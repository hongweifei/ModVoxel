package dev.modvoxel.engine.world;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 不可变的世界配置：其设置定义垂直边界和结构方块以及确定性种子的维度。
 *
 * @param dimensionId 模组注册维度的注册表 id
 * @param seed 世界生成的种子和确定性游戏决策
 */
public record WorldSettings(ResourceLocation dimensionId, long seed) {

    public WorldSettings {
        Objects.requireNonNull(dimensionId, "dimensionId");
    }
}
