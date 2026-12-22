package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.world.ChunkColumn;

/**
 * 表面阶段（订单 100）。将每个陆地或海底柱的顶层替换为 {@code World.biomeAt(worldX, worldZ)} 的表面和地下方块。如果没有配置生物群系源，这将解析为每列的维度默认生物群系。
 */
public final class SurfaceStage implements WorldGenStage {

    @Override
    public String name() {
        return "surface";
    }

    @Override
    public int order() {
        return 100;
    }

    @Override
    public void generate(WorldGenContext context) {
        DimensionTerrainGenerator dedicated = DimensionTerrainGenerator.find(context.world()).orElse(null);
        if (dedicated != null) {
            dedicated.generateSurface(context);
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
        BlockState surface = null;
        BlockState subsurface = null;
        int surfaceDepth = 0;
        for (int localX = 0; localX < 16; localX++) {
            int worldX = originX + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = originZ + localZ;
                Biome biome = context.world().biomeAt(worldX, worldZ);
                if (biome != lastBiome) {
                    lastBiome = biome;
                    BiomeSettings settings = biome.settings();
                    surface = blocks.getOrThrow(settings.surfaceBlock()).defaultState();
                    subsurface = blocks.getOrThrow(settings.subsurfaceBlock()).defaultState();
                    surfaceDepth = settings.surfaceDepth();
                }
                int topWorldY = shape.surfaceY(worldX, worldZ);
                for (int depth = 0; depth < surfaceDepth; depth++) {
                    int worldY = topWorldY - depth;
                    if (worldY < minimumY) {
                        break;
                    }
                    chunk.setBlock(localX, worldY - minimumY, localZ, depth == 0 ? surface : subsurface);
                }
            }
        }
    }
}
