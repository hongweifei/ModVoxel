package dev.modvoxel.render.mesh;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 后端-由渲染器的模型查找提供的一个方块状态的中性外观。
 *
 * @param modelId 生成此外观的模型的资源 ID
 * @param faceSprites 由 {@link dev.modvoxel.api.math.Direction#ordinal()} 索引的六个精灵 ID：
 * DOWN，UP，NORTH，SOUTH，WEST，EAST
 * @param translucent true 用于 alpha 混合几何体
 * @param occludesNeighbors true 当不透明的完整面隐藏相邻的方块面时
 */
public record BlockRenderModel(
        ResourceLocation modelId,
        List<ResourceLocation> faceSprites,
        boolean translucent,
        boolean occludesNeighbors) {

    public BlockRenderModel {
        Objects.requireNonNull(modelId, "modelId");
        Objects.requireNonNull(faceSprites, "faceSprites");
        if (faceSprites.size() != 6) {
            throw new IllegalArgumentException("BlockRenderModel requires exactly 6 face sprites, got " + faceSprites.size());
        }
        List<ResourceLocation> copy = new ArrayList<>(6);
        for (ResourceLocation sprite : faceSprites) {
            if (sprite == null) {
                throw new IllegalArgumentException("faceSprites must not contain null");
            }
            copy.add(sprite);
        }
        faceSprites = List.copyOf(copy);
    }
}
