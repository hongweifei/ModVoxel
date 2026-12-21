package dev.modvoxel.mods.sculk;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.MigratedContent;
import dev.modvoxel.mods.kit.ResourceTsv;
import dev.modvoxel.mods.kit.Shapes;

import java.util.List;

/** 幽匿方块、催化体、传感器、尖啸体、脉络与远古城市遗物。 */
final class SculkContent {
    private SculkContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        registerBlockEntities(context);
        MigratedContent.migrate(catalog, "migrated_blocks.tsv", "migrated_items.tsv");
        catalog.ensureBlock("sculk", () -> Shapes.full(0.2f, ToolClass.HOE), null, "sculk", 1);
        for (String sculk : List.of("sculk_catalyst", "sculk_sensor", "sculk_shrieker",
                "calibrated_sculk_sensor")) {
            catalog.ensureBlock(sculk, () -> Shapes.full(0.2f, ToolClass.HOE)
                    .blockEntityType(ResourceLocation.of(context.modId(), sculk)), null, sculk, 1);
        }
        catalog.ensureBlock("sculk_vein", () -> Shapes.plant(0.2f), null, "sculk_vein", 1);
        catalog.bindBlockTag("mineable/hoe", "sculk", "sculk_catalyst", "sculk_sensor", "sculk_shrieker",
                "calibrated_sculk_sensor", "sculk_vein");
        catalog.bindBlockTag("mineable/pickaxe", "reinforced_deepslate");
        catalog.bindBlockTag("sculk_replaceable", "reinforced_deepslate");
        catalog.bindItemTag("soul_fire_base_blocks", "reinforced_deepslate");
        dev.modvoxel.mods.kit.ContentManifest.requireBlocks(catalog, "blocks.tsv");
    }

    private static void registerBlockEntities(ModContext context) {
        ResourceLocation location = ResourceLocation.of(context.modId(), "data/block_entities.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), location, 4)) {
            boolean ticking = Boolean.parseBoolean(row.column(1));
            int slots = Integer.parseInt(row.column(2));
            context.registries().register(Registries.BLOCK_ENTITY_TYPE,
                    ResourceLocation.of(context.modId(), row.key()),
                    new BlockEntityType(new BlockEntitySettings(ticking, slots)));
        }
    }
}
