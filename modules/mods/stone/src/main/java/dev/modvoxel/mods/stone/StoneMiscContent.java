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
final class StoneMiscContent {

    private StoneMiscContent() {
    }

    static void registerDripstoneAndIce(ContentCatalog catalog) {
        registerSimpleBlock(catalog, "dripstone_block", 1.5f, ToolClass.PICKAXE, "dripstone_block");
        catalog.ensureBlock("pointed_dripstone", () -> Shapes.dripstone(1.5f, ToolClass.PICKAXE), null,
                "pointed_dripstone", 1);
        catalog.registerRecipe("dripstone_block", new ShapedRecipe(
                List.of("PP", "PP"),
                Map.of('P', ItemIngredient.of(catalog.id("pointed_dripstone"))),
                catalog.id("dripstone_block"), 1));
        catalog.registerRecipe("pointed_dripstone", new ShapedRecipe(
                List.of("P", "P"),
                Map.of('P', ItemIngredient.of(catalog.id("dripstone_block"))),
                catalog.id("pointed_dripstone"), 4));
        catalog.ensureBlock("ice", () -> Shapes.full(0.5f, ToolClass.PICKAXE).slipperiness(0.98),
                null, "ice", 1);
        catalog.ensureBlock("blue_ice", () -> Shapes.full(2.8f, ToolClass.PICKAXE).slipperiness(0.989),
                null, "blue_ice", 1);
        catalog.ensureBlock("frosted_ice", () -> Shapes.full(0.5f, ToolClass.PICKAXE).slipperiness(0.98),
                null, "frosted_ice", 1);
        BLOCK_TAGS.get("ice").addAll(catalog.existingBlocks("ice", "blue_ice", "frosted_ice"));
        ITEM_TAGS.get("ice").addAll(catalog.existingBlocks("ice", "blue_ice", "frosted_ice"));
        ALL_STONE_LIKE.addAll(catalog.existingBlocks("dripstone_block", "ice", "blue_ice", "frosted_ice"));
    }

    static void registerBlackstoneBasalt(ContentCatalog catalog, StoneTables tables) {
        float hardness = 1.5f;
        registerSimpleBlock(catalog, "blackstone", hardness, ToolClass.PICKAXE, "blackstone");
        registerSimpleBlock(catalog, "blackstone_slab", hardness, ToolClass.PICKAXE, "blackstone_slab");
        registerSimpleBlock(catalog, "blackstone_stairs", hardness, ToolClass.PICKAXE, "blackstone_stairs");
        registerSimpleBlock(catalog, "blackstone_wall", hardness, ToolClass.PICKAXE, "blackstone_wall");
        for (StoneTables.BlackstoneFamilyRow family : tables.blackstoneFamilies()) {
            String base = family.base();
            String slab = family.slab();
            String stairs = family.stairs();
            String wall = family.wall();
            registerSimpleBlock(catalog, base, family.hardness(), family.tool(), base);
            registerSimpleBlock(catalog, slab, family.hardness(), family.tool(), slab);
            registerSimpleBlock(catalog, stairs, family.hardness(), family.tool(), stairs);
            registerSimpleBlock(catalog, wall, family.hardness(), family.tool(), wall);
            ALL_SLABS.add(slab);
            ALL_STAIRS.add(stairs);
            ALL_WALLS.add(wall);
            slabStairsWallRecipes(catalog, base, slab, stairs, wall);
            stonecutSet(catalog, base, slab, stairs, wall);
        }
        registerSimpleBlock(catalog, "chiseled_polished_blackstone", hardness, ToolClass.PICKAXE,
                "chiseled_polished_blackstone");
        registerSimpleBlock(catalog, "cracked_polished_blackstone_bricks", hardness, ToolClass.PICKAXE,
                "cracked_polished_blackstone_bricks");
        registerSimpleBlock(catalog, "gilded_blackstone", hardness, ToolClass.PICKAXE, "gilded_blackstone");
        registerButtonPlate(catalog, "polished_blackstone", ToolClass.PICKAXE);
        ALL_SLABS.add("blackstone_slab");
        ALL_STAIRS.add("blackstone_stairs");
        ALL_WALLS.add("blackstone_wall");
        slabStairsWallRecipes(catalog, "blackstone", "blackstone_slab", "blackstone_stairs", "blackstone_wall");
        stonecutSet(catalog, "blackstone", "blackstone_slab", "blackstone_stairs", "blackstone_wall");
        catalog.registerRecipe("polished_blackstone", new ShapedRecipe(
                List.of("BB", "BB"), Map.of('B', ItemIngredient.of(catalog.id("blackstone"))),
                catalog.id("polished_blackstone"), 4));
        catalog.registerRecipe("polished_blackstone_bricks", new ShapedRecipe(
                List.of("BB", "BB"), Map.of('B', ItemIngredient.of(catalog.id("polished_blackstone"))),
                catalog.id("polished_blackstone_bricks"), 4));
        catalog.registerRecipe("chiseled_polished_blackstone", new ShapedRecipe(
                List.of("B", "B"), Map.of('B', ItemIngredient.of(catalog.id("polished_blackstone_slab"))),
                catalog.id("chiseled_polished_blackstone"), 1));
        catalog.registerRecipe("cracked_polished_blackstone_bricks", new CookingRecipe(
                ItemIngredient.of(catalog.id("polished_blackstone_bricks")),
                catalog.id("cracked_polished_blackstone_bricks"), 1, 200, CookingMethod.SMELTING));
        registerSimpleBlock(catalog, "basalt", hardness, ToolClass.PICKAXE, "basalt");
        registerSimpleBlock(catalog, "polished_basalt", hardness, ToolClass.PICKAXE, "polished_basalt");
        registerSimpleBlock(catalog, "smooth_basalt", hardness, ToolClass.PICKAXE, "smooth_basalt");
        catalog.registerRecipe("polished_basalt", new ShapedRecipe(
                List.of("BB", "BB"), Map.of('B', ItemIngredient.of(catalog.id("basalt"))),
                catalog.id("polished_basalt"), 4));
        catalog.registerRecipe("smooth_basalt", new CookingRecipe(
                ItemIngredient.of(catalog.id("basalt")), catalog.id("smooth_basalt"), 1, 200,
                CookingMethod.SMELTING));
        BLOCK_TAGS.get("base_stone_nether").addAll(catalog.existingBlocks("blackstone", "basalt", "polished_basalt",
                "smooth_basalt"));
        ALL_STONE_LIKE.addAll(catalog.existingBlocks("blackstone", "polished_blackstone",
                "polished_blackstone_bricks", "basalt", "polished_basalt", "smooth_basalt"));
    }

    static void registerSandstone(ContentCatalog catalog, StoneTables tables) {
        for (StoneTables.SandstoneFamilyRow family : tables.sandstoneFamilies()) {
            String prefix = family.prefix();
            String red = family.baseMaterial();
            float hardness = family.hardness();
            ToolClass tool = family.tool();
            registerSimpleBlock(catalog, prefix, hardness, tool, prefix);
            registerSimpleBlock(catalog, prefix + "_slab", hardness, tool, prefix + "_slab");
            registerSimpleBlock(catalog, prefix + "_stairs", hardness, tool, prefix + "_stairs");
            registerSimpleBlock(catalog, prefix + "_wall", hardness, tool, prefix + "_wall");
            registerSimpleBlock(catalog, "chiseled_" + prefix, hardness, tool, "chiseled_" + prefix);
            registerSimpleBlock(catalog, "cut_" + prefix, hardness, tool, "cut_" + prefix);
            registerSimpleBlock(catalog, "cut_" + prefix + "_slab", hardness, tool, "cut_" + prefix + "_slab");
            registerSimpleBlock(catalog, "smooth_" + prefix, hardness, tool, "smooth_" + prefix);
            registerSimpleBlock(catalog, "smooth_" + prefix + "_slab", hardness, tool,
                    "smooth_" + prefix + "_slab");
            registerSimpleBlock(catalog, "smooth_" + prefix + "_stairs", hardness, tool,
                    "smooth_" + prefix + "_stairs");
            ALL_SLABS.add(prefix + "_slab");
            ALL_SLABS.add("cut_" + prefix + "_slab");
            ALL_SLABS.add("smooth_" + prefix + "_slab");
            ALL_STAIRS.add(prefix + "_stairs");
            ALL_STAIRS.add("smooth_" + prefix + "_stairs");
            ALL_WALLS.add(prefix + "_wall");
            catalog.registerRecipe(prefix, new ShapedRecipe(
                    List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id(red))),
                    catalog.id(prefix), 1));
            slabStairsWallRecipes(catalog, prefix, prefix + "_slab", prefix + "_stairs", prefix + "_wall");
            stonecutSet(catalog, prefix, prefix + "_slab", prefix + "_stairs", prefix + "_wall");
            catalog.registerRecipe("chiseled_" + prefix, new ShapedRecipe(
                    List.of("S", "S"), Map.of('S', ItemIngredient.of(catalog.id(prefix + "_slab"))),
                    catalog.id("chiseled_" + prefix), 1));
            catalog.registerRecipe("cut_" + prefix, new ShapedRecipe(
                    List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id(prefix))),
                    catalog.id("cut_" + prefix), 4));
            catalog.registerRecipe("cut_" + prefix + "_slab", new ShapedRecipe(
                    List.of("SSS"), Map.of('S', ItemIngredient.of(catalog.id("cut_" + prefix))),
                    catalog.id("cut_" + prefix + "_slab"), 6));
            catalog.registerRecipe("smooth_" + prefix, new CookingRecipe(
                    ItemIngredient.of(catalog.id(prefix)), catalog.id("smooth_" + prefix), 1, 200,
                    CookingMethod.SMELTING));
            catalog.registerRecipe("smooth_" + prefix + "_slab", new ShapedRecipe(
                    List.of("SSS"), Map.of('S', ItemIngredient.of(catalog.id("smooth_" + prefix))),
                    catalog.id("smooth_" + prefix + "_slab"), 6));
            catalog.registerRecipe("smooth_" + prefix + "_stairs", new ShapedRecipe(
                    List.of("S  ", "SS ", "SSS"), Map.of('S', ItemIngredient.of(catalog.id("smooth_" + prefix))),
                    catalog.id("smooth_" + prefix + "_stairs"), 4));
            stonecutSet(catalog, "cut_" + prefix, "cut_" + prefix + "_slab", null, null);
            ALL_STONE_LIKE.addAll(catalog.existingBlocks(prefix, "cut_" + prefix, "smooth_" + prefix));
        }
    }

    static void registerMiscStone(ContentCatalog catalog) {
        // 海晶石和紫珀家族。
        registerSimpleBlock(catalog, "prismarine", 1.5f, ToolClass.PICKAXE, "prismarine");
        registerSimpleBlock(catalog, "prismarine_slab", 1.5f, ToolClass.PICKAXE, "prismarine_slab");
        registerSimpleBlock(catalog, "prismarine_stairs", 1.5f, ToolClass.PICKAXE, "prismarine_stairs");
        registerSimpleBlock(catalog, "prismarine_wall", 1.5f, ToolClass.PICKAXE, "prismarine_wall");
        registerSimpleBlock(catalog, "prismarine_bricks", 1.5f, ToolClass.PICKAXE, "prismarine_bricks");
        registerSimpleBlock(catalog, "prismarine_brick_slab", 1.5f, ToolClass.PICKAXE, "prismarine_brick_slab");
        registerSimpleBlock(catalog, "prismarine_brick_stairs", 1.5f, ToolClass.PICKAXE, "prismarine_brick_stairs");
        registerSimpleBlock(catalog, "dark_prismarine", 1.5f, ToolClass.PICKAXE, "dark_prismarine");
        registerSimpleBlock(catalog, "dark_prismarine_slab", 1.5f, ToolClass.PICKAXE, "dark_prismarine_slab");
        registerSimpleBlock(catalog, "dark_prismarine_stairs", 1.5f, ToolClass.PICKAXE, "dark_prismarine_stairs");
        ALL_SLABS.addAll(List.of("prismarine_slab", "prismarine_brick_slab", "dark_prismarine_slab"));
        ALL_STAIRS.addAll(List.of("prismarine_stairs", "prismarine_brick_stairs", "dark_prismarine_stairs"));
        ALL_WALLS.add("prismarine_wall");
        slabStairsWallRecipes(catalog, "prismarine", "prismarine_slab", "prismarine_stairs", "prismarine_wall");
        slabStairsRecipes(catalog, "prismarine_bricks", "prismarine_brick_slab", "prismarine_brick_stairs");
        slabStairsRecipes(catalog, "dark_prismarine", "dark_prismarine_slab", "dark_prismarine_stairs");
        catalog.ensureItem("prismarine_shard", null);
        catalog.ensureItem("prismarine_crystals", null);
        catalog.registerRecipe("prismarine", new ShapedRecipe(
                List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id("prismarine_shard"))),
                catalog.id("prismarine"), 1));
        catalog.registerRecipe("prismarine_bricks", new ShapedRecipe(
                List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id("prismarine_shard"))),
                catalog.id("prismarine_bricks"), 1));
        catalog.registerRecipe("dark_prismarine", new ShapedRecipe(
                List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id("prismarine_crystals"))),
                catalog.id("dark_prismarine"), 1));

        registerSimpleBlock(catalog, "purpur_block", 1.5f, ToolClass.PICKAXE, "purpur_block");
        registerSimpleBlock(catalog, "purpur_pillar", 1.5f, ToolClass.PICKAXE, "purpur_pillar");
        registerSimpleBlock(catalog, "purpur_slab", 1.5f, ToolClass.PICKAXE, "purpur_slab");
        registerSimpleBlock(catalog, "purpur_stairs", 1.5f, ToolClass.PICKAXE, "purpur_stairs");
        ALL_SLABS.add("purpur_slab");
        ALL_STAIRS.add("purpur_stairs");
        slabStairsRecipes(catalog, "purpur_block", "purpur_slab", "purpur_stairs");
        catalog.ensureItem("popped_chorus_fruit", null);
        catalog.registerRecipe("purpur_block", new ShapedRecipe(
                List.of("PP", "PP"), Map.of('P', ItemIngredient.of(catalog.id("popped_chorus_fruit"))),
                catalog.id("purpur_block"), 4));
        catalog.registerRecipe("purpur_pillar", new ShapedRecipe(
                List.of("P", "P"), Map.of('P', ItemIngredient.of(catalog.id("purpur_slab"))),
                catalog.id("purpur_pillar"), 1));

        // 紫水晶家族。
        catalog.ensureItem("amethyst_shard", null);
        registerSimpleBlock(catalog, "amethyst_block", 1.5f, ToolClass.PICKAXE, "amethyst_block");
        registerSimpleBlock(catalog, "budding_amethyst", 1.5f, ToolClass.PICKAXE, "budding_amethyst");
        for (String cluster : List.of("small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud",
                "amethyst_cluster")) {
            catalog.ensureBlock(cluster, () -> Shapes.plant(1.5f).lightEmission(3)
                    .property(Shapes.DIRECTIONAL_FACING).property(Shapes.WATERLOGGED), null, cluster, 1);
        }
        catalog.registerRecipe("amethyst_block", new ShapedRecipe(
                List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id("amethyst_shard"))),
                catalog.id("amethyst_block"), 1));

        // 浮雕基础知识。
        for (String sculk : List.of("sculk", "sculk_catalyst", "sculk_sensor", "sculk_shrieker",
                "calibrated_sculk_sensor")) {
            catalog.ensureBlock(sculk, () -> Shapes.full(0.2f, ToolClass.HOE), null, sculk, 1);
        }
        catalog.ensureBlock("sculk_vein", () -> Shapes.plant(0.2f), null, "sculk_vein", 1);
        catalog.ensureBlock("target", () -> Shapes.full(0.5f, ToolClass.HOE), null, "target", 1);
        catalog.ensureBlock("sponge", () -> Shapes.full(0.6f, null), null, "sponge", 1);
        catalog.ensureBlock("wet_sponge", () -> Shapes.full(0.6f, null), null, "wet_sponge", 1);
        catalog.ensureBlock("sea_lantern", () -> Shapes.transparentFull(0.3f, null).lightEmission(15), null,
                "sea_lantern", 1);
        catalog.ensureBlock("tinted_glass", () -> Shapes.transparentFull(0.3f, null), null, "tinted_glass", 1);
        catalog.registerRecipe("tinted_glass", new ShapedRecipe(
                List.of(" A ", "AGA", " A "),
                Map.of('A', ItemIngredient.of(catalog.id("amethyst_shard")),
                        'G', ItemIngredient.of(catalog.id("glass"))),
                catalog.id("tinted_glass"), 2));
        catalog.ensureBlock("hay_block", () -> Shapes.log(0.5f, ToolClass.HOE), null, "hay_block", 1);
        catalog.ensureBlock("slime_block", () -> Shapes.transparentFull(0.0f, null)
                .slipperiness(0.8).bounce(0.6), null, "slime_block", 1);
        catalog.ensureBlock("honey_block", () -> Shapes.transparentFull(0.0f, null)
                .slipperiness(0.8).speedFactor(0.4).sticky(true), null, "honey_block", 1);
        ALL_STONE_LIKE.addAll(catalog.existingBlocks("prismarine", "prismarine_bricks", "dark_prismarine",
                "purpur_block", "purpur_pillar", "amethyst_block", "sculk", "target"));
    }

}
