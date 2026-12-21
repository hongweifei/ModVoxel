package dev.modvoxel.engine.world;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.engine.math.DeterministicRandom;

/**
 * 确定性的每区块随机方块刻。
 *
 * <p>{@link World} 的引擎内部合作者。每个刻使用世界种子、区块位置、刻和部分索引的稳定组合，为每个部分选择一个单元格，其中至少包含一个可随机勾选的方块。每个部分不执行分配。</p>
 */
final class WorldRandomTicks {

    private final World world;
    private final WorldChunkStore chunkStore;

    WorldRandomTicks(World world, WorldChunkStore chunkStore) {
        this.world = world;
        this.chunkStore = chunkStore;
    }

    void tick(long tick, WorldEventDispatch dispatch) {
        int samples = world.gameRules().getInt("randomTickSpeed");
        if (samples <= 0 || !dispatch.hasRandomTickListeners() || chunkStore.isEmpty()) {
            return;
        }
        long seed = world.seed();
        int minYValue = world.minY();
        for (ChunkHolder holder : chunkStore.chunkHoldersSnapshot()) {
            if (!holder.generated) {
                continue;
            }
            ChunkColumn chunk = holder.column;
            int chunkX = chunk.chunkX();
            int chunkZ = chunk.chunkZ();
            int originX = chunkX << 4;
            int originZ = chunkZ << 4;
            long chunkMix = seed ^ ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
            for (int sectionIndex = 0; sectionIndex < chunk.sectionCount(); sectionIndex++) {
                ChunkSection section = chunk.section(sectionIndex);
                if (section.randomTickableCount() == 0) {
                    continue;
                }
                for (int sample = 0; sample < samples; sample++) {
                    long mixed = DeterministicRandom.mix(
                            chunkMix
                                    ^ tick * 0x9E3779B97F4A7C15L
                                    ^ ((long) sectionIndex * 0xC2B2AE3D27D4EB4FL)
                                    ^ ((long) sample * 0xD6E8FEB86659FD93L));
                    int cell = (int) ((mixed >>> 32) & 4095L);
                    int localX = cell & 15;
                    int localZ = (cell >> 4) & 15;
                    int localY = sectionIndex * 16 + ((cell >> 8) & 15);
                    BlockState state = section.getUnchecked(localX, localY & 15, localZ);
                    if (!state.block().settings().randomTickable()) {
                        continue;
                    }
                    dispatch.postRandomTick(
                            originX + localX, minYValue + localY, originZ + localZ, state, tick);
                }
            }
        }
    }
}
