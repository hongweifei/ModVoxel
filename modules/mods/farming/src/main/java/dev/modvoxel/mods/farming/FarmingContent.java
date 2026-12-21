package dev.modvoxel.mods.farming;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.MigratedContent;
import dev.modvoxel.mods.kit.ResourceTsv;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 作物、食物、烹饪、甜浆果和农业配方/标签。 */
final class FarmingContent {
    private static final List<String> CROP_BLOCKS = new ArrayList<>();
    private static final List<String> CROP_ITEMS = new ArrayList<>();
    private static final List<String> SEEDS = new ArrayList<>();

    private FarmingContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        loadItems(catalog);
        registerCrops(context, catalog);
        registerMigratedFoods(catalog);
        MigratedContent.migrate(catalog, "migrated_blocks.tsv", "migrated_items.tsv");
        registerCropLoot(catalog);
        registerFoodRecipes(catalog);
        bindTags(catalog);
    }

    private static void loadItems(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/items.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(catalog.context().resources(), location, 4)) {
            String path = row.column(0);
            if (path.equals("iron_nugget")) {
                continue;
            }
            int nutrition = Integer.parseInt(row.column(1));
            float saturation = Float.parseFloat(row.column(2));
            int duration = Integer.parseInt(row.column(3));
            catalog.ensureItem(path, item -> {
                if (nutrition > 0) {
                    item.food(nutrition, saturation, duration);
                }
            });
        }
        catalog.ensureItem("apple", item -> item.food(4, 2.4f, 32));
        catalog.ensureItem("bread", item -> item.food(5, 6.0f, 32));
        catalog.ensureItem("beef", item -> item.food(3, 1.8f, 32));
        catalog.ensureItem("cooked_beef", item -> item.food(8, 12.8f, 32));
    }

    private static void registerMigratedFoods(ContentCatalog catalog) {
        record Food(String path, int nutrition, float saturation, int duration) {
        }
        List<Food> foods = List.of(
                new Food("cooked_mutton", 6, 9.6f, 32),
                new Food("cooked_rabbit", 5, 6.0f, 32),
                new Food("cooked_salmon", 6, 9.6f, 32),
                new Food("mutton", 2, 1.2f, 32),
                new Food("rabbit", 3, 1.8f, 32),
                new Food("salmon", 2, 0.4f, 32),
                new Food("glow_berries", 2, 0.4f, 32),
                new Food("golden_apple", 4, 9.6f, 32),
                new Food("enchanted_golden_apple", 4, 9.6f, 32),
                new Food("golden_carrot", 6, 14.4f, 32),
                new Food("suspicious_stew", 6, 7.2f, 32),
                new Food("rabbit_stew", 10, 12.0f, 32),
                new Food("pufferfish", 1, 0.2f, 32),
                new Food("tropical_fish", 1, 0.2f, 32),
                new Food("honey_bottle", 6, 1.2f, 32),
                new Food("dried_kelp", 1, 0.3f, 16),
                new Food("rotten_flesh", 4, 0.8f, 32));
        for (Food food : foods) {
            catalog.ensureItem(food.path(), item -> item.food(food.nutrition(), food.saturation(), food.duration()));
        }
        catalog.ensureItem("milk_bucket", null);
    }

    private static void registerCrops(ModContext context, ContentCatalog catalog) {
        registerCrop(context, catalog, "wheat", "wheat_seeds", "wheat", true);
        registerCrop(context, catalog, "carrots", "carrot", "carrot", false);
        registerCrop(context, catalog, "potatoes", "potato", "potato", false);
        registerCrop(context, catalog, "beetroots", "beetroot_seeds", "beetroot", false);
        catalog.ensureItem("sweet_berries", item -> item.food(2, 0.4f, 32));
        catalog.ensureWallBlock("sweet_berry_bush", () -> Shapes.plant(0.2f), "sweet_berries");
        catalog.ensureBlock("melon", () -> Shapes.full(1.0f, ToolClass.AXE), null, "melon_slice", 3);
        catalog.ensureBlock("pumpkin", () -> Shapes.full(1.0f, ToolClass.AXE), null, "pumpkin", 1);
        catalog.ensureBlock("carved_pumpkin", () -> Shapes.full(1.0f, ToolClass.AXE).property(Shapes.FACING), null,
                "carved_pumpkin", 1);
        catalog.ensureBlock("cake", () -> Shapes.nonFullSolid(0.5f, null)
                .property(BlockProperty.integer("bites", 0, 6, 0))
                .collisionShape(BaseBlockShapes::cake).outlineShape(BaseBlockShapes::cake), null, "cake", 1);
        catalog.ensureBlock("hay_block", () -> Shapes.log(0.5f, ToolClass.HOE), null, "hay_block", 1);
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
                        'S', ItemIngredient.of(ContentIds.id(ContentIds.EQUIPMENT, "shears"))),
                catalog.id("carved_pumpkin"), 1));
        CROP_BLOCKS.addAll(List.of("melon", "pumpkin", "carved_pumpkin"));
    }

    private static void registerCrop(ModContext context, ContentCatalog catalog, String blockPath,
                                     String seedPath, String productPath, boolean hasBlockItem) {
        catalog.registerCustomLoot("blocks/" + blockPath, LootTable.single(catalog.id(seedPath), 1));
        if (hasBlockItem) {
            catalog.ensureBlock(blockPath, () -> Shapes.crop(0.0f), null, seedPath, 1);
        } else {
            BlockSettings.Builder builder = Shapes.crop(0.0f).lootTable(catalog.ownId("blocks/" + blockPath));
            context.registries().register(Registries.BLOCK, catalog.ownId(blockPath), new Block(builder.build()));
        }
        CROP_BLOCKS.add(blockPath);
        CROP_ITEMS.add(seedPath);
        SEEDS.add(seedPath);
        if (catalog.hasItem(productPath)) {
            CROP_ITEMS.add(productPath);
        }
    }

    private static void registerCropLoot(ContentCatalog catalog) {
        List<String> blocks = new ArrayList<>(List.of("cocoa", "nether_wart", "pitcher_crop", "torchflower_crop"));
        for (String block : blocks) {
            if (!CROP_BLOCKS.contains(block)) {
                CROP_BLOCKS.add(block);
            }
        }
        catalog.registerCustomLoot("blocks/cocoa", LootTable.single(catalog.id("cocoa_beans"), 1));
        catalog.registerCustomLoot("blocks/pitcher_crop", LootTable.single(catalog.id("pitcher_pod"), 1));
        catalog.registerCustomLoot("blocks/torchflower_crop",
                LootTable.single(catalog.id("torchflower_seeds"), 1));
        catalog.registerCustomLoot("blocks/nether_wart", LootTable.single(catalog.id("nether_wart"), 1));
        CROP_ITEMS.addAll(List.of("cocoa_beans", "pitcher_pod", "torchflower_seeds", "nether_wart",
                "torchflower", "dried_kelp"));
        SEEDS.addAll(List.of("torchflower_seeds", "pitcher_pod"));
    }

    private static void registerFoodRecipes(ContentCatalog catalog) {
        catalog.registerRecipe("bread", new ShapedRecipe(
                List.of("WWW"), Map.of('W', ItemIngredient.of(catalog.id("wheat"))),
                catalog.id("bread"), 1));
        catalog.registerRecipe("cookie", new ShapedRecipe(
                List.of("WCW"), Map.of('W', ItemIngredient.of(catalog.id("wheat")),
                        'C', ItemIngredient.of(catalog.id("cocoa_beans"))),
                catalog.id("cookie"), 8));
        catalog.registerRecipe("sugar", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("sugar_cane"))), catalog.id("sugar"), 1));
        catalog.registerRecipe("pumpkin_pie", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("pumpkin")), ItemIngredient.of(catalog.id("sugar")),
                        ItemIngredient.of(catalog.id("egg"))), catalog.id("pumpkin_pie"), 1));
        catalog.registerRecipe("paper", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("sugar_cane")), ItemIngredient.of(catalog.id("sugar_cane")),
                        ItemIngredient.of(catalog.id("sugar_cane"))), catalog.id("paper"), 3));
        catalog.registerRecipe("book", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("paper")), ItemIngredient.of(catalog.id("paper")),
                        ItemIngredient.of(catalog.id("paper")), ItemIngredient.of(catalog.id("leather"))),
                catalog.id("book"), 1));
        catalog.registerRecipe("mushroom_stew", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("bowl")), ItemIngredient.of(catalog.id("brown_mushroom")),
                        ItemIngredient.of(catalog.id("red_mushroom"))), catalog.id("mushroom_stew"), 1));
        catalog.registerRecipe("beetroot_soup", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("bowl")), ItemIngredient.of(catalog.id("beetroot")),
                        ItemIngredient.of(catalog.id("beetroot")), ItemIngredient.of(catalog.id("beetroot")),
                        ItemIngredient.of(catalog.id("beetroot")), ItemIngredient.of(catalog.id("beetroot")),
                        ItemIngredient.of(catalog.id("beetroot"))), catalog.id("beetroot_soup"), 1));
        ResourceLocation cooking = ResourceLocation.of(catalog.namespace(), "data/cooking.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(catalog.context().resources(), cooking, 4)) {
            catalog.registerRecipe(row.column(0), new CookingRecipe(
                    ItemIngredient.of(catalog.id(row.column(1))), catalog.id(row.column(2)), 1,
                    Integer.parseInt(row.column(3)), CookingMethod.SMELTING));
        }
        catalog.registerRecipe("cooked_beef", new CookingRecipe(
                ItemIngredient.of(catalog.id("beef")), catalog.id("cooked_beef"), 1, 200, CookingMethod.SMELTING));
        catalog.registerRecipe("smoke_beef", new CookingRecipe(
                ItemIngredient.of(catalog.id("beef")), catalog.id("cooked_beef"), 1, 100, CookingMethod.SMOKING));
        catalog.registerRecipe("cooked_mutton", new CookingRecipe(
                ItemIngredient.of(catalog.id("mutton")), catalog.id("cooked_mutton"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("cooked_rabbit", new CookingRecipe(
                ItemIngredient.of(catalog.id("rabbit")), catalog.id("cooked_rabbit"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("cooked_salmon", new CookingRecipe(
                ItemIngredient.of(catalog.id("salmon")), catalog.id("cooked_salmon"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("dried_kelp", new CookingRecipe(
                ItemIngredient.of(catalog.id("kelp")), catalog.id("dried_kelp"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("dried_kelp_block", new ShapedRecipe(
                List.of("KKK", "KKK", "KKK"), Map.of('K', ItemIngredient.of(catalog.id("dried_kelp"))),
                catalog.id("dried_kelp_block"), 1));
        catalog.registerRecipe("golden_apple", new ShapedRecipe(
                List.of("GGG", "GAG", "GGG"), Map.of('G', ItemIngredient.of(catalog.id("gold_ingot")),
                        'A', ItemIngredient.of(catalog.id("apple"))), catalog.id("golden_apple"), 1));
        catalog.registerRecipe("golden_carrot", new ShapedRecipe(
                List.of("NNN", "NCN", "NNN"), Map.of('N', ItemIngredient.of(catalog.id("gold_nugget")),
                        'C', ItemIngredient.of(catalog.id("carrot"))), catalog.id("golden_carrot"), 1));
        catalog.registerRecipe("suspicious_stew", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("bowl")), ItemIngredient.of(catalog.id("red_mushroom")),
                        ItemIngredient.of(catalog.id("brown_mushroom")),
                        ItemIngredient.of(catalog.id("dandelion"))), catalog.id("suspicious_stew"), 1));
        catalog.registerRecipe("rabbit_stew", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("bowl")), ItemIngredient.of(catalog.id("cooked_rabbit")),
                        ItemIngredient.of(catalog.id("carrot")), ItemIngredient.of(catalog.id("potato"))),
                catalog.id("rabbit_stew"), 1));
        catalog.registerRecipe("leather_from_rotten_flesh", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("rotten_flesh")),
                        ItemIngredient.of(catalog.id("rotten_flesh")),
                        ItemIngredient.of(catalog.id("rotten_flesh"))), catalog.id("leather"), 1));
        catalog.registerRecipe("bowl", new ShapedRecipe(
                List.of("P P", " P "), Map.of('P', new TagIngredient(ContentIds.PLANKS)),
                catalog.id("bowl"), 4));
    }

    private static void bindTags(ContentCatalog catalog) {
        catalog.bindBlockTag("crops", CROP_BLOCKS);
        catalog.bindBlockTag("maintains_farmland", CROP_BLOCKS);
        catalog.bindBlockTag("support_plants", "sweet_berry_bush");
        catalog.bindBlockTag("mineable/axe", "melon", "pumpkin", "carved_pumpkin");
        catalog.bindBlockTag("mineable/hoe", "hay_block");
        catalog.bindItemTag("crops", CROP_ITEMS);
        catalog.bindItemTag("crops", "melon", "pumpkin", "melon_slice", "sweet_berries");
        catalog.bindItemTag("seeds", SEEDS);
        catalog.bindItemTag("fishes", "cod", "salmon", "pufferfish", "tropical_fish");
    }
}
