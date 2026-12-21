package dev.modvoxel.api.content;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * 不可变的数据组件补丁：记录要设置的值和要移除的组件类型。
 *
 * <p>补丁用于精确表达组件更新，规范化时保证同一类型不会同时出现在设置集合与移除集合中；
 * 应用顺序固定为先移除后设置。补丁中的值同样立即通过类型编解码器校验。</p>
 */
public final class DataComponentPatch {

    private static final DataComponentPatch EMPTY =
            new DataComponentPatch(Map.of(), Set.of());

    private final Map<DataComponentType<?>, Object> set;
    private final Set<DataComponentType<?>> removed;

    private DataComponentPatch(Map<DataComponentType<?>, Object> set, Set<DataComponentType<?>> removed) {
        this.set = set;
        this.removed = removed;
    }

    public static DataComponentPatch empty() {
        return EMPTY;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static DataComponentPatch of(DataComponentMap map) {
        Objects.requireNonNull(map, "map");
        if (map.isEmpty()) {
            return EMPTY;
        }
        return new DataComponentPatch(map.asMap(), Set.of());
    }

    public boolean isEmpty() {
        return set.isEmpty() && removed.isEmpty();
    }

    public Map<DataComponentType<?>, Object> setComponents() {
        return set;
    }

    public Set<DataComponentType<?>> removals() {
        return removed;
    }

    public <T> Optional<T> get(DataComponentType<T> type) {
        Objects.requireNonNull(type, "type");
        Object value = set.get(type);
        return value == null ? Optional.empty() : Optional.of(type.valueType().cast(value));
    }

    public boolean isRemoved(DataComponentType<?> type) {
        Objects.requireNonNull(type, "type");
        return removed.contains(type);
    }

    /** 合并补丁；{@code other} 中设置或移除的类型覆盖当前补丁的同一类型。 */
    public DataComponentPatch merge(DataComponentPatch other) {
        Objects.requireNonNull(other, "other");
        if (other.isEmpty()) {
            return this;
        }
        if (isEmpty()) {
            return other;
        }
        LinkedHashMap<DataComponentType<?>, Object> mergedSet = new LinkedHashMap<>(set);
        LinkedHashSet<DataComponentType<?>> mergedRemoved = new LinkedHashSet<>(removed);
        mergedSet.putAll(other.set);
        mergedRemoved.addAll(other.removed);
        for (DataComponentType<?> type : other.set.keySet()) {
            mergedRemoved.remove(type);
        }
        for (DataComponentType<?> type : other.removed) {
            mergedSet.remove(type);
        }
        return fromParts(mergedSet, mergedRemoved);
    }

    /** 将补丁应用到组件映射，返回新的规范化映射。 */
    public DataComponentMap applyTo(DataComponentMap base) {
        Objects.requireNonNull(base, "base");
        if (isEmpty()) {
            return base;
        }
        LinkedHashMap<DataComponentType<?>, Object> updated = new LinkedHashMap<>(base.asMap());
        for (DataComponentType<?> type : removed) {
            updated.remove(type);
        }
        updated.putAll(set);
        return DataComponentMap.fromEntries(updated);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof DataComponentPatch patch
                && set.equals(patch.set) && removed.equals(patch.removed);
    }

    @Override
    public int hashCode() {
        return 31 * set.hashCode() + removed.hashCode();
    }

    @Override
    public String toString() {
        return "DataComponentPatch[set=" + set + ", removed=" + removed + "]";
    }

    private static DataComponentPatch fromParts(
            Map<DataComponentType<?>, Object> set,
            Set<DataComponentType<?>> removed) {
        TreeMap<String, Map.Entry<DataComponentType<?>, Object>> sortedSet = new TreeMap<>();
        for (Map.Entry<DataComponentType<?>, Object> entry : set.entrySet()) {
            DataComponentType<?> type = Objects.requireNonNull(entry.getKey(), "component type");
            Object value = Objects.requireNonNull(entry.getValue(), "component value");
            if (removed.contains(type)) {
                throw new IllegalArgumentException(
                        "Component patch cannot both set and remove '" + type.id() + "'");
            }
            validateValue(type, value);
            sortedSet.put(type.id().toString(), entry);
        }
        if (sortedSet.size() > DataComponents.MAX_COMPONENTS_PER_STACK
                || removed.size() > DataComponents.MAX_COMPONENTS_PER_STACK) {
            throw new IllegalArgumentException("Data component patch exceeds component limit "
                    + DataComponents.MAX_COMPONENTS_PER_STACK);
        }
        LinkedHashMap<DataComponentType<?>, Object> orderedSet = new LinkedHashMap<>();
        for (Map.Entry<DataComponentType<?>, Object> entry : sortedSet.values()) {
            orderedSet.put(entry.getKey(), entry.getValue());
        }
        TreeSet<String> sortedRemoved = new TreeSet<>();
        LinkedHashMap<String, DataComponentType<?>> removedByKey = new LinkedHashMap<>();
        for (DataComponentType<?> type : removed) {
            Objects.requireNonNull(type, "removed component type");
            removedByKey.put(type.id().toString(), type);
            sortedRemoved.add(type.id().toString());
        }
        LinkedHashSet<DataComponentType<?>> orderedRemoved = new LinkedHashSet<>();
        for (String key : sortedRemoved) {
            orderedRemoved.add(removedByKey.get(key));
        }
        if (orderedSet.isEmpty() && orderedRemoved.isEmpty()) {
            return EMPTY;
        }
        return new DataComponentPatch(
                Collections.unmodifiableMap(orderedSet),
                Collections.unmodifiableSet(orderedRemoved));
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

    /** {@link DataComponentPatch} 的构建器。 */
    public static final class Builder {

        private final LinkedHashMap<DataComponentType<?>, Object> set = new LinkedHashMap<>();
        private final LinkedHashSet<DataComponentType<?>> removed = new LinkedHashSet<>();

        private Builder() {
        }

        public <T> Builder put(DataComponentType<T> type, T value) {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(value, "value");
            set.put(type, value);
            removed.remove(type);
            return this;
        }

        public Builder remove(DataComponentType<?> type) {
            Objects.requireNonNull(type, "type");
            set.remove(type);
            removed.add(type);
            return this;
        }

        public DataComponentPatch build() {
            return fromParts(set, removed);
        }
    }
}
