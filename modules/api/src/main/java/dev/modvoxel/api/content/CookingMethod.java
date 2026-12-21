package dev.modvoxel.api.content;

/**
 * 车站类型为 {@link CookingRecipe}。基本炉使用 {@link #SMELTING}；高炉和烟民可以通过配方索引查询自己的方法。
 */
public enum CookingMethod {
    SMELTING,
    BLASTING,
    SMOKING
}
