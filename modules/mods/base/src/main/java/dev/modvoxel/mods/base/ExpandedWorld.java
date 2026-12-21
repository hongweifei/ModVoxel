package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.ContentRegistrations;

/** 扩展的基本标签，平原/森林/针叶林生物群系和共享物品实体类型。 */
final class ExpandedWorld {

    private static final String NS = BaseMod.NAMESPACE;

    private ExpandedWorld() {
    }

    static void register(ModContext context, ExpandedBlocks.Tags blocks) {
        ContentRegistrations.bind(context, ExpandedContent.TAG_ORES, blocks.allOres());
        ContentRegistrations.bind(context, ExpandedContent.TAG_STONE_ORES, blocks.stoneOres());
        ContentRegistrations.bind(context, ExpandedContent.TAG_DEEPSLATE_ORES, blocks.deepslateOres());
        ContentRegistrations.bind(context, ExpandedContent.TAG_FUELS,
                RegistryKey.of(Registries.ITEM, id("coal")),
                RegistryKey.of(Registries.ITEM, id("charcoal")),
                RegistryKey.of(Registries.ITEM, id("oak_log")),
                RegistryKey.of(Registries.ITEM, id("oak_planks")),
                RegistryKey.of(Registries.ITEM, id("stick")));

        context.registries().register(Registries.BIOME, ClimateBiomeSource.PLAINS,
                new Biome(BiomeSettings.builder()
                        .surfaceBlock(id("grass_block"))
                        .subsurfaceBlock(id("dirt"))
                        .surfaceDepth(3)
                        .temperature(0.8)
                        .humidity(0.3)
                        .grassColor(0x8FBF6A)
                        .fogColor(0xC6D9F0)
                        .trees(id("oak_log"),
                                id("oak_leaves"), 0.008)
                        .build()));
        context.registries().register(Registries.BIOME, ClimateBiomeSource.FOREST,
                new Biome(BiomeSettings.builder()
                        .surfaceBlock(id("grass_block"))
                        .subsurfaceBlock(id("dirt"))
                        .surfaceDepth(3)
                        .temperature(0.6)
                        .humidity(0.75)
                        .grassColor(0x5DA94E)
                        .fogColor(0xB8D4E8)
                        .trees(id("oak_log"),
                                id("oak_leaves"), 0.06)
                        .build()));
        context.registries().register(Registries.BIOME, ClimateBiomeSource.TAIGA,
                new Biome(BiomeSettings.builder()
                        .surfaceBlock(ContentIds.id(ContentIds.DEEP_FREEZE, "snow_block"))
                        .subsurfaceBlock(id("dirt"))
                        .surfaceDepth(2)
                        .temperature(0.1)
                        .humidity(0.6)
                        .grassColor(0x8FA89A)
                        .fogColor(0xC8DCE8)
                        .trees(id("oak_log"),
                                id("oak_leaves"), 0.04)
                        .build()));

        context.registries().register(Registries.ENTITY_TYPE, id("item"),
                new EntityType(new EntitySettings(
                        1.0, 0.25, 0.25, 0.0, EntityCategory.MISC, 0.0, 0.0, 20)));
    }

    private static ResourceLocation id(String path) {
        return ContentIds.id(NS, path);
    }
}
