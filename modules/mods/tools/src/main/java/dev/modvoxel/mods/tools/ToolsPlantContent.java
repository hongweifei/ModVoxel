package dev.modvoxel.mods.tools;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.List;

/** 工具内容部分。 */
final class ToolsPlantContent {

    private ToolsPlantContent() {
    }

    static void registerCrops(ContentCatalog catalog) {
        registerCrop(catalog, "wheat", "wheat_seeds", "wheat");
        registerCrop(catalog, "carrots", "carrot", "carrot");
        registerCrop(catalog, "potatoes", "potato", "potato");
        registerCrop(catalog, "beetroots", "beetroot_seeds", "beetroot");
        catalog.ensureItem("sweet_berries", item -> item.food(2, 0.4f, 32));
        registerSimplePlant(catalog, "sweet_berry_bush", 0.2f, "sweet_berries", true);
        catalog.ensureBlock("melon", () -> Shapes.full(1.0f, ToolClass.AXE), null, "melon_slice", 3);
        catalog.ensureBlock("pumpkin", () -> Shapes.full(1.0f, ToolClass.AXE), null, "pumpkin", 1);
        catalog.ensureBlock("carved_pumpkin", () -> Shapes.full(1.0f, ToolClass.AXE).property(Shapes.FACING), null,
                "carved_pumpkin", 1);
        catalog.ensureBlock("cake", () -> Shapes.nonFullSolid(0.5f, null)
                .property(dev.modvoxel.api.content.BlockProperty.integer("bites", 0, 6, 0))
                .collisionShape(BaseBlockShapes::cake).outlineShape(BaseBlockShapes::cake), null, "cake", 1);
        catalog.registerRecipe("cake", new ShapedRecipe(
                List.of("SSS", "EWE", "WWW"),
                Map.of('S', ItemIngredient.of(catalog.id("sugar")),
                        'E', ItemIngredient.of(catalog.id("egg")),
                        'W', ItemIngredient.of(catalog.id("wheat"))),
                catalog.id("cake"), 1));
        catalog.registerRecipe("melon", new ShapedRecipe(
                List.of("MMM", "MMM", "MMM"),
                Map.of('M', ItemIngredient.of(catalog.id("melon_slice"))),
                catalog.id("melon"), 1));
        catalog.registerRecipe("carved_pumpkin", new ShapedRecipe(
                List.of("P", "S"),
                Map.of('P', ItemIngredient.of(catalog.id("pumpkin")),
                        'S', ItemIngredient.of(catalog.id("shears"))),
                catalog.id("carved_pumpkin"), 1));
    }

    private static void registerCrop(ContentCatalog catalog, String blockPath, String seedPath, String productPath) {
        catalog.registerCustomLoot("blocks/" + blockPath, dev.modvoxel.api.content.LootTable.single(
                catalog.id(seedPath), 1));
        catalog.ensureBlock(blockPath, () -> Shapes.crop(0.0f), null, seedPath, 1);
        ToolsTags.ALL_CROPS.add(blockPath);
        ToolsTags.ITEM_TAGS.get("crops").add(seedPath);
        ToolsTags.BLOCK_TAGS.get("crops").add(blockPath);
        ToolsTags.BLOCK_TAGS.get("maintains_farmland").add(blockPath);
        if (catalog.hasItem(productPath)) {
            ToolsTags.ITEM_TAGS.get("crops").add(productPath);
        }
    }

    private static void registerSimplePlant(ContentCatalog catalog, String path, float hardness, String lootDrop,
            boolean noItem) {
        if (noItem) {
            catalog.ensureWallBlock(path, () -> Shapes.plant(hardness), lootDrop);
        } else {
            catalog.ensureBlock(path, () -> Shapes.plant(hardness), null, lootDrop, 1);
        }
        ToolsTags.ALL_PLANTS.add(path);
    }

    static void registerPlants(ContentCatalog catalog) {
        catalog.ensureBlock("short_grass", () -> Shapes.plant(0.0f), null, "short_grass", 1);
        catalog.ensureBlock("fern", () -> Shapes.plant(0.0f), null, "fern", 1);
        catalog.ensureBlock("tall_grass", () -> Shapes.plant(0.0f), null, "tall_grass", 1);
        catalog.ensureBlock("dead_bush", () -> Shapes.plant(0.0f), null, "dead_bush", 1);
        ToolsTags.ALL_PLANTS.addAll(List.of("short_grass", "fern", "tall_grass", "dead_bush"));
        String[][] flowers = {
                {"dandelion", "yellow_dye"}, {"poppy", "red_dye"}, {"blue_orchid", "light_blue_dye"},
                {"allium", "magenta_dye"}, {"azure_bluet", "light_gray_dye"}, {"red_tulip", "red_dye"},
                {"orange_tulip", "orange_dye"}, {"white_tulip", "white_dye"}, {"pink_tulip", "pink_dye"},
                {"oxeye_daisy", "white_dye"}, {"cornflower", "blue_dye"}, {"lily_of_the_valley", "white_dye"},
                {"sunflower", "yellow_dye"}, {"lilac", "magenta_dye"}, {"rose_bush", "red_dye"},
                {"peony", "pink_dye"}
        };
        for (String[] flower : flowers) {
            String name = flower[0];
            catalog.ensureBlock(name, () -> Shapes.plant(0.0f), null, name, 1);
            ToolsTags.ALL_FLOWERS.add(name);
            ToolsTags.ALL_PLANTS.add(name);
            if (name.contains("sunflower") || name.contains("lilac") || name.contains("rose") || name.contains("peony")) {
                ToolsTags.ALL_TALL_FLOWERS.add(name);
            } else {
                ToolsTags.ALL_SMALL_FLOWERS.add(name);
            }
            ToolsTags.ITEM_TAGS.get("flowers").add(name);
            if (catalog.hasItem(flower[1])) {
                catalog.registerRecipe(flower[1] + "_from_" + name, new ShapelessRecipe(
                        List.of(ItemIngredient.of(catalog.id(name))),
                        catalog.id(flower[1]), 1));
            }
        }
        catalog.ensureBlock("brown_mushroom", () -> Shapes.plant(0.0f), null, "brown_mushroom", 1);
        catalog.ensureBlock("red_mushroom", () -> Shapes.plant(0.0f), null, "red_mushroom", 1);
        catalog.ensureBlock("seagrass", () -> Shapes.plant(0.0f), null, "seagrass", 1);
        catalog.ensureBlock("kelp", () -> Shapes.plant(0.0f), null, "kelp", 1);
        catalog.ensureWallBlock("kelp_plant", () -> Shapes.plant(0.0f), "kelp");
        catalog.ensureBlock("lily_pad", () -> Shapes.plant(0.0f), null, "lily_pad", 1);
        catalog.ensureBlock("vine", () -> Shapes.plant(0.0f).climbable(true), null, "vine", 1);
        catalog.ensureBlock("moss_block", () -> Shapes.full(0.1f, ToolClass.HOE), null, "moss_block", 1);
        catalog.ensureBlock("azalea", () -> Shapes.full(0.0f, null), null, "azalea", 1);
        catalog.ensureBlock("flowering_azalea", () -> Shapes.full(0.0f, null), null, "flowering_azalea", 1);
        catalog.ensureBlock("sugar_cane", () -> Shapes.plant(0.0f)
                .property(Shapes.AGE_15).randomTickable(true), null, "sugar_cane", 1);
        catalog.ensureBlock("cactus", () -> Shapes.full(0.4f, null).property(Shapes.AGE_15)
                .randomTickable(true)
                .collisionShape(BaseBlockShapes::cactus).outlineShape(BaseBlockShapes::cactus), null, "cactus", 1);
        ToolsTags.ALL_PLANTS.addAll(List.of("brown_mushroom", "red_mushroom", "seagrass", "kelp", "kelp_plant", "lily_pad",
                "vine", "moss_block", "azalea", "flowering_azalea", "sugar_cane", "cactus"));
        ToolsTags.BLOCK_TAGS.get("flowers").addAll(ToolsTags.ALL_FLOWERS);
        ToolsTags.BLOCK_TAGS.get("small_flowers").addAll(ToolsTags.ALL_SMALL_FLOWERS);
        ToolsTags.BLOCK_TAGS.get("tall_flowers").addAll(ToolsTags.ALL_TALL_FLOWERS);
        ToolsTags.ITEM_TAGS.get("small_flowers").addAll(ToolsTags.ALL_SMALL_FLOWERS);
        ToolsTags.ITEM_TAGS.get("tall_flowers").addAll(ToolsTags.ALL_TALL_FLOWERS);
        ToolsTags.BLOCK_TAGS.get("climbable").addAll(catalog.existingBlocks("vine", "ladder"));
        ToolsTags.BLOCK_TAGS.get("mineable/axe").addAll(catalog.existingBlocks("melon", "pumpkin", "carved_pumpkin",
                "crafting_table", "bookshelf", "barrel", "composter", "campfire", "soul_campfire"));
        // 紧凑的生长规则：基线甘蔗-方块配方是有意且有用的。
    }
}
