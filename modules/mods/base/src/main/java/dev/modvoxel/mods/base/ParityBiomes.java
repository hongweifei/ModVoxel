package dev.modvoxel.mods.base;

import static dev.modvoxel.mods.base.ParityContent.id;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;

/** 从资源表注册奇偶校验生物群系。 */
final class ParityBiomes {

    private ParityBiomes() {
    }

    static void registerBiomes(ModContext context, ParityTables tables) {
        Registry<Biome> biomes = context.registries().registry(Registries.BIOME);
        for (ParityTables.BiomeRow row : tables.biomes()) {
            String path = row.path();
            ResourceLocation location = id(path);
            if (biomes.contains(location)) {
                continue;
            }
            BiomeSettings.Builder builder = BiomeSettings.builder()
                    .surfaceBlock(id(row.surface()))
                    .subsurfaceBlock(id(row.subsurface()))
                    .surfaceDepth(row.depth())
                    .temperature(row.temperature())
                    .humidity(row.humidity())
                    .grassColor(row.grassColor())
                    .fogColor(row.fogColor());
            if (row.hasTrees()) {
                builder.trees(id(row.treeLog()), id(row.treeLeaves()), row.treeDensity());
            }
            context.registries().register(Registries.BIOME, location, new Biome(builder.build()));
        }
    }
}
