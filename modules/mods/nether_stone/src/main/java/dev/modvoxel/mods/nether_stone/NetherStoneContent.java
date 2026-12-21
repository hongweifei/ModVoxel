package dev.modvoxel.mods.nether_stone;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.mods.kit.MigratedContent;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentRegistrations;
import dev.modvoxel.mods.kit.FamilySupport;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 黑石、玄武岩、黑曜石与下界合金材料。 */
final class NetherStoneContent {
    private static final List<String> SLABS = new ArrayList<>();
    private static final List<String> STAIRS = new ArrayList<>();
    private static final List<String> WALLS = new ArrayList<>();
    private static final List<String> PICKAXE = new ArrayList<>();

    private NetherStoneContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        MigratedContent.migrate(catalog, "migrated_blocks.tsv", "migrated_items.tsv");
        FamilySupport.simpleBlock(catalog, "obsidian", 50.0f, ToolClass.PICKAXE, "obsidian");
        FamilySupport.simpleBlock(catalog, "blackstone", 1.5f, ToolClass.PICKAXE, "blackstone");
        FamilySupport.simpleBlock(catalog, "blackstone_slab", 1.5f, ToolClass.PICKAXE, "blackstone_slab");
        FamilySupport.simpleBlock(catalog, "blackstone_stairs", 1.5f, ToolClass.PICKAXE, "blackstone_stairs");
        FamilySupport.simpleBlock(catalog, "blackstone_wall", 1.5f, ToolClass.PICKAXE, "blackstone_wall");
        PICKAXE.addAll(List.of("obsidian", "blackstone", "blackstone_slab", "blackstone_stairs", "blackstone_wall"));
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/blackstone_families.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), location, 6)) {
            String base = row.column(0);
            String slab = row.column(1);
            String stairs = row.column(2);
            String wall = row.column(3);
            float hardness = Float.parseFloat(row.column(4));
            ToolClass tool = ToolClass.valueOf(row.column(5));
            for (String path : List.of(base, slab, stairs, wall)) {
                FamilySupport.simpleBlock(catalog, path, hardness, tool, path);
                PICKAXE.add(path);
            }
            SLABS.add(slab);
            STAIRS.add(stairs);
            WALLS.add(wall);
            FamilySupport.set(catalog, base, slab, stairs, wall);
        }
        for (String path : List.of("chiseled_polished_blackstone", "cracked_polished_blackstone_bricks",
                "gilded_blackstone")) {
            FamilySupport.simpleBlock(catalog, path, 1.5f, ToolClass.PICKAXE, path);
            PICKAXE.add(path);
        }
        FamilySupport.buttonPlate(catalog, "polished_blackstone", ToolClass.PICKAXE);
        PICKAXE.addAll(List.of("polished_blackstone_button", "polished_blackstone_pressure_plate"));
        FamilySupport.set(catalog, "blackstone", "blackstone_slab", "blackstone_stairs", "blackstone_wall");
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
        for (String path : List.of("basalt", "polished_basalt", "smooth_basalt")) {
            FamilySupport.simpleBlock(catalog, path, 1.5f, ToolClass.PICKAXE, path);
            PICKAXE.add(path);
        }
        catalog.registerRecipe("polished_basalt", new ShapedRecipe(
                List.of("BB", "BB"), Map.of('B', ItemIngredient.of(catalog.id("basalt"))),
                catalog.id("polished_basalt"), 4));
        catalog.registerRecipe("smooth_basalt", new CookingRecipe(
                ItemIngredient.of(catalog.id("basalt")), catalog.id("smooth_basalt"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("nether_bricks", new ShapedRecipe(
                List.of("BB", "BB"), Map.of('B', ItemIngredient.of(catalog.id("nether_brick"))),
                catalog.id("nether_bricks"), 1));
        catalog.registerRecipe("red_nether_bricks", new ShapedRecipe(
                List.of("BR", "RB"), Map.of('B', ItemIngredient.of(catalog.id("nether_bricks")),
                        'R', ItemIngredient.of(catalog.id("netherrack"))),
                catalog.id("red_nether_bricks"), 2));
        catalog.registerRecipe("chiseled_nether_bricks", new ShapedRecipe(
                List.of("B", "B"), Map.of('B', ItemIngredient.of(catalog.id("nether_brick_slab"))),
                catalog.id("chiseled_nether_bricks"), 1));
        catalog.registerRecipe("cracked_nether_bricks", new CookingRecipe(
                ItemIngredient.of(catalog.id("nether_bricks")), catalog.id("cracked_nether_bricks"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("nether_brick_fence", new ShapedRecipe(
                List.of("BBB", "BTB"), Map.of('B', ItemIngredient.of(catalog.id("nether_bricks")),
                        'T', ItemIngredient.of(catalog.id("stick"))),
                catalog.id("nether_brick_fence"), 2));
        catalog.registerRecipe("quartz_block", new ShapedRecipe(
                List.of("QQ", "QQ"), Map.of('Q', ItemIngredient.of(catalog.id("quartz"))),
                catalog.id("quartz_block"), 1));
        catalog.registerRecipe("quartz_bricks", new ShapedRecipe(
                List.of("QQ", "QQ"), Map.of('Q', ItemIngredient.of(catalog.id("quartz_block"))),
                catalog.id("quartz_bricks"), 4));
        catalog.registerRecipe("quartz_pillar", new ShapedRecipe(
                List.of("Q", "Q"), Map.of('Q', ItemIngredient.of(catalog.id("quartz_block"))),
                catalog.id("quartz_pillar"), 2));
        catalog.registerRecipe("chiseled_quartz_block", new ShapedRecipe(
                List.of("Q", "Q"), Map.of('Q', ItemIngredient.of(catalog.id("quartz_slab"))),
                catalog.id("chiseled_quartz_block"), 1));
        catalog.registerRecipe("smooth_quartz", new CookingRecipe(
                ItemIngredient.of(catalog.id("quartz_block")), catalog.id("smooth_quartz"), 1, 200,
                CookingMethod.SMELTING));
        FamilySupport.slabStairsWall(catalog, "red_nether_bricks", "red_nether_brick_slab",
                "red_nether_brick_stairs", "red_nether_brick_wall");
        catalog.bindBlockTag("base_stone_nether", "netherrack", "soul_sand", "soul_soil", "magma_block", "nether_bricks", "red_nether_bricks");
        catalog.bindBlockTag("slabs", SLABS);
        catalog.bindBlockTag("stairs", STAIRS);
        catalog.bindBlockTag("walls", WALLS);
        catalog.bindBlockTag("mineable/pickaxe", PICKAXE);
        catalog.bindBlockTag("base_stone_nether", "blackstone", "basalt", "polished_basalt", "smooth_basalt");
        catalog.bindBlockTag("buttons", "polished_blackstone_button");
        catalog.bindBlockTag("pressure_plates", "polished_blackstone_pressure_plate");
        catalog.bindBlockTag("stone_buttons", "polished_blackstone_button");
        catalog.bindBlockTag("stone_pressure_plates", "polished_blackstone_pressure_plate");
        catalog.bindItemTag("slabs", SLABS);
        catalog.bindItemTag("stairs", STAIRS);
        catalog.bindItemTag("walls", WALLS);
        catalog.bindItemTag("buttons", "polished_blackstone_button");
        catalog.bindItemTag("pressure_plates", "polished_blackstone_pressure_plate");
    }
}
