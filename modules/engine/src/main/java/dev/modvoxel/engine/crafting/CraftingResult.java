package dev.modvoxel.engine.crafting;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;

import java.util.Objects;

/**
 * 匹配或制作配方的结果。
 *
 * @param recipeId 匹配的配方的注册表 id
 * @param result 产生物品堆栈
 */
public record CraftingResult(ResourceLocation recipeId, ItemStack result) {

    public CraftingResult {
        Objects.requireNonNull(recipeId, "recipeId");
        Objects.requireNonNull(result, "result");
        if (result.isEmpty()) {
            throw new IllegalArgumentException("Crafting result must not be empty");
        }
    }
}
