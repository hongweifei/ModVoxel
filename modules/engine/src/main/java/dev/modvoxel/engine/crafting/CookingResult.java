package dev.modvoxel.engine.crafting;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.ItemStack;

import java.util.Objects;

/**
 * 将烹饪配方与其已解决的结果和时间相匹配。
 *
 * @param recipeId 匹配的配方的注册表 id
 * @param result 产生物品堆栈
 * @param cookTicks 完成一名厨师需要刻
 * @param method 匹配的车站类型
 */
public record CookingResult(
        ResourceLocation recipeId,
        ItemStack result,
        int cookTicks,
        CookingMethod method) {

    public CookingResult {
        Objects.requireNonNull(recipeId, "recipeId");
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(method, "method");
        if (result.isEmpty()) {
            throw new IllegalArgumentException("Cooking result must not be empty");
        }
        if (cookTicks < 1) {
            throw new IllegalArgumentException("cookTicks must be at least 1");
        }
    }
}
