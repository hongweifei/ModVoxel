package dev.modvoxel.api.content;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * 不可变、规范化且按组件类型 id 确定性排序的数据组件映射。
 *
 * <p>映射最多包含 {@link DataComponents#MAX_COMPONENTS_PER_STACK} 个组件。写入、合并和构建
 * 都会立即通过组件类型的编解码器校验值；空映射规范化为 {@link #empty()}。</p>
 */
public final class DataComponentMap {

    private static final DataComponentMap EMPTY = new DataComponentMap(Map.of());

    private final Map<DataComponentType<?>, Object> components;

    private DataComponentMap(Map<DataComponentType<?>, Object> components) {
        this.components = components;
    }

    public static DataComponentMap empty() {
        return EMPTY;
    }

    public static Builder builder() {
        return new Builder();
    }

    public boolean isEmpty() {
        return components.isEmpty();
    }

    public int size() {
        return components.size();
    }

    public <T> Optional<T> get(DataComponentType<T> type) {
        Objects.requireNonNull(type, "type");
        Object value = components.get(type);
        return value == null ? Optional.empty() : Optional.of(type.valueType().cast(value));
    }

    public <T> T getOrDefault(DataComponentType<T> type, T defaultValue) {
        Objects.requireNonNull(defaultValue, "defaultValue");
        return get(type).orElse(defaultValue);
    }

    public boolean contains(DataComponentType<?> type) {
        Objects.requireNonNull(type, "type");
        return components.containsKey(type);
    }

    /** 返回替换或新增一个组件后的新映射。 */
    public <T> DataComponentMap with(DataComponentType<T> type, T value) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(value, "value");
        type.encode(value);
        if (value.equals(components.get(type))) {
            return this;
        }
        LinkedHashMap<DataComponentType<?>, Object> updated = new LinkedHashMap<>(sortedEntries(components));
        updated.put(type, value);
        return fromEntries(updated);
    }

    /** 返回移除指定组件后的新映射；组件不存在时返回自身。 */
    public DataComponentMap without(DataComponentType<?> type) {
        Objects.requireNonNull(type, "type");
        if (!components.containsKey(type)) {
            return this;
        }
        LinkedHashMap<DataComponentType<?>, Object> updated = new LinkedHashMap<>(sortedEntries(components));
        updated.remove(type);
        return fromEntries(updated);
    }

    /** 合并两个组件映射；{@code other} 中同名组件覆盖当前值。 */
    public DataComponentMap merge(DataComponentMap other) {
        Objects.requireNonNull(other, "other");
        if (other.isEmpty()) {
            return this;
        }
        if (isEmpty()) {
            return other;
        }
        LinkedHashMap<DataComponentType<?>, Object> updated = new LinkedHashMap<>(sortedEntries(components));
        updated.putAll(other.components);
        return fromEntries(updated);
    }

    /** 返回按组件类型 id 排序的不可变视图。 */
    public Map<DataComponentType<?>, Object> asMap() {
        return components;
    }

    /** 返回稳定的组件类型集合。 */
    public Set<DataComponentType<?>> types() {
        return components.keySet();
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof DataComponentMap map && components.equals(map.components);
    }

    @Override
    public int hashCode() {
        return components.hashCode();
    }

    @Override
    public String toString() {
        return "DataComponentMap" + components;
    }

    static DataComponentMap fromEntries(Map<DataComponentType<?>, Object> entries) {
        if (entries.isEmpty()) {
            return EMPTY;
        }
        if (entries.size() > DataComponents.MAX_COMPONENTS_PER_STACK) {
            throw new IllegalArgumentException(
                    "Data component count " + entries.size()
                            + " exceeds limit " + DataComponents.MAX_COMPONENTS_PER_STACK);
        }
        TreeMap<String, Map.Entry<DataComponentType<?>, Object>> sorted = new TreeMap<>();
        for (Map.Entry<DataComponentType<?>, Object> entry : entries.entrySet()) {
            DataComponentType<?> type = Objects.requireNonNull(entry.getKey(), "component type");
            Object value = Objects.requireNonNull(entry.getValue(), "component value");
            validateValue(type, value);
            if (sorted.put(type.id().toString(), entry) != null) {
                throw new IllegalArgumentException(
                        "Duplicate data component type '" + type.id() + "'");
            }
        }
        LinkedHashMap<DataComponentType<?>, Object> ordered = new LinkedHashMap<>();
        for (Map.Entry<DataComponentType<?>, Object> entry : sorted.values()) {
            ordered.put(entry.getKey(), entry.getValue());
        }
        return new DataComponentMap(Collections.unmodifiableMap(ordered));
    }

    private static Map<DataComponentType<?>, Object> sortedEntries(
            Map<DataComponentType<?>, Object> entries) {
        TreeMap<String, Map.Entry<DataComponentType<?>, Object>> sorted = new TreeMap<>();
        for (Map.Entry<DataComponentType<?>, Object> entry : entries.entrySet()) {
            sorted.put(entry.getKey().id().toString(), entry);
        }
        LinkedHashMap<DataComponentType<?>, Object> ordered = new LinkedHashMap<>();
        for (Map.Entry<DataComponentType<?>, Object> entry : sorted.values()) {
            ordered.put(entry.getKey(), entry.getValue());
        }
        return ordered;
    }

    @SuppressWarnings("unchecked")
    private static <T> void validateValue(DataComponentType<T> type, Object value) {
        if (!type.valueType().isInstance(value)) {
            throw new IllegalArgumentException(
                    "Value for data component '" + type.id() + "' must be "
                            + type.valueType().getName() + ", got " + value.getClass().getName());
        }
        type.encode((T) value);
    }

    /** {@link DataComponentMap} 的构建器。 */
    public static final class Builder {

        private final LinkedHashMap<DataComponentType<?>, Object> entries = new LinkedHashMap<>();

        private Builder() {
        }

        public <T> Builder put(DataComponentType<T> type, T value) {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(value, "value");
            entries.put(type, value);
            return this;
        }

        public Builder remove(DataComponentType<?> type) {
            Objects.requireNonNull(type, "type");
            entries.remove(type);
            return this;
        }

        public DataComponentMap build() {
            return fromEntries(entries);
        }
    }
}
