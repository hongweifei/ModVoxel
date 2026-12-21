package dev.modvoxel.mods.tuff;

import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.FamilySupport;

import java.util.List;
import java.util.Map;

/** 凝灰岩、磨制凝灰岩与凝灰岩砖系列。 */
final class TuffContent {
    private TuffContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        FamilySupport.simpleBlock(catalog, "tuff", 1.5f, ToolClass.PICKAXE, "tuff");
        FamilySupport.simpleBlock(catalog, "tuff_slab", 1.5f, ToolClass.PICKAXE, "tuff_slab");
        FamilySupport.simpleBlock(catalog, "tuff_stairs", 1.5f, ToolClass.PICKAXE, "tuff_stairs");
        FamilySupport.simpleBlock(catalog, "tuff_wall", 1.5f, ToolClass.PICKAXE, "tuff_wall");
        FamilySupport.simpleBlock(catalog, "polished_tuff", 1.5f, ToolClass.PICKAXE, "polished_tuff");
        FamilySupport.simpleBlock(catalog, "polished_tuff_slab", 1.5f, ToolClass.PICKAXE, "polished_tuff_slab");
        FamilySupport.simpleBlock(catalog, "polished_tuff_stairs", 1.5f, ToolClass.PICKAXE, "polished_tuff_stairs");
        FamilySupport.simpleBlock(catalog, "polished_tuff_wall", 1.5f, ToolClass.PICKAXE, "polished_tuff_wall");
        FamilySupport.simpleBlock(catalog, "tuff_bricks", 1.5f, ToolClass.PICKAXE, "tuff_bricks");
        FamilySupport.simpleBlock(catalog, "tuff_brick_slab", 1.5f, ToolClass.PICKAXE, "tuff_brick_slab");
        FamilySupport.simpleBlock(catalog, "tuff_brick_stairs", 1.5f, ToolClass.PICKAXE, "tuff_brick_stairs");
        FamilySupport.simpleBlock(catalog, "tuff_brick_wall", 1.5f, ToolClass.PICKAXE, "tuff_brick_wall");
        FamilySupport.simpleBlock(catalog, "chiseled_tuff", 1.5f, ToolClass.PICKAXE, "chiseled_tuff");
        FamilySupport.simpleBlock(catalog, "chiseled_tuff_bricks", 1.5f, ToolClass.PICKAXE, "chiseled_tuff_bricks");
        FamilySupport.set(catalog, "tuff", "tuff_slab", "tuff_stairs", "tuff_wall");
        catalog.registerRecipe("polished_tuff", new ShapedRecipe(
                List.of("TT", "TT"), Map.of('T', ItemIngredient.of(catalog.id("tuff"))),
                catalog.id("polished_tuff"), 4));
        FamilySupport.set(catalog, "polished_tuff", "polished_tuff_slab", "polished_tuff_stairs",
                "polished_tuff_wall");
        catalog.registerRecipe("tuff_bricks", new ShapedRecipe(
                List.of("TT", "TT"), Map.of('T', ItemIngredient.of(catalog.id("polished_tuff"))),
                catalog.id("tuff_bricks"), 4));
        FamilySupport.set(catalog, "tuff_bricks", "tuff_brick_slab", "tuff_brick_stairs", "tuff_brick_wall");
        catalog.registerRecipe("chiseled_tuff", new ShapedRecipe(
                List.of("T", "T"), Map.of('T', ItemIngredient.of(catalog.id("tuff_slab"))),
                catalog.id("chiseled_tuff"), 1));
        catalog.registerRecipe("chiseled_tuff_bricks", new ShapedRecipe(
                List.of("T", "T"), Map.of('T', ItemIngredient.of(catalog.id("tuff_brick_slab"))),
                catalog.id("chiseled_tuff_bricks"), 1));
        catalog.bindBlockTag("slabs", List.of("tuff_slab", "polished_tuff_slab", "tuff_brick_slab"));
        catalog.bindBlockTag("stairs", List.of("tuff_stairs", "polished_tuff_stairs", "tuff_brick_stairs"));
        catalog.bindBlockTag("walls", List.of("tuff_wall", "polished_tuff_wall", "tuff_brick_wall"));
        catalog.bindBlockTag("mineable/pickaxe", List.of("tuff", "tuff_slab", "tuff_stairs", "tuff_wall",
                "polished_tuff", "polished_tuff_slab", "polished_tuff_stairs", "polished_tuff_wall",
                "tuff_bricks", "tuff_brick_slab", "tuff_brick_stairs", "tuff_brick_wall",
                "chiseled_tuff", "chiseled_tuff_bricks"));
        catalog.bindBlockTag("base_stone_overworld", "tuff");
        catalog.bindBlockTag("dripstone_replaceable_blocks", "tuff");
        catalog.bindItemTag("slabs", List.of("tuff_slab", "polished_tuff_slab", "tuff_brick_slab"));
        catalog.bindItemTag("stairs", List.of("tuff_stairs", "polished_tuff_stairs", "tuff_brick_stairs"));
        catalog.bindItemTag("walls", List.of("tuff_wall", "polished_tuff_wall", "tuff_brick_wall"));
        dev.modvoxel.mods.kit.ContentManifest.requireBlocks(catalog, "blocks.tsv");
    }
}
