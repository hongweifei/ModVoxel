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

    static void register(ModContext context, ExpandedBlocks.Tags blocks, ExpandedTables tables) {
        ContentRegistrations.bind(context, ExpandedContent.TAG_ORES, blocks.allOres());
        ContentRegistrations.bind(context, ExpandedContent.TAG_STONE_ORES, blocks.stoneOres());
        ContentRegistrations.bind(context, ExpandedContent.TAG_DEEPSLATE_ORES, blocks.deepslateOres());
        ContentRegistrations.bind(context, ExpandedContent.TAG_FUELS,
                RegistryKey.of(Registries.ITEM, id("coal")),
                RegistryKey.of(Registries.ITEM, id("charcoal")),
                RegistryKey.of(Registries.ITEM, id("oak_log")),
                RegistryKey.of(Registries.ITEM, id("oak_planks")),
                RegistryKey.of(Registries.ITEM, id("stick")));

        for (ExpandedTables.BiomeRow row : tables.biomes()) {
            BiomeSettings.Builder builder = BiomeSettings.builder()
                    .surfaceBlock(row.surface())
                    .subsurfaceBlock(row.subsurface())
                    .surfaceDepth(row.depth())
                    .temperature(row.temperature())
                    .humidity(row.humidity())
                    .grassColor(row.grassColor())
                    .fogColor(row.fogColor());
            if (row.hasTrees()) {
                builder.trees(row.treeLog(), row.treeLeaves(), row.treeDensity());
            }
            context.registries().register(Registries.BIOME, id(row.path()), new Biome(builder.build()));
        }

        context.registries().register(Registries.ENTITY_TYPE, id("item"),
                new EntityType(new EntitySettings(
                        1.0, 0.25, 0.25, 0.0, EntityCategory.MISC, 0.0, 0.0, 20)));
    }

    private static ResourceLocation id(String path) {
        return ContentIds.id(NS, path);
    }
}
