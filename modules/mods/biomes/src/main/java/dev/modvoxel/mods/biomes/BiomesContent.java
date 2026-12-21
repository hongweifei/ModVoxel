package dev.modvoxel.mods.biomes;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.worldgen.BiomeSource;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;

/** 主世界生物群系定义与起始气候生物群系源注册。 */
final class BiomesContent {
    private BiomesContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        OverworldBiomes.register(catalog);
        WorldgenContent.register(context);
        context.registries().register(BiomeSource.REGISTRY_TYPE,
                ResourceLocation.of(ContentIds.BASE, "starter"), new ClimateBiomeSource());
    }
}
