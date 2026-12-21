package dev.modvoxel.api.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 不可变的方块定义，带有预先计算的、不可变的 {@link BlockState} 列表。
 *
 * <p>方块是纯粹的内容描述：坚固性、易碎性、属性和对战利品表的引用。模拟内核从不硬编码具体的方块；所有方块都源自模组。</p>
 */
public final class Block {

    /** 每个方块的状态上限，保持调色板和状态空间成本可预测。 */
    public static final int MAX_STATES = 4096;

    private final BlockSettings settings;
    private final List<BlockProperty<?>> properties;
    private final Map<String, BlockProperty<?>> propertiesByName;
    private final IdentityHashMap<BlockProperty<?>, Integer> propertyIndices = new IdentityHashMap<>();
    private final int[] propertyStrides;
    private final List<BlockState> states;
    private final BlockState defaultState;

    public Block(BlockSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.properties = settings.properties();
        Map<String, BlockProperty<?>> byName = new LinkedHashMap<>();
        for (int index = 0; index < properties.size(); index++) {
            BlockProperty<?> property = properties.get(index);
            byName.put(property.name(), property);
            propertyIndices.put(property, index);
        }
        this.propertiesByName = Collections.unmodifiableMap(byName);
        int[] strides = new int[properties.size()];
        int stride = 1;
        for (int index = properties.size() - 1; index >= 0; index--) {
            strides[index] = stride;
            stride = Math.multiplyExact(stride, properties.get(index).values().size());
        }
        this.propertyStrides = strides;

        List<BlockState> generated = new ArrayList<>();
        Map<String, Object> current = new LinkedHashMap<>();
        generateStates(0, current, generated);
        this.states = Collections.unmodifiableList(generated);

        BlockState foundDefault = null;
        for (BlockState state : states) {
            boolean matchesDefault = true;
            for (BlockProperty<?> property : properties) {
                if (!property.defaultValue().equals(state.values().get(property.name()))) {
                    matchesDefault = false;
                    break;
                }
            }
            if (matchesDefault) {
                foundDefault = state;
                break;
            }
        }
        if (foundDefault == null) {
            throw new IllegalStateException("Block does not contain a state with all default property values");
        }
        this.defaultState = foundDefault;
    }

    private void generateStates(int propertyIndex, Map<String, Object> current, List<BlockState> output) {
        if (propertyIndex == properties.size()) {
            int variantIndex = output.size();
            output.add(new BlockState(this, current, variantIndex));
            return;
        }
        BlockProperty<?> property = properties.get(propertyIndex);
        for (Object value : property.values()) {
            current.put(property.name(), value);
            generateStates(propertyIndex + 1, current, output);
        }
        current.remove(property.name());
    }

    public BlockSettings settings() {
        return settings;
    }

    /** 此方块的所有状态均按确定性生成顺序排列。 */
    public List<BlockState> states() {
        return states;
    }

    /** 返回状态，其中每个属性都有其声明的默认值。 */
    public BlockState defaultState() {
        return defaultState;
    }

    public List<BlockProperty<?>> properties() {
        return properties;
    }

    public Optional<BlockProperty<?>> property(String name) {
        return Optional.ofNullable(propertyOrNull(name));
    }

    /** 方块-状态热路径使用的免分配属性查找。 */
    BlockProperty<?> propertyOrNull(String name) {
        Objects.requireNonNull(name, "name");
        return propertiesByName.get(name);
    }

    public boolean hasProperty(String name) {
        return propertiesByName.containsKey(name);
    }

    /**
     * 返回此方块的规范状态，并替换一个属性。状态列表是按属性声明顺序的笛卡尔积，因此可以通过预先计算的属性步长来调整变体索引，而无需分配中间映射。
     */
    @SuppressWarnings("unchecked")
    <T> BlockState withProperty(BlockState base, BlockProperty<T> property, T value) {
        Objects.requireNonNull(property, "property");
        Objects.requireNonNull(value, "value");
        Integer cachedIndex = propertyIndices.get(property);
        int propertyIndex = cachedIndex != null ? cachedIndex : -1;
        if (propertyIndex < 0) {
            for (int index = 0; index < properties.size(); index++) {
                if (properties.get(index).name().equals(property.name())) {
                    propertyIndex = index;
                    break;
                }
            }
        }
        if (propertyIndex < 0) {
            throw new IllegalArgumentException("Block has no property '" + property.name() + "'");
        }
        BlockProperty<?> declared = properties.get(propertyIndex);
        if (!declared.valueType().equals(property.valueType())) {
            throw new IllegalArgumentException(
                    "Property '" + property.name() + "' has type " + property.valueType().getName()
                            + " on the block but " + declared.valueType().getName() + " on the query");
        }
        int newValueIndex = ((BlockProperty<T>) declared).indexOfValue(value);
        if (newValueIndex < 0) {
            throw new IllegalArgumentException(
                    "Value '" + value + "' is not allowed for block property '" + property.name() + "'");
        }
        Object oldValue = base.values().get(declared.name());
        int oldValueIndex = declared.indexOfValue(oldValue);
        if (oldValueIndex < 0) {
            throw new IllegalStateException("State does not contain a valid value for property '"
                    + declared.name() + "'");
        }
        int newVariant = base.variantIndex() + (newValueIndex - oldValueIndex) * propertyStrides[propertyIndex];
        return states.get(newVariant);
    }

    /**
     * 按变体索引返回状态。
     *
     * @throws IndexOutOfBoundsException 如果索引在 {@code [0, states().size())} 之外
     */
    public BlockState state(int variantIndex) {
        if (variantIndex < 0 || variantIndex >= states.size()) {
            throw new IndexOutOfBoundsException(
                    "Block state index " + variantIndex + " outside [0, " + states.size() + ")");
        }
        return states.get(variantIndex);
    }

    /** 返回与所有提供的值匹配的状态，默认情况下具有未指定的属性。 */
    public BlockState stateWith(Map<String, Object> overrides) {
        Objects.requireNonNull(overrides, "overrides");
        Map<String, Object> values = new LinkedHashMap<>();
        for (BlockProperty<?> property : properties) {
            String name = property.name();
            Object value = overrides.containsKey(name) ? overrides.get(name) : property.defaultValue();
            if (!property.values().contains(value)) {
                throw new IllegalArgumentException(
                        "Value '" + value + "' is not allowed for property '" + name + "'");
            }
            values.put(name, value);
        }
        for (String name : overrides.keySet()) {
            if (!propertiesByName.containsKey(name)) {
                throw new IllegalArgumentException("Block has no property '" + name + "'");
            }
        }
        int index = indexOfValues(values);
        return states.get(index);
    }

    private int indexOfValues(Map<String, Object> values) {
        int index = 0;
        for (BlockProperty<?> property : properties) {
            Object value = values.get(property.name());
            int valueIndex = property.values().indexOf(value);
            if (valueIndex < 0) {
                throw new IllegalArgumentException(
                        "Value '" + value + "' is not allowed for property '" + property.name() + "'");
            }
            index = index * property.values().size() + valueIndex;
        }
        return index;
    }

    @Override
    public String toString() {
        return "Block" + settings;
    }
}
