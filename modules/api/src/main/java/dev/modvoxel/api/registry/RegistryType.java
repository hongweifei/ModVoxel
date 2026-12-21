package dev.modvoxel.api.registry;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 描述一种类型的注册表的标记，例如方块或物品注册表。
 *
 * <p>令牌故意与 {@link RegistryKey} 分开：类型命名一个集合，而键命名集合中的一个条目。模组通常使用 {@link Registries} 中的常量，无需创建新的标记。</p>
 *
 * @param <T> 存储在注册表中的元素类型
 */
public record RegistryType<T>(ResourceLocation id) {

    public RegistryType {
        Objects.requireNonNull(id, "id");
    }

    public static <T> RegistryType<T> of(ResourceLocation id) {
        return new RegistryType<>(id);
    }

    public static <T> RegistryType<T> of(String namespace, String path) {
        return new RegistryType<>(ResourceLocation.of(namespace, path));
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
