package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.world.ChunkColumn;

/**
 * 基础地形阶段（阶数 0）。使用维度的基数方块填充从维度的最小 Y 到确定性噪声高度的每一列，然后在配置时使用维度的流体方块将单元格填充到海平面。
 */
public final class TerrainStage implements WorldGenStage {

    private static final ThreadLocal<int[]> TOP_LOCAL_SCRATCH =
            ThreadLocal.withInitial(() -> new int[256]);

    @Override
    public String name() {
        return "terrain";
    }

    @Override
    public int order() {
        return 0;
    }

    @Override
    public void generate(WorldGenContext context) {
        DimensionTerrainGenerator dedicated = DimensionTerrainGenerator.find(context.world()).orElse(null);
        if (dedicated != null) {
            dedicated.generateTerrain(context);
            return;
        }
        ChunkColumn chunk = context.chunk();
        DimensionSettings dimension = context.world().dimension().settings();
        Registry<Block> blocks = context.world().registries().registry(Registries.BLOCK);
        BlockState base = blocks.getOrThrow(dimension.baseBlock()).defaultState();
        BlockState empty = blocks.getOrThrow(dimension.emptyBlock()).defaultState();
        BlockState fluid = dimension.fluidBlock() == null
                ? null
                : blocks.getOrThrow(dimension.fluidBlock()).defaultState();

        chunk.fill(empty);
        TerrainShape shape = TerrainShape.forWorld(context.world());
        int minimumY = dimension.minY();
        int seaLocal = dimension.seaLevel() - minimumY;
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;
        int[] topLocals = TOP_LOCAL_SCRATCH.get();
        int minTopLocal = Integer.MAX_VALUE;
        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int topLocal = shape.surfaceY(worldX, originZ + localZ) - minimumY;
                topLocals[(localX << 4) | localZ] = topLocal;
                if (topLocal < minTopLocal) {
                    minTopLocal = topLocal;
                }
            }
        }
        int fullSections = (minTopLocal + 1) >> 4;
        for (int sectionIndex = 0; sectionIndex < fullSections; sectionIndex++) {
            chunk.section(sectionIndex).fill(base);
        }
        int startLocalY = fullSections << 4;
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int topLocal = topLocals[(localX << 4) | localZ];
                for (int localY = startLocalY; localY <= topLocal; localY++) {
                    chunk.setBlock(localX, localY, localZ, base);
                }
                if (fluid != null && topLocal < seaLocal) {
                    for (int localY = topLocal + 1; localY <= seaLocal; localY++) {
                        chunk.setBlock(localX, localY, localZ, fluid);
                    }
                }
            }
        }
    }
}
