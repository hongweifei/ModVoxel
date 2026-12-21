package dev.modvoxel.mods.stone;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.FamilySupport;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 基础石材、花岗岩、闪长岩、安山岩、石砖、圆石与砖块系列。 */
final class StoneContent {

    private static final List<String> SLABS = new ArrayList<>();
    private static final List<String> STAIRS = new ArrayList<>();
    private static final List<String> WALLS = new ArrayList<>();
    private static final List<String> PICKAXE = new ArrayList<>();

    private StoneContent() {
    }

    static void register(ModContext context) {
        SLABS.clear();
        STAIRS.clear();
        WALLS.clear();
        PICKAXE.clear();
        ContentCatalog catalog = new ContentCatalog(context);
        FamilySupport.simpleBlock(catalog, "stone", 1.5f, ToolClass.PICKAXE, "stone");
        FamilySupport.simpleBlock(catalog, "cobblestone", 2.0f, ToolClass.PICKAXE, "cobblestone");
        PICKAXE.add("stone");
        PICKAXE.add("cobblestone");
        loadStoneFamilies(catalog);
        loadGraniteFamilies(catalog);
        registerBricks(catalog);
        FamilySupport.set(catalog, "stone", "stone_slab", "stone_stairs", null);
        FamilySupport.set(catalog, "cobblestone", "cobblestone_slab", "cobblestone_stairs", "cobblestone_wall");
        FamilySupport.set(catalog, "mossy_cobblestone", "mossy_cobblestone_slab", "mossy_cobblestone_stairs",
                "mossy_cobblestone_wall");
        FamilySupport.set(catalog, "stone_bricks", "stone_brick_slab", "stone_brick_stairs", "stone_brick_wall");
        FamilySupport.set(catalog, "mossy_stone_bricks", "mossy_stone_brick_slab", "mossy_stone_brick_stairs",
                "mossy_stone_brick_wall");
        FamilySupport.slabStairs(catalog, "smooth_stone", "smooth_stone_slab", null);
        FamilySupport.buttonPlate(catalog, "stone", ToolClass.PICKAXE);
        bindTags(catalog);
    }

    private static void loadStoneFamilies(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/stone_families.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(catalog.context().resources(), location, 4)) {
            float hardness = Float.parseFloat(row.column(1));
            ToolClass tool = ToolClass.valueOf(row.column(2));
            List<String> members = List.of(row.column(3).split(","));
            FamilySupport.family(catalog, hardness, tool, members);
            PICKAXE.addAll(members);
            for (String member : members) {
                if (member.endsWith("_slab")) SLABS.add(member);
                if (member.endsWith("_stairs")) STAIRS.add(member);
                if (member.endsWith("_wall")) WALLS.add(member);
            }
        }
    }

    private static void loadGraniteFamilies(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/granite_families.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(catalog.context().resources(), location, 3)) {
            String base = row.column(0);
            float hardness = Float.parseFloat(row.column(1));
            ToolClass tool = ToolClass.valueOf(row.column(2));
            FamilySupport.simpleBlock(catalog, base, hardness, tool, base);
            FamilySupport.simpleBlock(catalog, base + "_slab", hardness, tool, base + "_slab");
            FamilySupport.simpleBlock(catalog, base + "_stairs", hardness, tool, base + "_stairs");
            FamilySupport.simpleBlock(catalog, base + "_wall", hardness, tool, base + "_wall");
            String polished = "polished_" + base;
            FamilySupport.simpleBlock(catalog, polished, hardness, tool, polished);
            FamilySupport.simpleBlock(catalog, polished + "_slab", hardness, tool, polished + "_slab");
            FamilySupport.simpleBlock(catalog, polished + "_stairs", hardness, tool, polished + "_stairs");
            SLABS.add(base + "_slab");
            SLABS.add(polished + "_slab");
            STAIRS.add(base + "_stairs");
            STAIRS.add(polished + "_stairs");
            WALLS.add(base + "_wall");
            PICKAXE.add(base);
            PICKAXE.add(polished);
            PICKAXE.add(base + "_slab");
            PICKAXE.add(base + "_stairs");
            PICKAXE.add(base + "_wall");
            PICKAXE.add(polished + "_slab");
            PICKAXE.add(polished + "_stairs");
            FamilySupport.set(catalog, base, base + "_slab", base + "_stairs", base + "_wall");
            catalog.registerRecipe(polished, new ShapedRecipe(
                    List.of("BB", "BB"), Map.of('B', ItemIngredient.of(catalog.id(base))),
                    catalog.id(polished), 4));
            FamilySupport.slabStairs(catalog, polished, polished + "_slab", polished + "_stairs");
            FamilySupport.stonecut(catalog, polished, polished + "_slab", polished + "_stairs", null);
        }
    }

    private static void registerBricks(ContentCatalog catalog) {
        FamilySupport.simpleBlock(catalog, "bricks", 2.0f, ToolClass.PICKAXE, "bricks");
        FamilySupport.simpleBlock(catalog, "brick_slab", 2.0f, ToolClass.PICKAXE, "brick_slab");
        FamilySupport.simpleBlock(catalog, "brick_stairs", 2.0f, ToolClass.PICKAXE, "brick_stairs");
        FamilySupport.simpleBlock(catalog, "brick_wall", 2.0f, ToolClass.PICKAXE, "brick_wall");
        SLABS.add("brick_slab");
        STAIRS.add("brick_stairs");
        WALLS.add("brick_wall");
        PICKAXE.addAll(List.of("bricks", "brick_slab", "brick_stairs", "brick_wall"));
        FamilySupport.set(catalog, "bricks", "brick_slab", "brick_stairs", "brick_wall");
        catalog.registerRecipe("bricks", new ShapedRecipe(
                List.of("CC", "CC"), Map.of('C', ItemIngredient.of(catalog.id("clay_ball"))),
                catalog.id("bricks"), 1));
        catalog.registerRecipe("mossy_stone_bricks", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("stone_bricks")),
                        ItemIngredient.of(ContentIds.id(ContentIds.COLOR, "green_dye"))),
                catalog.id("mossy_stone_bricks"), 1));
        catalog.registerRecipe("mossy_cobblestone", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("cobblestone")),
                        ItemIngredient.of(ContentIds.id(ContentIds.COLOR, "green_dye"))),
                catalog.id("mossy_cobblestone"), 1));
        catalog.registerRecipe("stone_bricks", new ShapedRecipe(
                List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id("stone"))),
                catalog.id("stone_bricks"), 4));
        catalog.registerRecipe("smooth_stone", new CookingRecipe(
                ItemIngredient.of(catalog.id("stone")), catalog.id("smooth_stone"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("cracked_stone_bricks", new CookingRecipe(
                ItemIngredient.of(catalog.id("stone_bricks")), catalog.id("cracked_stone_bricks"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("chiseled_stone_bricks", new ShapedRecipe(
                List.of("B", "B"), Map.of('B', ItemIngredient.of(catalog.id("stone_brick_slab"))),
                catalog.id("chiseled_stone_bricks"), 1));
        catalog.registerRecipe("smelt_cobblestone_stone", new CookingRecipe(
                ItemIngredient.of(catalog.id("cobblestone")), catalog.id("stone"), 1, 200,
                CookingMethod.SMELTING));
    }

    private static void bindTags(ContentCatalog catalog) {
        catalog.bindBlockTag("slabs", SLABS);
        catalog.bindBlockTag("stairs", STAIRS);
        catalog.bindBlockTag("walls", WALLS);
        catalog.bindBlockTag("stone_bricks", "stone_bricks", "mossy_stone_bricks",
                "cracked_stone_bricks", "chiseled_stone_bricks");
        catalog.bindBlockTag("base_stone_overworld", "stone", "granite", "diorite", "andesite");
        catalog.bindBlockTag("stone_ore_replaceables", "stone");
        catalog.bindBlockTag("mineable/pickaxe", PICKAXE);
        catalog.bindBlockTag("stone_buttons", "stone_button");
        catalog.bindBlockTag("stone_pressure_plates", "stone_pressure_plate");
        catalog.bindBlockTag("buttons", "stone_button");
        catalog.bindBlockTag("pressure_plates", "stone_pressure_plate");
        catalog.bindItemTag("slabs", SLABS);
        catalog.bindItemTag("stairs", STAIRS);
        catalog.bindItemTag("walls", WALLS);
        catalog.bindItemTag("stone_bricks", "stone_bricks", "mossy_stone_bricks",
                "cracked_stone_bricks", "chiseled_stone_bricks");
        catalog.bindItemTag("stone_tool_materials", "cobblestone", "stone");
        catalog.bindItemTag("stone_crafting_materials", "cobblestone", "stone");
        catalog.bindItemTag("stone_buttons", "stone_button");
        catalog.bindItemTag("stone_pressure_plates", "stone_pressure_plate");
        catalog.bindItemTag("buttons", "stone_button");
        catalog.bindItemTag("pressure_plates", "stone_pressure_plate");
    }
}
