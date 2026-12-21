package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;

import java.util.Objects;

/**
 * 事件监听器的小型类型属性访问助手，通过属性名称改变方块状态，而不持有对方块声明的属性对象的引用。
 */
public final class BlockStateHelper {

    private BlockStateHelper() {
    }

    public static boolean has(BlockState state, String propertyName) {
        return Objects.requireNonNull(state, "state").block().hasProperty(propertyName);
    }

    public static Object value(BlockState state, String propertyName) {
        Objects.requireNonNull(state, "state");
        BlockProperty<?> property = state.block().property(propertyName).orElseThrow(
                () -> new IllegalArgumentException("Block " + state.block() + " has no property '" + propertyName + "'"));
        return state.values().get(propertyName);
    }

    /** 返回相同方块的状态，但替换了一个属性；如果缺失，则返回原始状态。 */
    public static BlockState with(BlockState state, String propertyName, Object value) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(value, "value");
        BlockProperty<?> property = state.block().property(propertyName).orElseThrow(
                () -> new IllegalArgumentException("Block " + state.block() + " has no property '" + propertyName + "'"));
        return withTyped(state, property, value);
    }

    /** 当属性存在时返回新的状态，否则返回原始的状态不变。 */
    public static BlockState withIfPresent(BlockState state, String propertyName, Object value) {
        if (!has(state, propertyName)) {
            return state;
        }
        return with(state, propertyName, value);
    }

    @SuppressWarnings("unchecked")
    private static <T> BlockState withTyped(BlockState state, BlockProperty<T> property, Object value) {
        if (!property.allows((T) value)) {
            throw new IllegalArgumentException(
                    "Value '" + value + "' is not allowed for block property '" + property.name() + "'");
        }
        return state.with(property, (T) value);
    }
}
