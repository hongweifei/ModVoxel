package dev.modvoxel.api.content;

/**
 * 制作配方的一项槽位要求。实现是不可变的。
 */
public sealed interface Ingredient permits ItemIngredient, TagIngredient {
}
