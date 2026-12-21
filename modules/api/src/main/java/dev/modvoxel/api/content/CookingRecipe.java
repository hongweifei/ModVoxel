package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 数据驱动站配方冶炼、爆破或烟熏产生的结果。
 *
 * @param ingredient 可接受的输入成分
 * @param resultItem 注册表结果 id 物品
 * @param resultCount 结果计数 {@code [1, 99]}
 * @param cookTicks 烹饪时间在刻，在 {@code [1, 24000]}
 * @param method 烹饪站种类
 */
public record CookingRecipe(
        Ingredient ingredient,
        ResourceLocation resultItem,
        int resultCount,
        int cookTicks,
        CookingMethod method) implements Recipe {

    public CookingRecipe {
        Objects.requireNonNull(ingredient, "ingredient");
        Objects.requireNonNull(resultItem, "resultItem");
        Objects.requireNonNull(method, "method");
        if (resultCount < 1 || resultCount > 99) {
            throw new IllegalArgumentException("Cooking recipe resultCount must be in [1, 99]");
        }
        if (cookTicks < 1 || cookTicks > 24_000) {
            throw new IllegalArgumentException("Cooking recipe cookTicks must be in [1, 24000]");
        }
    }

    public CookingRecipe(Ingredient ingredient, ResourceLocation resultItem, int resultCount, int cookTicks) {
        this(ingredient, resultItem, resultCount, cookTicks, CookingMethod.SMELTING);
    }
}
