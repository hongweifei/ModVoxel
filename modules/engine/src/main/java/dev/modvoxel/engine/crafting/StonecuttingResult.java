package dev.modvoxel.engine.crafting;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;

import java.util.Objects;

/**
 * 将切石配方与其解析结果堆栈相匹配。
 *
 * @param recipeId 匹配的配方的注册表 id
 * @param result 产生物品堆栈
 */
public record StonecuttingResult(ResourceLocation recipeId, ItemStack result) {

    public StonecuttingResult {
        Objects.requireNonNull(recipeId, "recipeId");
        Objects.requireNonNull(result, "result");
        if (result.isEmpty()) {
            throw new IllegalArgumentException("Stonecutting result must not be empty");
        }
    }
}
