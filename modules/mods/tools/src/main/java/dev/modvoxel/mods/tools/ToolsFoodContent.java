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

    static void registerFoodItems(ContentCatalog catalog, ToolsTables tables) {
        for (ToolsTables.ItemRow row : tables.items()) {
            if (row.nutrition() > 0) {
                catalog.ensureItem(row.path(), item -> item.food(
                        row.nutrition(), row.saturation(), row.useDurationTicks()));
            } else {
                catalog.ensureItem(row.path(), null);
            }
        }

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
        for (ToolsTables.CookingRow row : tables.cooking()) {
            if (!catalog.hasItem(row.ingredient()) || !catalog.hasItem(row.result())) {
                continue;
            }
            catalog.registerRecipe(row.path(), new CookingRecipe(
                    ItemIngredient.of(catalog.id(row.ingredient())), catalog.id(row.result()), 1,
                    row.ticks(), CookingMethod.SMELTING));
        }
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

}
