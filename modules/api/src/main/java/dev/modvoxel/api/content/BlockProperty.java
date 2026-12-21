package dev.modvoxel.api.content;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 类型属性可以在方块的状态之间变化。
 *
 * <p>属性是不可变的值。方块的状态是其属性值的笛卡尔积，因此值的数量是有限的（每个属性最多 64 个，每个方块总共最多 4096 个状态）。</p>
 *
 * @param <T> 属性的值类型
 */
public final class BlockProperty<T> {

    private static final Pattern NAME_PATTERN = Pattern.compile("[a-z][a-z0-9_]{0,31}");
    private static final int MAX_VALUES = 64;

    private final String name;
    private final Class<T> valueType;
    private final List<T> values;
    private final T defaultValue;
    private final IdentityHashMap<Object, Integer> valueIndices = new IdentityHashMap<>();

    private BlockProperty(String name, Class<T> valueType, List<T> values, T defaultValue) {
        if (name == null || !NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException(
                    "Invalid block property name '" + name + "': must match " + NAME_PATTERN.pattern());
        }
        Objects.requireNonNull(valueType, "valueType");
        Objects.requireNonNull(values, "values");
        if (values.isEmpty()) {
            throw new IllegalArgumentException("Block property '" + name + "' must allow at least one value");
        }
        if (values.size() > MAX_VALUES) {
            throw new IllegalArgumentException(
                    "Block property '" + name + "' has " + values.size() + " values; maximum is " + MAX_VALUES);
        }
        Set<T> distinct = new LinkedHashSet<>();
        for (T value : values) {
            if (value == null) {
                throw new IllegalArgumentException("Block property '" + name + "' contains a null value");
            }
            if (!valueType.isInstance(value)) {
                throw new IllegalArgumentException(
                        "Block property '" + name + "' value '" + value + "' is not a " + valueType.getSimpleName());
            }
            if (!distinct.add(value)) {
                throw new IllegalArgumentException("Block property '" + name + "' contains duplicate value '" + value + "'");
            }
        }
        if (defaultValue == null || !distinct.contains(defaultValue)) {
            throw new IllegalArgumentException(
                    "Default value '" + defaultValue + "' is not allowed by block property '" + name + "'");
        }
        this.name = name;
        this.valueType = valueType;
        this.values = List.copyOf(values);
        this.defaultValue = defaultValue;
        for (int index = 0; index < this.values.size(); index++) {
            valueIndices.put(this.values.get(index), index);
        }
    }

    public static BlockProperty<Boolean> bool(String name) {
        return bool(name, false);
    }

    public static BlockProperty<Boolean> bool(String name, boolean defaultValue) {
        return new BlockProperty<>(name, Boolean.class, List.of(Boolean.FALSE, Boolean.TRUE), defaultValue);
    }

    /** 创建一个覆盖 {@code [minInclusive, maxInclusive]} 的整数属性；跨度限制为 63。 */
    public static BlockProperty<Integer> integer(String name, int minInclusive, int maxInclusive, int defaultValue) {
        if (minInclusive > maxInclusive) {
            throw new IllegalArgumentException(
                    "Integer property '" + name + "' has min " + minInclusive + " greater than max " + maxInclusive);
        }
        long span = (long) maxInclusive - (long) minInclusive;
        if (span >= MAX_VALUES) {
            throw new IllegalArgumentException(
                    "Integer property '" + name + "' spans " + (span + 1) + " values; maximum is " + MAX_VALUES);
        }
        List<Integer> values = new ArrayList<>((int) span + 1);
        for (int value = minInclusive; value <= maxInclusive; value++) {
            values.add(value);
        }
        return new BlockProperty<>(name, Integer.class, values, defaultValue);
    }

    public static <E extends Enum<E>> BlockProperty<E> enumOf(String name, Class<E> enumType, E defaultValue) {
        Objects.requireNonNull(enumType, "enumType");
        E[] constants = enumType.getEnumConstants();
        if (constants == null) {
            throw new IllegalArgumentException(enumType.getName() + " is not an enum type");
        }
        List<E> values = Arrays.asList(constants);
        return new BlockProperty<>(name, enumType, values, defaultValue);
    }

    public static <T> BlockProperty<T> of(String name, Class<T> valueType, List<T> allowedValues, T defaultValue) {
        return new BlockProperty<>(name, valueType, allowedValues, defaultValue);
    }

    public String name() {
        return name;
    }

    public Class<T> valueType() {
        return valueType;
    }

    /** 声明顺序中允许的值。 */
    public List<T> values() {
        return values;
    }

    public T defaultValue() {
        return defaultValue;
    }

    public boolean allows(T value) {
        return valueIndices.containsKey(value) || values.contains(value);
    }

    /** 具有身份快速路径和相等回退功能的无分配值索引查找。 */
    int indexOfValue(Object value) {
        Integer index = valueIndices.get(value);
        return index != null ? index : values.indexOf(value);
    }

    public Optional<Integer> indexOf(T value) {
        int index = values.indexOf(value);
        return index < 0 ? Optional.empty() : Optional.of(index);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BlockProperty<?> property
                && name.equals(property.name)
                && valueType.equals(property.valueType)
                && values.equals(property.values)
                && defaultValue.equals(property.defaultValue);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, valueType, values, defaultValue);
    }

    @Override
    public String toString() {
        return "BlockProperty[" + name + "=" + values + ", default=" + defaultValue + "]";
    }
}
