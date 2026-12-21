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
final class StoneSoilAndOreContent {

    private StoneSoilAndOreContent() {
    }

    static void registerSoil(ContentCatalog catalog) {
        catalog.ensureBlock("grass_block", () -> Shapes.full(0.6f, ToolClass.SHOVEL)
                .property(Shapes.SNOWY), null, "dirt", 1);
        registerSimpleBlock(catalog, "coarse_dirt", 0.5f, ToolClass.SHOVEL, "dirt");
        registerSimpleBlock(catalog, "podzol", 0.5f, ToolClass.SHOVEL, "dirt");
        registerSimpleBlock(catalog, "mycelium", 0.6f, ToolClass.SHOVEL, "dirt");
        registerSimpleBlock(catalog, "rooted_dirt", 0.5f, ToolClass.SHOVEL, "dirt");
        registerSimpleBlock(catalog, "dirt_path", 0.65f, ToolClass.SHOVEL, "dirt");
        catalog.ensureBlock("farmland", () -> Shapes.farmland(0.6f), null, "dirt", 1);
        registerSimpleBlock(catalog, "red_sand", 0.5f, ToolClass.SHOVEL, "red_sand");
        catalog.ensureItem("clay_ball", null);
        registerSimpleBlock(catalog, "clay", 0.6f, ToolClass.SHOVEL, "clay_ball");
        registerSimpleBlock(catalog, "mud", 0.5f, ToolClass.SHOVEL, "mud");
        registerSimpleBlock(catalog, "packed_mud", 1.0f, ToolClass.SHOVEL, "packed_mud");
        registerSimpleBlock(catalog, "mud_bricks", 1.5f, ToolClass.PICKAXE, "mud_bricks");
        addSet(catalog, "mud_bricks", 1.5f, ToolClass.PICKAXE, true, true);
        // 泥砖套装使用 mud_bricks 作为基础名称；明确注册楼板/楼梯/墙壁。
        registerSimpleBlock(catalog, "mud_brick_slab", 1.5f, ToolClass.PICKAXE, "mud_brick_slab");
        registerSimpleBlock(catalog, "mud_brick_stairs", 1.5f, ToolClass.PICKAXE, "mud_brick_stairs");
        registerSimpleBlock(catalog, "mud_brick_wall", 1.5f, ToolClass.PICKAXE, "mud_brick_wall");
        ALL_SLABS.add("mud_brick_slab");
        ALL_STAIRS.add("mud_brick_stairs");
        ALL_WALLS.add("mud_brick_wall");
        slabStairsWallRecipes(catalog, "mud_bricks", "mud_brick_slab", "mud_brick_stairs", "mud_brick_wall");
        stonecutSet(catalog, "mud_bricks", "mud_brick_slab", "mud_brick_stairs", "mud_brick_wall");

        BLOCK_TAGS.get("dirt").addAll(catalog.existingBlocks("dirt", "grass_block", "coarse_dirt", "podzol",
                "mycelium", "rooted_dirt", "farmland", "dirt_path"));
        BLOCK_TAGS.get("sand").addAll(catalog.existingBlocks("sand", "red_sand"));
        BLOCK_TAGS.get("smelts_to_glass").addAll(catalog.existingBlocks("sand", "red_sand"));
        ITEM_TAGS.get("smelts_to_glass").addAll(catalog.existingBlocks("sand", "red_sand"));
        ITEM_TAGS.get("dirt").addAll(catalog.existingBlocks("dirt", "grass_block", "coarse_dirt", "podzol",
                "mycelium", "rooted_dirt"));
        ITEM_TAGS.get("sand").addAll(catalog.existingBlocks("sand", "red_sand"));
        ALL_STONE_LIKE.addAll(catalog.existingBlocks("dirt", "grass_block", "coarse_dirt", "podzol", "mycelium",
                "rooted_dirt", "red_sand", "gravel", "clay", "mud", "packed_mud"));
        ALL_STONE_LIKE.addAll(catalog.existingBlocks("farmland", "dirt_path"));

        catalog.registerRecipe("coarse_dirt", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("dirt")),
                        ItemIngredient.of(catalog.id("gravel"))),
                catalog.id("coarse_dirt"), 2));
        catalog.registerRecipe("clay", new ShapedRecipe(
                List.of("CC", "CC"),
                Map.of('C', ItemIngredient.of(catalog.id("clay_ball"))),
                catalog.id("clay"), 1));
        catalog.registerRecipe("clay_ball", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("clay"))),
                catalog.id("clay_ball"), 4));
        catalog.registerRecipe("mud_bricks", new ShapedRecipe(
                List.of("MM", "MM"),
                Map.of('M', ItemIngredient.of(catalog.id("packed_mud"))),
                catalog.id("mud_bricks"), 4));
        catalog.registerRecipe("dirt_path", new ShapedRecipe(
                List.of("DD", "DD"),
                Map.of('D', ItemIngredient.of(catalog.id("dirt"))),
                catalog.id("dirt_path"), 4));
    }

    static void registerMineralBlocks(ContentCatalog catalog) {
        catalog.ensureItem("emerald", null);
        catalog.ensureItem("lapis_lazuli", null);
        registerSimpleBlock(catalog, "coal_block", 5.0f, ToolClass.PICKAXE, "coal_block");
        registerSimpleBlock(catalog, "iron_block", 5.0f, ToolClass.PICKAXE, "iron_block");
        registerSimpleBlock(catalog, "gold_block", 3.0f, ToolClass.PICKAXE, "gold_block");
        registerSimpleBlock(catalog, "diamond_block", 5.0f, ToolClass.PICKAXE, "diamond_block");
        registerSimpleBlock(catalog, "redstone_block", 5.0f, ToolClass.PICKAXE, "redstone_block");
        registerSimpleBlock(catalog, "lapis_block", 3.0f, ToolClass.PICKAXE, "lapis_block");
        registerSimpleBlock(catalog, "emerald_block", 5.0f, ToolClass.PICKAXE, "emerald_block");
        registerSimpleBlock(catalog, "raw_iron_block", 5.0f, ToolClass.PICKAXE, "raw_iron_block");
        registerSimpleBlock(catalog, "raw_gold_block", 5.0f, ToolClass.PICKAXE, "raw_gold_block");
        registerSimpleBlock(catalog, "raw_copper_block", 5.0f, ToolClass.PICKAXE, "raw_copper_block");
        registerSimpleBlock(catalog, "netherite_block", 50.0f, ToolClass.PICKAXE, "netherite_block");
        catalog.ensureItem("netherite_ingot", null);

        blockFromNine(catalog, "coal", "coal_block");
        blockFromNine(catalog, "iron_ingot", "iron_block");
        blockFromNine(catalog, "gold_ingot", "gold_block");
        blockFromNine(catalog, "diamond", "diamond_block");
        blockFromNine(catalog, "redstone", "redstone_block");
        blockFromNine(catalog, "lapis_lazuli", "lapis_block");
        blockFromNine(catalog, "emerald", "emerald_block");
        blockFromNine(catalog, "raw_iron", "raw_iron_block");
        blockFromNine(catalog, "raw_gold", "raw_gold_block");
        blockFromNine(catalog, "raw_copper", "raw_copper_block");
        blockFromNine(catalog, "netherite_ingot", "netherite_block");
        unblockRecipe(catalog, "iron_block", "iron_ingot");
        unblockRecipe(catalog, "gold_block", "gold_ingot");
        unblockRecipe(catalog, "diamond_block", "diamond");
        unblockRecipe(catalog, "coal_block", "coal");
        unblockRecipe(catalog, "redstone_block", "redstone");
        unblockRecipe(catalog, "lapis_block", "lapis_lazuli");
        unblockRecipe(catalog, "emerald_block", "emerald");
    }

    static void registerOres(ContentCatalog catalog) {
        catalog.ensureBlock("emerald_ore", () -> Shapes.full(3.0f, ToolClass.PICKAXE), null, "emerald", 1);
        catalog.ensureBlock("deepslate_emerald_ore", () -> Shapes.full(4.5f, ToolClass.PICKAXE), null, "emerald", 1);
        for (String ore : List.of("coal_ore", "iron_ore", "copper_ore", "gold_ore", "diamond_ore",
                "redstone_ore", "lapis_ore")) {
            ALL_STONE_ORES.add(ore);
            ALL_DEEPSLATE_ORES.add("deepslate_" + ore);
            ALL_ORES.add(ore);
            ALL_ORES.add("deepslate_" + ore);
        }
        ALL_STONE_ORES.add("emerald_ore");
        ALL_DEEPSLATE_ORES.add("deepslate_emerald_ore");
        ALL_ORES.add("emerald_ore");
        ALL_ORES.add("deepslate_emerald_ore");
        catalog.registerRecipe("smelt_emerald_ore", new CookingRecipe(
                ItemIngredient.of(catalog.id("emerald_ore")), catalog.id("emerald"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("smelt_deepslate_emerald_ore", new CookingRecipe(
                ItemIngredient.of(catalog.id("deepslate_emerald_ore")), catalog.id("emerald"), 1,
                200, CookingMethod.SMELTING));
    }

}
