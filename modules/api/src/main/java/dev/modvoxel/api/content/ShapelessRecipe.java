package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 无形工艺配方：非空网格堆栈的多组必须与成分的多组相匹配，与槽位位置无关。
 *
 * @param ingredients 所需成分，1 至 9 项
 * @param resultItem 注册表结果 id 物品
 * @param resultCount 结果计数 {@code [1, 99]}
 */
public record ShapelessRecipe(
        List<Ingredient> ingredients,
        ResourceLocation resultItem,
        int resultCount) implements Recipe {

    public ShapelessRecipe {
        Objects.requireNonNull(ingredients, "ingredients");
        if (ingredients.isEmpty() || ingredients.size() > 9) {
            throw new IllegalArgumentException("Shapeless recipe requires between 1 and 9 ingredients");
        }
        List<Ingredient> copy = new ArrayList<>(ingredients.size());
        for (Ingredient ingredient : ingredients) {
            if (ingredient == null) {
                throw new IllegalArgumentException("Shapeless recipe ingredients must not contain null");
            }
            copy.add(ingredient);
        }
        ingredients = List.copyOf(copy);
        Objects.requireNonNull(resultItem, "resultItem");
        if (resultCount < 1 || resultCount > 99) {
            throw new IllegalArgumentException("Recipe resultCount must be in [1, 99]");
        }
    }
}
