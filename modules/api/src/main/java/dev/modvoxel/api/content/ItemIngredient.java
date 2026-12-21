package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 任何注册表 id 位于 {@code items} 中的物品都满足该成分。
 *
 * @param items 接受的物品标识符的非空集
 */
public record ItemIngredient(Set<ResourceLocation> items) implements Ingredient {

    public ItemIngredient {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("ItemIngredient must accept at least one item");
        }
        LinkedHashSet<ResourceLocation> copy = new LinkedHashSet<>();
        for (ResourceLocation item : items) {
            if (item == null) {
                throw new IllegalArgumentException("ItemIngredient must not contain null items");
            }
            copy.add(item);
        }
        items = Collections.unmodifiableSet(copy);
    }

    public static ItemIngredient of(ResourceLocation... items) {
        return new ItemIngredient(new LinkedHashSet<>(Arrays.asList(items)));
    }

    public static ItemIngredient of(Collection<ResourceLocation> items) {
        return new ItemIngredient(new LinkedHashSet<>(items));
    }

    public List<ResourceLocation> orderedItems() {
        return List.copyOf(items);
    }
}
