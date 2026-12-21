package dev.modvoxel.engine.worldgen;

import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

/**
 * 输入传递到每个世界生成阶段。上下文仅在世界线程上一代区块的持续时间内有效。
 */
public record WorldGenContext(World world, ChunkColumn chunk) {

    public long seed() {
        return world.settings().seed();
    }
}
