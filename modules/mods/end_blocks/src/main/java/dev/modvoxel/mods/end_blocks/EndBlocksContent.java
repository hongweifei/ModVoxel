package dev.modvoxel.mods.end_blocks;

import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.FamilySupport;
import dev.modvoxel.mods.kit.MigratedContent;
import dev.modvoxel.mods.kit.ContentIds;

import java.util.List;
import java.util.Map;

/** 紫珀与爆裂紫颂果内容。 */
final class EndBlocksContent {
    private EndBlocksContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        MigratedContent.migrate(catalog, "migrated_blocks.tsv", "migrated_items.tsv");
        FamilySupport.simpleBlock(catalog, "purpur_block", 1.5f, ToolClass.PICKAXE, "purpur_block");
        FamilySupport.simpleBlock(catalog, "purpur_pillar", 1.5f, ToolClass.PICKAXE, "purpur_pillar");
        FamilySupport.simpleBlock(catalog, "purpur_slab", 1.5f, ToolClass.PICKAXE, "purpur_slab");
        FamilySupport.simpleBlock(catalog, "purpur_stairs", 1.5f, ToolClass.PICKAXE, "purpur_stairs");
        FamilySupport.slabStairs(catalog, "purpur_block", "purpur_slab", "purpur_stairs");
        catalog.ensureItem("popped_chorus_fruit", null);
        catalog.registerRecipe("purpur_block", new ShapedRecipe(
                List.of("PP", "PP"), Map.of('P', ItemIngredient.of(catalog.id("popped_chorus_fruit"))),
                catalog.id("purpur_block"), 4));
        catalog.registerRecipe("purpur_pillar", new ShapedRecipe(
                List.of("P", "P"), Map.of('P', ItemIngredient.of(catalog.id("purpur_slab"))),
                catalog.id("purpur_pillar"), 1));
        catalog.bindBlockTag("slabs", "purpur_slab");
        catalog.bindBlockTag("stairs", "purpur_stairs");
        catalog.bindBlockTag("mineable/pickaxe", "purpur_block", "purpur_pillar", "purpur_slab", "purpur_stairs");
        catalog.bindItemTag("slabs", "purpur_slab");
        catalog.bindItemTag("stairs", "purpur_stairs");
        catalog.registerRecipe("end_stone_bricks", new ShapedRecipe(
                List.of("EE", "EE"), Map.of('E', ItemIngredient.of(catalog.id("end_stone"))),
                catalog.id("end_stone_bricks"), 4));
        catalog.registerRecipe("end_rod", new ShapedRecipe(
                List.of("B", "F"), Map.of('B', ItemIngredient.of(ContentIds.base("blaze_rod")),
                        'F', ItemIngredient.of(catalog.id("popped_chorus_fruit"))),
                catalog.id("end_rod"), 4));
        catalog.registerRecipe("end_portal_frame", new ShapedRecipe(
                List.of("EEE", "EIE", "EEE"), Map.of('E', ItemIngredient.of(catalog.id("end_stone")),
                        'I', ItemIngredient.of(ContentIds.base("ender_eye"))),
                catalog.id("end_portal_frame"), 1));
        FamilySupport.slabStairsWall(catalog, "end_stone_bricks", "end_stone_brick_slab",
                "end_stone_brick_stairs", "end_stone_brick_wall");
        catalog.bindBlockTag("end_stone_bricks", "end_stone_bricks");
        catalog.bindBlockTag("dragon_immune", "end_portal", "end_portal_frame", "end_gateway", "dragon_egg");
        catalog.bindItemTag("end_stone_bricks", "end_stone_bricks");
        dev.modvoxel.mods.kit.ContentManifest.requireBlocks(catalog, "blocks.tsv");
    }
}
