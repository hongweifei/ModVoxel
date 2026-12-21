package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.InventoryScreen.RecipeEntry;
import dev.modvoxel.client.ui.InventoryScreenView;
import dev.modvoxel.client.ui.UiNames;
import dev.modvoxel.client.ui.UiStrings;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 纯粹的配方-库存界面共享的书籍过滤、分类和工具提示格式。保持在界面视图之外，以便搜索/类别规则保持确定性和无头可测试。
 */
public final class InventoryRecipeSupport {

    private InventoryRecipeSupport() {
    }

    public static List<RecipeEntry> filtered(InventoryScreen model, UiStrings strings,
            InventoryScreenView.RecipeCategory category, String query) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<RecipeEntry> result = new ArrayList<>();
        for (RecipeEntry entry : model.recipeBook()) {
            InventoryScreenView.RecipeCategory entryCategory = classify(model, entry);
            if (category == InventoryScreenView.RecipeCategory.CRAFTABLE) {
                if (!model.canFillRecipe(entry)) {
                    continue;
                }
            } else if (category != InventoryScreenView.RecipeCategory.ALL && entryCategory != category) {
                continue;
            }
            if (!normalized.isEmpty() && !matches(model, entry, strings, normalized)) {
                continue;
            }
            result.add(entry);
        }
        result.sort(Comparator
                .comparing((RecipeEntry entry) -> itemName(model, entry.result().item(), strings),
                        String.CASE_INSENSITIVE_ORDER)
                .thenComparing(entry -> entry.id().toString()));
        return result;
    }

    public static boolean matches(InventoryScreen model, RecipeEntry entry, UiStrings strings, String query) {
        if (itemName(model, entry.result().item(), strings).toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        if (UiNames.display(model.itemId(entry.result().item()), UiStrings.ENGLISH)
                .toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        for (ItemStack ingredient : entry.pattern()) {
            if (ingredient.isEmpty()) {
                continue;
            }
            if (itemName(model, ingredient.item(), strings).toLowerCase(Locale.ROOT).contains(query)
                    || UiNames.display(model.itemId(ingredient.item()), UiStrings.ENGLISH)
                    .toLowerCase(Locale.ROOT).contains(query)) {
                return true;
            }
        }
        return false;
    }

    public static InventoryScreenView.RecipeCategory classify(InventoryScreen model, RecipeEntry entry) {
        Item item = entry.result().item();
        String path = model.itemId(item).path().toLowerCase(Locale.ROOT);
        if (item.settings().tool().isPresent() || item.settings().hasEquipmentSlot() || item.settings().isArmor()
                || item.maxDamage() > 0 || path.contains("pickaxe") || path.contains("sword")
                || path.contains("helmet") || path.contains("chestplate") || path.contains("leggings")
                || path.contains("boots") || path.contains("shield")) {
            return InventoryScreenView.RecipeCategory.EQUIPMENT;
        }
        if (item.settings().placeableBlock().isPresent()) {
            String[] decorationWords = {"torch", "leaves", "glass", "fence", "gate", "door", "trapdoor",
                    "sign", "button", "pressure_plate", "shelf", "carpet", "flower", "sapling",
                    "lantern", "chain"};
            for (String word : decorationWords) {
                if (path.contains(word)) {
                    return InventoryScreenView.RecipeCategory.DECORATION;
                }
            }
            return InventoryScreenView.RecipeCategory.BUILDING;
        }
        return InventoryScreenView.RecipeCategory.MISC;
    }

    public static String tooltip(InventoryScreen model, RecipeEntry entry, UiStrings strings) {
        StringBuilder builder = new StringBuilder();
        String resultName = itemName(model, entry.result().item(), strings);
        builder.append(strings.format("inv.recipe.tooltip.result", resultName, entry.result().count()));
        if (!entry.pattern().isEmpty()) {
            builder.append("\n").append(strings.text("inv.recipe.tooltip.ingredients"));
            Map<String, Integer> ingredients = new LinkedHashMap<>();
            for (ItemStack stack : entry.pattern()) {
                if (stack.isEmpty()) {
                    continue;
                }
                String name = itemName(model, stack.item(), strings);
                ingredients.merge(name, 1, Integer::sum);
            }
            for (Map.Entry<String, Integer> pair : ingredients.entrySet()) {
                builder.append("\n  \u2022 ").append(strings.format("inv.recipe.tooltip.ingredient",
                        pair.getKey(), pair.getValue()));
            }
        }
        builder.append("\n").append(strings.text(entry.shapeless()
                ? "inv.recipe.tooltip.shapeless" : "inv.recipe.tooltip.shaped"));
        builder.append("\n").append(strings.text("inv.recipe.tooltip.hint"));
        return builder.toString();
    }

    private static String itemName(InventoryScreen model, Item item, UiStrings strings) {
        return UiNames.display(model.itemId(item), strings.languageCode());
    }
}
