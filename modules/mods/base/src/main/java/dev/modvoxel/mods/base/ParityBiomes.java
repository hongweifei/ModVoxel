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

    private static ResourceLocation blockId(ModContext context, String path) {
        ResourceLocation base = id(path);
        if (context.registries().registry(Registries.BLOCK).contains(base)) {
            return base;
        }
        String namespace = switch (path) {
            case "stone" -> dev.modvoxel.mods.kit.ContentIds.STONE;
            case "deepslate" -> dev.modvoxel.mods.kit.ContentIds.DEEPSLATE;
            case "dirt", "grass_block", "sand" -> dev.modvoxel.mods.kit.ContentIds.EARTH;
            case "oak_log", "oak_leaves" -> dev.modvoxel.mods.kit.ContentIds.WOOD;
            case "obsidian" -> dev.modvoxel.mods.kit.ContentIds.NETHER_STONE;
            default -> null;
        };
        return namespace == null ? base : ResourceLocation.of(namespace, path);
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
                    .surfaceBlock(blockId(context, row.surface()))
                    .subsurfaceBlock(blockId(context, row.subsurface()))
                    .surfaceDepth(row.depth())
                    .temperature(row.temperature())
                    .humidity(row.humidity())
                    .grassColor(row.grassColor())
                    .fogColor(row.fogColor());
            if (row.hasTrees()) {
                builder.trees(blockId(context, row.treeLog()), blockId(context, row.treeLeaves()), row.treeDensity());
            }
            context.registries().register(Registries.BIOME, location, new Biome(builder.build()));
        }
    }
}
