package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

/**
 * 数据驱动配方。密封等级包含制作配方（有形和无形）、烹饪站配方和石料切割配方；全部从物品注册表在运行时处解析出结果。
 */
public sealed interface Recipe permits ShapedRecipe, ShapelessRecipe, CookingRecipe, StonecuttingRecipe {

    /** 结果注册表 id 物品。 */
    ResourceLocation resultItem();

    /** 一项工艺产生的结果数物品，以 {@code [1, 99]} 为单位。 */
    int resultCount();
}
