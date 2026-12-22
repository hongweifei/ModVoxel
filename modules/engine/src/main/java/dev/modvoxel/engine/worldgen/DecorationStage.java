package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.ChunkColumn;

/**
 * 装饰舞台（订单 200）。对于所选生物群系定义树方块和正树密度的每一列，将小型确定性树放置在海平面以上。Canopies 被剪裁为当前的区块，因此区块的生成永远不会依赖于其邻居。
 */
public final class DecorationStage implements WorldGenStage {

    private static final int MIN_TRUNK_HEIGHT = 4;
    private static final int MAX_TRUNK_HEIGHT = 5;

    @Override
    public String name() {
        return "decoration";
    }

    @Override
    public int order() {
        return 200;
    }

    @Override
    public void generate(WorldGenContext context) {
        DimensionTerrainGenerator dedicated = DimensionTerrainGenerator.find(context.world()).orElse(null);
        if (dedicated != null) {
            dedicated.generateDecoration(context);
            return;
        }
        ChunkColumn chunk = context.chunk();
        DimensionSettings dimension = context.world().dimension().settings();
        Registry<Block> blocks = context.world().registries().registry(Registries.BLOCK);
        TerrainShape shape = TerrainShape.forWorld(context.world());
        int minimumY = dimension.minY();
        int originX = chunk.chunkX() * 16;
        int originZ = chunk.chunkZ() * 16;
        Biome lastBiome = null;
        BlockState trunk = null;
        BlockState leaves = null;
        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                Biome biome = context.world().biomeAt(worldX, worldZ);
                if (biome != lastBiome) {
                    lastBiome = biome;
                    BiomeSettings settings = biome.settings();
                    if (settings.hasTrees()) {
                        trunk = blocks.getOrThrow(settings.treeTrunkBlock()).defaultState();
                        leaves = blocks.getOrThrow(settings.treeLeavesBlock()).defaultState();
                    } else {
                        trunk = null;
                        leaves = null;
                    }
                }
                if (trunk == null) {
                    continue;
                }
                long columnSeed = columnSeed(context.seed(), worldX, worldZ);
                double roll = ((DeterministicRandom.mix(columnSeed ^ 0x6A09E667F3BCC909L) >>> 11) * 0x1.0p-53);
                if (roll >= biome.settings().treeDensity()) {
                    continue;
                }
                int topWorldY = shape.surfaceY(worldX, worldZ);
                if (topWorldY <= dimension.seaLevel()) {
                    continue;
                }
                int topLocal = topWorldY - minimumY;
                int height = MIN_TRUNK_HEIGHT
                        + (int) (DeterministicRandom.mix(columnSeed ^ 0xBB67AE8584CAA73BL) & 1L);
                if (topLocal + height + 2 >= chunk.height()) {
                    continue;
                }
                for (int offset = 1; offset <= height; offset++) {
                    int localY = topLocal + offset;
                    if (chunk.getBlock(localX, localY, localZ).block().settings().replaceable()) {
                        chunk.setBlock(localX, localY, localZ, trunk);
                    }
                }
                int topTrunkLocal = topLocal + height;
                for (int layer = 0; layer < 4; layer++) {
                    int localY = topTrunkLocal - 2 + layer;
                    int radius = layer < 2 ? 2 : 1;
                    for (int dx = -radius; dx <= radius; dx++) {
                        for (int dz = -radius; dz <= radius; dz++) {
                            if (radius == 2 && (dx == -2 || dx == 2) && (dz == -2 || dz == 2)) {
                                continue;
                            }
                            int leafX = localX + dx;
                            int leafZ = localZ + dz;
                            if (leafX < 0 || leafX >= 16 || leafZ < 0 || leafZ >= 16) {
                                continue;
                            }
                            if (chunk.getBlock(leafX, localY, leafZ).block().settings().replaceable()) {
                                chunk.setBlock(leafX, localY, leafZ, leaves);
                            }
                        }
                    }
                }
            }
        }
    }

    private static long columnSeed(long worldSeed, int worldX, int worldZ) {
        long position = ((long) worldX << 32) ^ (worldZ & 0xFFFFFFFFL);
        return DeterministicRandom.mix(worldSeed ^ position);
    }
}
