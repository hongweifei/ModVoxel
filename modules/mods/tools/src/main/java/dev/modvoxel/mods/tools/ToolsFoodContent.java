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
final class ToolsFoodContent {

    private ToolsFoodContent() {
    }

    static void registerFoodItems(ContentCatalog catalog) {
        catalog.ensureItem("wheat", item -> item.food(2, 1.0f, 24));
        catalog.ensureItem("wheat_seeds", null);
        catalog.ensureItem("carrot", item -> item.food(3, 3.6f, 32));
        catalog.ensureItem("potato", item -> item.food(1, 0.6f, 32));
        catalog.ensureItem("baked_potato", item -> item.food(5, 6.0f, 32));
        catalog.ensureItem("beetroot", item -> item.food(1, 1.2f, 32));
        catalog.ensureItem("beetroot_seeds", null);
        catalog.ensureItem("melon_seeds", null);
        catalog.ensureItem("pumpkin_seeds", null);
        catalog.ensureItem("melon_slice", item -> item.food(2, 1.2f, 32));
        catalog.ensureItem("pumpkin_pie", item -> item.food(8, 4.8f, 32));
        catalog.ensureItem("cookie", item -> item.food(2, 0.4f, 32));
        catalog.ensureItem("sugar", null);
        catalog.ensureItem("egg", null);
        catalog.ensureItem("leather", null);
        catalog.ensureItem("paper", null);
        catalog.ensureItem("book", null);
        catalog.ensureItem("feather", null);
        catalog.ensureItem("flint", null);
        catalog.ensureItem("gunpowder", null);
        catalog.ensureItem("bowl", null);
        catalog.ensureItem("mushroom_stew", item -> item.food(6, 7.2f, 32));
        catalog.ensureItem("beetroot_soup", item -> item.food(6, 7.2f, 32));
        catalog.ensureItem("cocoa_beans", null);
        catalog.ensureItem("iron_nugget", null);
        catalog.ensureItem("beef", item -> item.food(3, 1.8f, 32));
        catalog.ensureItem("cooked_beef", item -> item.food(8, 12.8f, 32));
        catalog.ensureItem("porkchop", item -> item.food(3, 1.8f, 32));
        catalog.ensureItem("cooked_porkchop", item -> item.food(8, 12.8f, 32));
        catalog.ensureItem("chicken", item -> item.food(2, 1.2f, 32));
        catalog.ensureItem("cooked_chicken", item -> item.food(6, 7.2f, 32));
        catalog.ensureItem("cod", item -> item.food(2, 0.4f, 32));
        catalog.ensureItem("cooked_cod", item -> item.food(5, 6.0f, 32));

        catalog.registerRecipe("bread", new ShapedRecipe(
                List.of("WWW"),
                Map.of('W', ItemIngredient.of(catalog.id("wheat"))),
                catalog.id("bread"), 1));
        catalog.registerRecipe("packed_mud", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("mud")),
                        ItemIngredient.of(catalog.id("wheat"))),
                catalog.id("packed_mud"), 1));
        catalog.registerRecipe("cookie", new ShapedRecipe(
                List.of("WCW"),
                Map.of('W', ItemIngredient.of(catalog.id("wheat")),
                        'C', ItemIngredient.of(catalog.id("cocoa_beans"))),
                catalog.id("cookie"), 8));
        catalog.registerRecipe("sugar", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("sugar_cane"))),
                catalog.id("sugar"), 1));
        catalog.registerRecipe("pumpkin_pie", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("pumpkin")),
                        ItemIngredient.of(catalog.id("sugar")),
                        ItemIngredient.of(catalog.id("egg"))),
                catalog.id("pumpkin_pie"), 1));
        catalog.registerRecipe("paper", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("sugar_cane")),
                        ItemIngredient.of(catalog.id("sugar_cane")),
                        ItemIngredient.of(catalog.id("sugar_cane"))),
                catalog.id("paper"), 3));
        catalog.registerRecipe("book", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("paper")),
                        ItemIngredient.of(catalog.id("paper")),
                        ItemIngredient.of(catalog.id("paper")),
                        ItemIngredient.of(catalog.id("leather"))),
                catalog.id("book"), 1));
        catalog.registerRecipe("mushroom_stew", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("bowl")),
                        ItemIngredient.of(catalog.id("brown_mushroom")),
                        ItemIngredient.of(catalog.id("red_mushroom"))),
                catalog.id("mushroom_stew"), 1));
        catalog.registerRecipe("beetroot_soup", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("bowl")),
                        ItemIngredient.of(catalog.id("beetroot")),
                        ItemIngredient.of(catalog.id("beetroot")),
                        ItemIngredient.of(catalog.id("beetroot")),
                        ItemIngredient.of(catalog.id("beetroot")),
                        ItemIngredient.of(catalog.id("beetroot")),
                        ItemIngredient.of(catalog.id("beetroot"))),
                catalog.id("beetroot_soup"), 1));
        catalog.registerRecipe("baked_potato", new CookingRecipe(
                ItemIngredient.of(catalog.id("potato")), catalog.id("baked_potato"), 1, 200,
                CookingMethod.SMELTING));
        cooking(catalog, "cooked_porkchop", "porkchop", "cooked_porkchop");
        cooking(catalog, "cooked_chicken", "chicken", "cooked_chicken");
        cooking(catalog, "cooked_cod", "cod", "cooked_cod");
        catalog.registerRecipe("leather_from_rotten_flesh", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("rotten_flesh")),
                        ItemIngredient.of(catalog.id("rotten_flesh")),
                        ItemIngredient.of(catalog.id("rotten_flesh"))),
                catalog.id("leather"), 1));
        ItemIngredient bowl = ItemIngredient.of(catalog.id("bowl"));
        catalog.registerRecipe("bowl", new ShapedRecipe(
                List.of("P P", " P "),
                Map.of('P', new TagIngredient(ContentIds.PLANKS)),
                catalog.id("bowl"), 4));
        catalog.registerRecipe("torch", new ShapedRecipe(
                List.of("C", "S"),
                Map.of('C', ItemIngredient.of(catalog.id("coal")),
                        'S', ItemIngredient.of(catalog.id("stick"))),
                catalog.id("torch"), 4));
        ToolsTags.ITEM_TAGS.get("seeds").addAll(catalog.existingItems("wheat_seeds", "beetroot_seeds", "melon_seeds",
                "pumpkin_seeds"));
    }

    private static void cooking(ContentCatalog catalog, String recipePath, String inputPath, String outputPath) {
        if (!catalog.hasItem(inputPath) || !catalog.hasItem(outputPath)) {
            return;
        }
        catalog.registerRecipe(recipePath, new CookingRecipe(
                ItemIngredient.of(catalog.id(inputPath)), catalog.id(outputPath), 1, 200,
                CookingMethod.SMELTING));
    }
}
