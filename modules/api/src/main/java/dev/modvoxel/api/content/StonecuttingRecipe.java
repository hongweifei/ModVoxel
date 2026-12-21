package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 切石配方：任何匹配 {@code ingredient} 的堆栈都可以切入结果堆栈。
 *
 * @param ingredient 接受的输入成分
 * @param resultItem 注册表结果 id 物品
 * @param resultCount 结果计数 {@code [1, 99]}
 */
public record StonecuttingRecipe(
        Ingredient ingredient,
        ResourceLocation resultItem,
        int resultCount) implements Recipe {

    public StonecuttingRecipe {
        Objects.requireNonNull(ingredient, "ingredient");
        Objects.requireNonNull(resultItem, "resultItem");
        if (resultCount < 1 || resultCount > 99) {
            throw new IllegalArgumentException("Stonecutting recipe resultCount must be in [1, 99]");
        }
    }
}
