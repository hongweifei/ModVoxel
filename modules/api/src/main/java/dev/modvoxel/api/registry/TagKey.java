package dev.modvoxel.api.registry;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 注册表附加到注册表类型的标签系列的键，例如物品注册表上的 {@code modvoxel.base:planks}。
 *
 * @param <T> 标记的元素类型注册表
 */
public record TagKey<T>(RegistryType<T> registry, ResourceLocation location) {

    public TagKey {
        Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(location, "location");
    }

    public static <T> TagKey<T> of(RegistryType<T> registry, ResourceLocation location) {
        return new TagKey<>(registry, location);
    }

    public static <T> TagKey<T> of(RegistryType<T> registry, String namespace, String path) {
        return new TagKey<>(registry, ResourceLocation.of(namespace, path));
    }

    @Override
    public String toString() {
        return "#" + registry.id() + "/" + location;
    }
}
