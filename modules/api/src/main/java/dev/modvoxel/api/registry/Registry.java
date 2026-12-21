package dev.modvoxel.api.registry;

import dev.modvoxel.api.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 一个 {@link RegistryType} 的所有条目的键入、插入顺序视图。
 *
 * <p>在拥有 {@link GameRegistry} 被冻结之前，注册表只能通过 {@link RegistryAccess} 可变。冻结后，只要没有线程改变注册表（冻结防护可以防止），多线程的读取是安全的。该类本身不添加每次调用同步；出版物由 {@link GameRegistry#freeze()} 建立。</p>
 *
 * @param <T> 元素类型
 */
public final class Registry<T> {

    private final RegistryType<T> type;
    private final LinkedHashMap<ResourceLocation, T> byLocation = new LinkedHashMap<>();
    private final IdentityHashMap<T, RegistryKey<T>> keyByValue = new IdentityHashMap<>();

    Registry(RegistryType<T> type) {
        this.type = Objects.requireNonNull(type, "type");
    }

    public RegistryType<T> type() {
        return type;
    }

    public int size() {
        return byLocation.size();
    }

    public boolean isEmpty() {
        return byLocation.isEmpty();
    }

    public boolean contains(ResourceLocation location) {
        return byLocation.containsKey(Objects.requireNonNull(location, "location"));
    }

    /** 如果此注册表包含给定密钥，则返回 true，验证该密钥属于此注册表类型。 */
    public boolean containsKey(RegistryKey<T> key) {
        requireKeyRegistry(key);
        return byLocation.containsKey(key.location());
    }

    public Optional<T> get(ResourceLocation location) {
        return Optional.ofNullable(byLocation.get(Objects.requireNonNull(location, "location")));
    }

    /**
     * 按键查找条目。
     *
     * @throws IllegalArgumentException 如果密钥属于不同的注册表类型
     */
    public Optional<T> get(RegistryKey<T> key) {
        requireKeyRegistry(key);
        return Optional.ofNullable(byLocation.get(key.location()));
    }

    /**
     * 按位置查找条目或因诊断异常而失败。
     *
     * @throws NoSuchElementException 如果该位置没有注册条目
     */
    public T getOrThrow(ResourceLocation location) {
        Objects.requireNonNull(location, "location");
        T value = byLocation.get(location);
        if (value == null) {
            throw new NoSuchElementException("No entry '" + location + "' registered in registry '" + type.id() + "'");
        }
        return value;
    }

    /**
     * 按键查找条目或因诊断异常而失败。
     *
     * @throws NoSuchElementException 如果钥匙所在位置没有注册任何条目
     */
    public T getOrThrow(RegistryKey<T> key) {
        requireKeyRegistry(key);
        return getOrThrow(key.location());
    }

    /**
     * 通过身份解析注册实例的密钥。
     *
     * <p>使用身份是为了确保两个恰好相同的不同内容对象永远不会相互混淆。</p>
     */
    public Optional<RegistryKey<T>> keyOf(T value) {
        Objects.requireNonNull(value, "value");
        return Optional.ofNullable(keyByValue.get(value));
    }

    public RegistryKey<T> keyOfOrThrow(T value) {
        return keyOf(value).orElseThrow(
                () -> new NoSuchElementException("Value is not registered in registry '" + type.id() + "'"));
    }

    /** 返回注册顺序中注册值的不可修改视图。 */
    public Collection<T> values() {
        return Collections.unmodifiableCollection(byLocation.values());
    }

    /** 按注册顺序返回注册键的不可变快照。 */
    public Set<RegistryKey<T>> keys() {
        Set<RegistryKey<T>> keys = new LinkedHashSet<>();
        for (Map.Entry<ResourceLocation, T> entry : byLocation.entrySet()) {
            keys.add(new RegistryKey<>(type, entry.getKey()));
        }
        return Collections.unmodifiableSet(keys);
    }

    /** 返回注册顺序中不可变的快照注册位置。 */
    public Set<ResourceLocation> locations() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(byLocation.keySet()));
    }

    void put(ResourceLocation location, T value) {
        if (byLocation.containsKey(location)) {
            throw new DuplicateRegistrationException(
                    type.id(),
                    location,
                    "Registry '" + type.id() + "' already contains '" + location + "'");
        }
        RegistryKey<T> previousKey = keyByValue.get(value);
        if (previousKey != null) {
            throw new DuplicateRegistrationException(
                    type.id(),
                    location,
                    "Value is already registered in '" + type.id() + "' as '" + previousKey.location()
                            + "'; cannot register the same instance as '" + location + "'");
        }
        byLocation.put(location, value);
        keyByValue.put(value, new RegistryKey<>(type, location));
    }

    private void requireKeyRegistry(RegistryKey<T> key) {
        Objects.requireNonNull(key, "key");
        if (!type.equals(key.registry())) {
            throw new IllegalArgumentException(
                    "Key '" + key + "' belongs to registry '" + key.registry().id()
                            + "', not to '" + type.id() + "'");
        }
    }
}
