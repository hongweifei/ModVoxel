package dev.modvoxel.mods.stone;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.StonecuttingRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import static dev.modvoxel.mods.stone.StoneContent.*;
import static dev.modvoxel.mods.stone.StoneFamilySupport.*;

/** 石材含量部分。 */
final class StoneDeepslateContent {

    private StoneDeepslateContent() {
    }

    static void registerDeepslate(ContentCatalog catalog) {
        float hardness = 3.0f;
        String[][] families = {
                {"cobbled_deepslate", "cobbled_deepslate_slab", "cobbled_deepslate_stairs",
                        "cobbled_deepslate_wall"},
                {"polished_deepslate", "polished_deepslate_slab", "polished_deepslate_stairs",
                        "polished_deepslate_wall"},
                {"deepslate_bricks", "deepslate_brick_slab", "deepslate_brick_stairs",
                        "deepslate_brick_wall"},
                {"deepslate_tiles", "deepslate_tile_slab", "deepslate_tile_stairs",
                        "deepslate_tile_wall"}
        };
        for (String[] family : families) {
            String base = family[0];
            String slab = family[1];
            String stairs = family[2];
            String wall = family[3];
            registerSimpleBlock(catalog, base, hardness + 0.5f, ToolClass.PICKAXE, base);
            registerSimpleBlock(catalog, slab, hardness + 0.5f, ToolClass.PICKAXE, slab);
            registerSimpleBlock(catalog, stairs, hardness + 0.5f, ToolClass.PICKAXE, stairs);
            registerSimpleBlock(catalog, wall, hardness + 0.5f, ToolClass.PICKAXE, wall);
            ALL_SLABS.add(slab);
            ALL_STAIRS.add(stairs);
            ALL_WALLS.add(wall);
            slabStairsWallRecipes(catalog, base, slab, stairs, wall);
            stonecutSet(catalog, base, slab, stairs, wall);
        }
        registerSimpleBlock(catalog, "cracked_deepslate_bricks", hardness, ToolClass.PICKAXE,
                "cracked_deepslate_bricks");
        registerSimpleBlock(catalog, "cracked_deepslate_tiles", hardness, ToolClass.PICKAXE, "cracked_deepslate_tiles");
        registerSimpleBlock(catalog, "chiseled_deepslate", hardness, ToolClass.PICKAXE, "chiseled_deepslate");
        catalog.registerRecipe("polished_deepslate", new ShapedRecipe(
                List.of("DD", "DD"),
                Map.of('D', ItemIngredient.of(catalog.id("cobbled_deepslate"))),
                catalog.id("polished_deepslate"), 4));
        catalog.registerRecipe("deepslate_bricks", new ShapedRecipe(
                List.of("DD", "DD"),
                Map.of('D', ItemIngredient.of(catalog.id("polished_deepslate"))),
                catalog.id("deepslate_bricks"), 4));
        catalog.registerRecipe("deepslate_tiles", new ShapedRecipe(
                List.of("DD", "DD"),
                Map.of('D', ItemIngredient.of(catalog.id("deepslate_bricks"))),
                catalog.id("deepslate_tiles"), 4));
        catalog.registerRecipe("cracked_deepslate_bricks", new CookingRecipe(
                ItemIngredient.of(catalog.id("deepslate_bricks")),
                catalog.id("cracked_deepslate_bricks"), 1, 200, CookingMethod.SMELTING));
        catalog.registerRecipe("cracked_deepslate_tiles", new CookingRecipe(
                ItemIngredient.of(catalog.id("deepslate_tiles")),
                catalog.id("cracked_deepslate_tiles"), 1, 200, CookingMethod.SMELTING));
        catalog.registerRecipe("chiseled_deepslate", new ShapedRecipe(
                List.of("D", "D"),
                Map.of('D', ItemIngredient.of(catalog.id("cobbled_deepslate_slab"))),
                catalog.id("chiseled_deepslate"), 1));
        BLOCK_TAGS.get("deepslate_ore_replaceables").add("deepslate");
        BLOCK_TAGS.get("base_stone_overworld").add("deepslate");
    }

    static void registerTuff(ContentCatalog catalog) {
        float hardness = 1.5f;
        registerSimpleBlock(catalog, "tuff", 1.5f, ToolClass.PICKAXE, "tuff");
        registerSimpleBlock(catalog, "tuff_slab", hardness, ToolClass.PICKAXE, "tuff_slab");
        registerSimpleBlock(catalog, "tuff_stairs", hardness, ToolClass.PICKAXE, "tuff_stairs");
        registerSimpleBlock(catalog, "tuff_wall", hardness, ToolClass.PICKAXE, "tuff_wall");
        registerSimpleBlock(catalog, "polished_tuff", hardness, ToolClass.PICKAXE, "polished_tuff");
        registerSimpleBlock(catalog, "polished_tuff_slab", hardness, ToolClass.PICKAXE, "polished_tuff_slab");
        registerSimpleBlock(catalog, "polished_tuff_stairs", hardness, ToolClass.PICKAXE, "polished_tuff_stairs");
        registerSimpleBlock(catalog, "polished_tuff_wall", hardness, ToolClass.PICKAXE, "polished_tuff_wall");
        registerSimpleBlock(catalog, "tuff_bricks", hardness, ToolClass.PICKAXE, "tuff_bricks");
        registerSimpleBlock(catalog, "tuff_brick_slab", hardness, ToolClass.PICKAXE, "tuff_brick_slab");
        registerSimpleBlock(catalog, "tuff_brick_stairs", hardness, ToolClass.PICKAXE, "tuff_brick_stairs");
        registerSimpleBlock(catalog, "tuff_brick_wall", hardness, ToolClass.PICKAXE, "tuff_brick_wall");
        registerSimpleBlock(catalog, "chiseled_tuff", hardness, ToolClass.PICKAXE, "chiseled_tuff");
        registerSimpleBlock(catalog, "chiseled_tuff_bricks", hardness, ToolClass.PICKAXE, "chiseled_tuff_bricks");
        ALL_SLABS.addAll(List.of("tuff_slab", "polished_tuff_slab", "tuff_brick_slab"));
        ALL_STAIRS.addAll(List.of("tuff_stairs", "polished_tuff_stairs", "tuff_brick_stairs"));
        ALL_WALLS.addAll(List.of("tuff_wall", "polished_tuff_wall", "tuff_brick_wall"));
        slabStairsWallRecipes(catalog, "tuff", "tuff_slab", "tuff_stairs", "tuff_wall");
        stonecutSet(catalog, "tuff", "tuff_slab", "tuff_stairs", "tuff_wall");
        catalog.registerRecipe("polished_tuff", new ShapedRecipe(
                List.of("TT", "TT"), Map.of('T', ItemIngredient.of(catalog.id("tuff"))),
                catalog.id("polished_tuff"), 4));
        slabStairsWallRecipes(catalog, "polished_tuff", "polished_tuff_slab", "polished_tuff_stairs",
                "polished_tuff_wall");
        stonecutSet(catalog, "polished_tuff", "polished_tuff_slab", "polished_tuff_stairs", "polished_tuff_wall");
        catalog.registerRecipe("tuff_bricks", new ShapedRecipe(
                List.of("TT", "TT"), Map.of('T', ItemIngredient.of(catalog.id("polished_tuff"))),
                catalog.id("tuff_bricks"), 4));
        slabStairsWallRecipes(catalog, "tuff_bricks", "tuff_brick_slab", "tuff_brick_stairs", "tuff_brick_wall");
        stonecutSet(catalog, "tuff_bricks", "tuff_brick_slab", "tuff_brick_stairs", "tuff_brick_wall");
        catalog.registerRecipe("chiseled_tuff", new ShapedRecipe(
                List.of("T", "T"), Map.of('T', ItemIngredient.of(catalog.id("tuff_slab"))),
                catalog.id("chiseled_tuff"), 1));
        catalog.registerRecipe("chiseled_tuff_bricks", new ShapedRecipe(
                List.of("T", "T"), Map.of('T', ItemIngredient.of(catalog.id("tuff_brick_slab"))),
                catalog.id("chiseled_tuff_bricks"), 1));
        ALL_STONE_LIKE.add("tuff");
        ALL_STONE_LIKE.add("polished_tuff");
        ALL_STONE_LIKE.add("tuff_bricks");
        BLOCK_TAGS.get("base_stone_overworld").add("tuff");
        BLOCK_TAGS.get("stone_ore_replaceables").add("stone");
        BLOCK_TAGS.get("dripstone_replaceable_blocks").addAll(catalog.existingBlocks("stone", "tuff"));
    }

}
