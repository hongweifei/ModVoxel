package dev.modvoxel.mods.worldgen;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 官方路径主世界生物群系定义，包括由主世界内容系列驱动的表面、地下层、气候值、颜色和树种。
 */
final class OverworldBiomes {

    private OverworldBiomes() {
    }

    static void register(ContentCatalog catalog) {
        var registries = catalog.context().registries();
        // ExpandedContent、BaseMod 和 DeepFreezeContent 注册的现有生物群系保持原样。
        registerBiome(catalog, registries, "snowy_plains", "snow_block", "dirt", 2, -0.55, 0.35, 0x9FB8B0, 0xDCEAF4, null, null, 0.0);
        registerBiome(catalog, registries, "snowy_taiga", "snow_block", "dirt", 2, -0.45, 0.55, 0x8FA89A, 0xC8DCE8,
                "spruce_log", "spruce_leaves", 0.045);
        registerBiome(catalog, registries, "snowy_slopes", "snow_block", "stone", 3, -0.8, 0.25, 0xA8B8BC, 0xD8E8F2, null, null, 0.0);
        registerBiome(catalog, registries, "frozen_peaks", "snow_block", "stone", 3, -1.0, 0.15, 0x9FB0C2, 0xDCEAF6, null, null, 0.0);
        registerBiome(catalog, registries, "jagged_peaks", "stone", "stone", 3, -0.88, 0.2, 0x8FA0A8, 0xCFE0EC, null, null, 0.0);
        registerBiome(catalog, registries, "grove", "snow_block", "dirt", 2, -0.5, 0.65, 0x9FB4A6, 0xD3E4EE,
                "spruce_log", "spruce_leaves", 0.05);
        registerBiome(catalog, registries, "snowy_beach", "sand", "sandstone", 2, -0.45, 0.45, 0xA8B8A8, 0xDDEAF2, null, null, 0.0);
        registerBiome(catalog, registries, "ice_spikes", "snow_block", "packed_ice", 2, -0.7, 0.3, 0x8FB0C0, 0xD8E8F5, null, null, 0.0);
        registerBiome(catalog, registries, "old_growth_pine_taiga", "grass_block", "dirt", 3, -0.2, 0.65, 0x6E9A62, 0xB6CFD8,
                "spruce_log", "spruce_leaves", 0.07);
        registerBiome(catalog, registries, "birch_forest", "grass_block", "dirt", 3, 0.45, 0.62, 0x8FCF77, 0xC4DCE8,
                "birch_log", "birch_leaves", 0.055);
        registerBiome(catalog, registries, "old_growth_birch_forest", "grass_block", "dirt", 3, 0.45, 0.68, 0x86C471, 0xC0D8E4,
                "birch_log", "birch_leaves", 0.075);
        registerBiome(catalog, registries, "dark_forest", "grass_block", "dirt", 3, 0.55, 0.82, 0x4F7A3E, 0xAFC5D0,
                "dark_oak_log", "dark_oak_leaves", 0.085);
        registerBiome(catalog, registries, "flower_forest", "grass_block", "dirt", 3, 0.65, 0.72, 0x7FBF58, 0xC6D9F0,
                "oak_log", "oak_leaves", 0.035);
        registerBiome(catalog, registries, "pale_garden", "grass_block", "dirt", 3, 0.35, 0.6, 0x8FA88A, 0xC9D4D8,
                "pale_oak_log", "pale_oak_leaves", 0.055);
        registerBiome(catalog, registries, "windswept_hills", "grass_block", "dirt", 3, 0.25, 0.35, 0x7FA878, 0xBFD4E2, null, null, 0.0);
        registerBiome(catalog, registries, "cherry_grove", "grass_block", "dirt", 3, 0.55, 0.72, 0x9FCB7E, 0xD6D4EC,
                "cherry_log", "cherry_leaves", 0.075);
        registerBiome(catalog, registries, "swamp", "mud", "dirt", 3, 0.75, 0.9, 0x5E8A4E, 0x9CB1A2,
                "oak_log", "oak_leaves", 0.035);
        registerBiome(catalog, registries, "mangrove_swamp", "mud", "mud", 3, 0.95, 0.92, 0x5F965B, 0xA7BFA8,
                "mangrove_log", "mangrove_leaves", 0.065);
        registerBiome(catalog, registries, "desert", "sand", "sandstone", 3, 1.9, 0.05, 0xB8A868, 0xE8D8A8, null, null, 0.0);
        registerBiome(catalog, registries, "badlands", "red_sand", "terracotta", 4, 1.8, 0.08, 0xB87852, 0xE8C4A0, null, null, 0.0);
        registerBiome(catalog, registries, "savanna", "grass_block", "dirt", 3, 1.15, 0.3, 0xB7B55E, 0xD9DDB8,
                "acacia_log", "acacia_leaves", 0.025);
        registerBiome(catalog, registries, "savanna_plateau", "grass_block", "dirt", 3, 1.2, 0.4, 0xB2AE55, 0xD8D4B0,
                "acacia_log", "acacia_leaves", 0.025);
        registerBiome(catalog, registries, "jungle", "grass_block", "dirt", 3, 0.95, 0.95, 0x5EBB46, 0xB7D4C2,
                "jungle_log", "jungle_leaves", 0.1);
        registerBiome(catalog, registries, "bamboo_jungle", "grass_block", "dirt", 3, 0.98, 0.9, 0x63B84B, 0xBBD4C0,
                "jungle_log", "jungle_leaves", 0.075);
        registerBiome(catalog, registries, "sparse_jungle", "grass_block", "dirt", 3, 0.98, 0.8, 0x69B44F, 0xC0D4C4,
                "jungle_log", "jungle_leaves", 0.03);
        registerBiome(catalog, registries, "beach", "sand", "sandstone", 2, 0.75, 0.45, 0xB8B878, 0xD5E4EE, null, null, 0.0);
        registerBiome(catalog, registries, "river", "sand", "dirt", 2, 0.6, 0.72, 0x7FBF68, 0xC2D8E8, null, null, 0.0);
        registerBiome(catalog, registries, "ocean", "gravel", "stone", 2, 0.5, 0.82, 0x7FAF78, 0xB8D0E0, null, null, 0.0);
        registerBiome(catalog, registries, "warm_ocean", "sand", "sandstone", 2, 0.98, 0.88, 0x7FB578, 0xB6D6E2, null, null, 0.0);
        registerBiome(catalog, registries, "frozen_ocean", "gravel", "stone", 2, -0.42, 0.5, 0x8FA8A8, 0xD2E4EE, null, null, 0.0);
        registerBiome(catalog, registries, "stony_shore", "stone", "stone", 2, 0.5, 0.45, 0x8FA084, 0xC8D6DE, null, null, 0.0);
        registerBiome(catalog, registries, "lush_caves", "moss_block", "stone", 2, 0.7, 0.8, 0x5EAA5A, 0xA8C8B8, null, null, 0.0);
        registerBiome(catalog, registries, "dripstone_caves", "dripstone_block", "stone", 2, 0.7, 0.3, 0xA89A78, 0xD4C8B0, null, null, 0.0);
    }

    private static void registerBiome(
            ContentCatalog catalog,
            dev.modvoxel.api.registry.RegistryAccess registries,
            String path,
            String surfaceBlock,
            String subsurfaceBlock,
            int depth,
            double temperature,
            double humidity,
            int grassColor,
            int fogColor,
            String trunk,
            String leaves,
            double treeDensity) {
        ResourceLocation id = catalog.id(path);
        if (registries.registry(Registries.BIOME).contains(id)) {
            return;
        }
        if (!registries.registry(Registries.BLOCK).contains(catalog.id(surfaceBlock))
                || !registries.registry(Registries.BLOCK).contains(catalog.id(subsurfaceBlock))) {
            return;
        }
        BiomeSettings.Builder builder = BiomeSettings.builder()
                .surfaceBlock(catalog.id(surfaceBlock))
                .subsurfaceBlock(catalog.id(subsurfaceBlock))
                .surfaceDepth(depth)
                .temperature(temperature)
                .humidity(humidity)
                .grassColor(grassColor)
                .fogColor(fogColor);
        if (trunk != null && leaves != null
                && registries.registry(Registries.BLOCK).contains(catalog.id(trunk))
                && registries.registry(Registries.BLOCK).contains(catalog.id(leaves))) {
            builder.trees(catalog.id(trunk), catalog.id(leaves), treeDensity);
        }
        registries.register(Registries.BIOME, id, new Biome(builder.build()));
    }
}
