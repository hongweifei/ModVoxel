package dev.modvoxel.engine.worldgen;

import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

/**
 * 填充新分配的 {@link ChunkColumn} 的策略。
 */
@FunctionalInterface
public interface WorldGenerationPipeline {

    /**
     * 生成区块的初始内容。当世界创建列时调用一次。
     */
    void generate(World world, ChunkColumn chunk);
}
