package dev.modvoxel.api.content;

import dev.modvoxel.api.registry.TagKey;

import java.util.Objects;

/**
 * 任何带有 {@code tag} 标签的物品都满足的成分。
 */
public record TagIngredient(TagKey<Item> tag) implements Ingredient {

    public TagIngredient {
        Objects.requireNonNull(tag, "tag");
    }
}
