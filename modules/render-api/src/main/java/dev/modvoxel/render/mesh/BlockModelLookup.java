package dev.modvoxel.render.mesh;

import java.util.Optional;

/**
 * 解析本地区块单元的方块模型。空意味着单元不发射任何几何体（例如空气或不可见的方块）。
 */
@FunctionalInterface
public interface BlockModelLookup {

    Optional<BlockRenderModel> modelAt(int localX, int localY, int localZ);
}
