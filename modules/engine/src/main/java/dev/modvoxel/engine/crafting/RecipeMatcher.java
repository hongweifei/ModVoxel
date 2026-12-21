package dev.modvoxel.engine.crafting;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.StonecuttingRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagRegistry;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * 配方的验证和确定性匹配规则。
 *
 * <p>{@link RecipeManager} 的引擎内部合作者。保存冻结的物品/标签查找和身份物品键索引；整形、无形状二分分配和成分匹配是网格和配方的纯函数。</p>
 */
final class RecipeMatcher {

    record GridSummary(int minRow, int minColumn, int width, int height, int nonEmpty) {
    }

    private final Registry<Item> items;
    private final TagRegistry tags;
    private final IdentityHashMap<Item, RegistryKey<Item>> itemKeys = new IdentityHashMap<>();

    RecipeMatcher(Registry<Item> items, TagRegistry tags) {
        this.items = items;
        this.tags = tags;
        for (RegistryKey<Item> key : items.keys()) {
            itemKeys.put(items.getOrThrow(key), key);
        }
    }

    RegistryKey<Item> itemKey(Item item) {
        return itemKeys.get(item);
    }

    void validateRecipe(ResourceLocation id, Recipe recipe) {
        Item resultItem = items.get(recipe.resultItem()).orElseThrow(() -> new IllegalStateException(
                "Recipe '" + id + "' references unregistered result item '" + recipe.resultItem() + "'"));
        if (recipe.resultCount() > resultItem.maxStackSize()) {
            throw new IllegalStateException(
                    "Recipe '" + id + "' produces " + recipe.resultCount() + " of '"
                            + recipe.resultItem() + "' but the item's max stack size is "
                            + resultItem.maxStackSize());
        }
        List<Ingredient> ingredients = new ArrayList<>();
        if (recipe instanceof ShapedRecipe shaped) {
            ingredients.addAll(shaped.key().values());
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            ingredients.addAll(shapeless.ingredients());
        } else if (recipe instanceof CookingRecipe cooking) {
            ingredients.add(cooking.ingredient());
        } else if (recipe instanceof StonecuttingRecipe stonecutting) {
            ingredients.add(stonecutting.ingredient());
        } else {
            throw new IllegalStateException("Unsupported recipe implementation " + recipe.getClass().getName());
        }
        for (Ingredient ingredient : ingredients) {
            validateIngredient(id, ingredient);
        }
    }

    private void validateIngredient(ResourceLocation recipeId, Ingredient ingredient) {
        if (ingredient instanceof ItemIngredient itemIngredient) {
            for (ResourceLocation itemId : itemIngredient.items()) {
                if (!items.contains(itemId)) {
                    throw new IllegalStateException(
                            "Recipe '" + recipeId + "' references unregistered ingredient item '" + itemId + "'");
                }
            }
        } else if (ingredient instanceof TagIngredient tagIngredient) {
            Set<RegistryKey<Item>> members = tags.members(tagIngredient.tag());
            if (members.isEmpty()) {
                throw new IllegalStateException(
                        "Recipe '" + recipeId + "' references undefined or empty item tag '"
                                + tagIngredient.tag() + "'");
            }
            for (RegistryKey<Item> member : members) {
                if (!items.containsKey(member)) {
                    throw new IllegalStateException(
                            "Recipe '" + recipeId + "' tag '" + tagIngredient.tag()
                                    + "' references unregistered item '" + member.location() + "'");
                }
            }
        } else {
            throw new IllegalStateException("Unsupported ingredient implementation " + ingredient.getClass().getName());
        }
    }

    ItemStack resolveResult(Recipe recipe) {
        Item item = items.getOrThrow(recipe.resultItem());
        return ItemStack.of(item, recipe.resultCount());
    }

    GridSummary summarize(CraftingGrid grid) {
        int minRow = Integer.MAX_VALUE;
        int maxRow = -1;
        int minColumn = Integer.MAX_VALUE;
        int maxColumn = -1;
        int nonEmpty = 0;
        for (int row = 0; row < grid.height(); row++) {
            for (int column = 0; column < grid.width(); column++) {
                if (!grid.get(row, column).isEmpty()) {
                    nonEmpty++;
                    minRow = Math.min(minRow, row);
                    maxRow = Math.max(maxRow, row);
                    minColumn = Math.min(minColumn, column);
                    maxColumn = Math.max(maxColumn, column);
                }
            }
        }
        return new GridSummary(
                minRow, minColumn, maxColumn - minColumn + 1, maxRow - minRow + 1, nonEmpty);
    }

    boolean matchesCrafting(Recipe recipe, CraftingGrid grid, GridSummary summary) {
        if (recipe instanceof ShapedRecipe shaped) {
            return matchesShaped(shaped, grid, summary);
        }
        if (recipe instanceof ShapelessRecipe shapeless) {
            return matchesShapeless(shapeless, grid, summary);
        }
        return false;
    }

    private boolean matchesShaped(ShapedRecipe recipe, CraftingGrid grid, GridSummary summary) {
        if (summary.height() != recipe.height() || summary.width() != recipe.width()) {
            return false;
        }
        int minRow = summary.minRow();
        int minColumn = summary.minColumn();
        for (int row = 0; row < recipe.height(); row++) {
            for (int column = 0; column < recipe.width(); column++) {
                char symbol = recipe.symbolAt(row, column);
                ItemStack stack = grid.get(minRow + row, minColumn + column);
                if (symbol == ' ') {
                    if (!stack.isEmpty()) {
                        return false;
                    }
                } else if (stack.isEmpty() || !matchesIngredient(recipe.key().get(symbol), stack)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean matchesShapeless(ShapelessRecipe recipe, CraftingGrid grid, GridSummary summary) {
        List<Ingredient> ingredients = recipe.ingredients();
        if (summary.nonEmpty() != ingredients.size()) {
            return false;
        }
        ItemStack[] present = new ItemStack[ingredients.size()];
        int next = 0;
        for (int row = 0; row < grid.height(); row++) {
            for (int column = 0; column < grid.width(); column++) {
                ItemStack stack = grid.get(row, column);
                if (!stack.isEmpty()) {
                    present[next++] = stack;
                }
            }
        }
        return assignIngredients(present, 0, ingredients, new boolean[ingredients.size()]);
    }

    private boolean assignIngredients(
            ItemStack[] present, int stackIndex, List<Ingredient> ingredients, boolean[] used) {
        if (stackIndex == present.length) {
            return true;
        }
        ItemStack stack = present[stackIndex];
        for (int ingredientIndex = 0; ingredientIndex < ingredients.size(); ingredientIndex++) {
            if (used[ingredientIndex]) {
                continue;
            }
            if (!matchesIngredient(ingredients.get(ingredientIndex), stack)) {
                continue;
            }
            used[ingredientIndex] = true;
            if (assignIngredients(present, stackIndex + 1, ingredients, used)) {
                return true;
            }
            used[ingredientIndex] = false;
        }
        return false;
    }

    boolean matchesIngredient(Ingredient ingredient, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        RegistryKey<Item> key = itemKeys.get(stack.item());
        if (key == null) {
            return false;
        }
        if (ingredient instanceof ItemIngredient itemIngredient) {
            return itemIngredient.items().contains(key.location());
        }
        if (ingredient instanceof TagIngredient tagIngredient) {
            return tags.isTagged(tagIngredient.tag(), key);
        }
        return false;
    }
}
