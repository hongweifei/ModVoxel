package dev.modvoxel.api.registry;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 一个注册值的完全限定身份：其注册表类型及其位置。
 *
 * @param <T> 存储在注册表中的元素类型
 */
public record RegistryKey<T>(RegistryType<T> registry, ResourceLocation location) {

    public RegistryKey {
        Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(location, "location");
    }

    public static <T> RegistryKey<T> of(RegistryType<T> registry, ResourceLocation location) {
        return new RegistryKey<>(registry, location);
    }

    public static <T> RegistryKey<T> of(RegistryType<T> registry, String namespace, String path) {
        return new RegistryKey<>(registry, ResourceLocation.of(namespace, path));
    }

    @Override
    public String toString() {
        return registry.id() + "/" + location;
    }
}
