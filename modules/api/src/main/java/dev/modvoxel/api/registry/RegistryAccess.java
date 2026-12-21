package dev.modvoxel.api.registry;

import dev.modvoxel.api.ResourceLocation;

/**
 * 所有输入内容的阅读和注册视图注册表。
 *
 * <p>模组通过 {@code ModContext.registries()} 接收此接口并在初始化过程中注册内容。一旦每个模组初始化，加载器就会冻结底层注册表设置；任何后续的注册尝试都会抛出 {@link RegistryFrozenException}。</p>
 */
public interface RegistryAccess {

    /**
     * 返回类型的注册表。如果尚未创建注册表，则解冻时会返回一个空的注册表（冻结后会返回一个新的空视图，不会改变注册表集）。
     */
    <T> Registry<T> registry(RegistryType<T> type);

    /**
     * 在位置下注册一个值。
     *
     * @throws RegistryFrozenException 如果注册表集合被冻结
     * @throws DuplicateRegistrationException 如果位置或值实例已注册
     */
    <T> RegistryKey<T> register(RegistryType<T> type, ResourceLocation location, T value);

    /** 方便重载接受原始命名空间和路径字符串。 */
    default <T> RegistryKey<T> register(RegistryType<T> type, String namespace, String path, T value) {
        return register(type, ResourceLocation.of(namespace, path), value);
    }

    /** 返回与此注册表集关联的标签存储。 */
    TagRegistry tags();

    /** 一旦注册和标签绑定被冻结，返回 true。 */
    boolean isFrozen();
}
