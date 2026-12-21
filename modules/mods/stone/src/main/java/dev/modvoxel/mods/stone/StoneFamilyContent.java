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
final class StoneFamilyContent {

    private StoneFamilyContent() {
    }

    static void registerStoneFamilies(ContentCatalog catalog) {
        registerFamily(catalog, "stone", 1.5f, ToolClass.PICKAXE,
                List.of("stone_slab", "stone_stairs", "smooth_stone", "smooth_stone_slab", "stone_bricks",
                        "stone_brick_slab", "stone_brick_stairs", "stone_brick_wall", "mossy_stone_bricks",
                        "mossy_stone_brick_slab", "mossy_stone_brick_stairs", "mossy_stone_brick_wall",
                        "cracked_stone_bricks", "chiseled_stone_bricks", "stone_button", "stone_pressure_plate"));
        registerFamily(catalog, "cobblestone", 2.0f, ToolClass.PICKAXE,
                List.of("cobblestone_slab", "cobblestone_stairs", "cobblestone_wall", "mossy_cobblestone",
                        "mossy_cobblestone_slab", "mossy_cobblestone_stairs", "mossy_cobblestone_wall"));
        registerGraniteFamily(catalog, "granite");
        registerGraniteFamily(catalog, "diorite");
        registerGraniteFamily(catalog, "andesite");
        registerSimpleBlock(catalog, "bricks", 2.0f, ToolClass.PICKAXE, "bricks");
        registerSimpleBlock(catalog, "brick_slab", 2.0f, ToolClass.PICKAXE, "brick_slab");
        registerSimpleBlock(catalog, "brick_stairs", 2.0f, ToolClass.PICKAXE, "brick_stairs");
        registerSimpleBlock(catalog, "brick_wall", 2.0f, ToolClass.PICKAXE, "brick_wall");
        ALL_SLABS.add("brick_slab");
        ALL_STAIRS.add("brick_stairs");
        ALL_WALLS.add("brick_wall");
        slabStairsWallRecipes(catalog, "bricks", "brick_slab", "brick_stairs", "brick_wall");
        stonecutSet(catalog, "bricks", "brick_slab", "brick_stairs", "brick_wall");
        catalog.registerRecipe("bricks", new ShapedRecipe(
                List.of("CC", "CC"),
                Map.of('C', ItemIngredient.of(catalog.id("clay_ball"))),
                catalog.id("bricks"), 1));
        catalog.registerRecipe("mossy_stone_bricks", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("stone_bricks")),
                        ItemIngredient.of(catalog.id("green_dye"))),
                catalog.id("mossy_stone_bricks"), 1));
        catalog.registerRecipe("mossy_cobblestone", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("cobblestone")),
                        ItemIngredient.of(catalog.id("green_dye"))),
                catalog.id("mossy_cobblestone"), 1));
        catalog.registerRecipe("stone_bricks", new ShapedRecipe(
                List.of("SS", "SS"),
                Map.of('S', ItemIngredient.of(catalog.id("stone"))),
                catalog.id("stone_bricks"), 4));
        catalog.registerRecipe("smooth_stone", new CookingRecipe(
                ItemIngredient.of(catalog.id("stone")), catalog.id("smooth_stone"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("cracked_stone_bricks", new CookingRecipe(
                ItemIngredient.of(catalog.id("stone_bricks")), catalog.id("cracked_stone_bricks"), 1,
                200, CookingMethod.SMELTING));
        catalog.registerRecipe("chiseled_stone_bricks", new ShapedRecipe(
                List.of("B", "B"),
                Map.of('B', ItemIngredient.of(catalog.id("stone_brick_slab"))),
                catalog.id("chiseled_stone_bricks"), 1));
        registerButtonPlate(catalog, "stone", ToolClass.PICKAXE);
        addSet(catalog, "stone", 1.5f, ToolClass.PICKAXE, false, true);
        addSet(catalog, "cobblestone", 2.0f, ToolClass.PICKAXE, true, true);
        addSet(catalog, "mossy_cobblestone", 2.0f, ToolClass.PICKAXE, true, true);
        addSet(catalog, "stone_bricks", 1.5f, ToolClass.PICKAXE, true, true);
        addSet(catalog, "mossy_stone_bricks", 1.5f, ToolClass.PICKAXE, true, true);
        addSet(catalog, "smooth_stone", 2.0f, ToolClass.PICKAXE, true, true);
        setRecipes(catalog, "stone", "stone_slab", "stone_stairs", null, "smooth_stone");
        setRecipes(catalog, "cobblestone", "cobblestone_slab", "cobblestone_stairs", "cobblestone_wall", null);
        setRecipes(catalog, "mossy_cobblestone", "mossy_cobblestone_slab", "mossy_cobblestone_stairs",
                "mossy_cobblestone_wall", null);
        setRecipes(catalog, "stone_bricks", "stone_brick_slab", "stone_brick_stairs", "stone_brick_wall", null);
        setRecipes(catalog, "mossy_stone_bricks", "mossy_stone_brick_slab", "mossy_stone_brick_stairs",
                "mossy_stone_brick_wall", null);
        slabStairsRecipes(catalog, "smooth_stone", "smooth_stone_slab", null);
        stonecutSet(catalog, "stone", "stone_slab", "stone_stairs", null);
        stonecutSet(catalog, "cobblestone", "cobblestone_slab", "cobblestone_stairs", "cobblestone_wall");
        stonecutSet(catalog, "mossy_cobblestone", "mossy_cobblestone_slab", "mossy_cobblestone_stairs",
                "mossy_cobblestone_wall");
        stonecutSet(catalog, "stone_bricks", "stone_brick_slab", "stone_brick_stairs", "stone_brick_wall");
        stonecutSet(catalog, "mossy_stone_bricks", "mossy_stone_brick_slab", "mossy_stone_brick_stairs",
                "mossy_stone_brick_wall");
    }

    static void registerGraniteFamily(ContentCatalog catalog, String base) {
        float hardness = 1.5f;
        registerSimpleBlock(catalog, base, hardness, ToolClass.PICKAXE, base);
        registerSimpleBlock(catalog, base + "_slab", hardness, ToolClass.PICKAXE, base + "_slab");
        registerSimpleBlock(catalog, base + "_stairs", hardness, ToolClass.PICKAXE, base + "_stairs");
        registerSimpleBlock(catalog, base + "_wall", hardness, ToolClass.PICKAXE, base + "_wall");
        String polished = "polished_" + base;
        registerSimpleBlock(catalog, polished, hardness, ToolClass.PICKAXE, polished);
        registerSimpleBlock(catalog, polished + "_slab", hardness, ToolClass.PICKAXE, polished + "_slab");
        registerSimpleBlock(catalog, polished + "_stairs", hardness, ToolClass.PICKAXE, polished + "_stairs");
        ALL_SLABS.add(base + "_slab");
        ALL_SLABS.add(polished + "_slab");
        ALL_STAIRS.add(base + "_stairs");
        ALL_STAIRS.add(polished + "_stairs");
        ALL_WALLS.add(base + "_wall");
        slabStairsWallRecipes(catalog, base, base + "_slab", base + "_stairs", base + "_wall");
        stonecutSet(catalog, base, base + "_slab", base + "_stairs", base + "_wall");
        catalog.registerRecipe(polished, new ShapedRecipe(
                List.of("BB", "BB"),
                Map.of('B', ItemIngredient.of(catalog.id(base))),
                catalog.id(polished), 4));
        slabStairsRecipes(catalog, polished, polished + "_slab", polished + "_stairs");
        stonecutSet(catalog, polished, polished + "_slab", polished + "_stairs", null);
    }

}
