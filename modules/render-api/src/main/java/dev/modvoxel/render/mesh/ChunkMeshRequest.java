package dev.modvoxel.render.mesh;

import dev.modvoxel.api.math.BlockPos;

import java.util.Objects;

/**
 * 区块网格建筑物的输入：方块模型的局部网格加上网格的世界空间原点。查找坐标在 {@code [0, sizeX/Y/Z)} 范围内从零开始。
 */
public record ChunkMeshRequest(
        BlockPos origin,
        int sizeX,
        int sizeY,
        int sizeZ,
        BlockModelLookup lookup) {

    public static final int MAX_SIZE = 32;

    public ChunkMeshRequest {
        Objects.requireNonNull(origin, "origin");
        if (sizeX < 1 || sizeX > MAX_SIZE || sizeY < 1 || sizeY > MAX_SIZE || sizeZ < 1 || sizeZ > MAX_SIZE) {
            throw new IllegalArgumentException("Chunk mesh dimensions must each be in [1, " + MAX_SIZE + "]");
        }
        Objects.requireNonNull(lookup, "lookup");
    }
}
