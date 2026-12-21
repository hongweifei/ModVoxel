package dev.modvoxel.mods.base;

import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Direction;

import java.util.Locale;

/** 按属性名读取/写入方块状态的共享严格助手，供基础红石元件与通用模组方块行为使用。 */
final class RedstoneState {

    private RedstoneState() {
    }

    static boolean bool(BlockState state, String name, boolean fallback) {
        Object value = state.values().get(name);
        return value instanceof Boolean bool ? bool : fallback;
    }

    static int integer(BlockState state, String name, int fallback) {
        Object value = state.values().get(name);
        return value instanceof Integer number ? number : fallback;
    }

    static String text(BlockState state, String name, String fallback) {
        Object value = state.values().get(name);
        return value == null ? fallback : String.valueOf(value).toLowerCase(Locale.ROOT);
    }

    static Direction direction(BlockState state, String name, Direction fallback) {
        Object value = state.values().get(name);
        if (value instanceof Direction direction) {
            return direction;
        }
        if (value != null) {
            try {
                return Direction.valueOf(String.valueOf(value).toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    static boolean has(BlockState state, String name) {
        return state.values().containsKey(name);
    }

    @SuppressWarnings("unchecked")
    static BlockState with(BlockState state, String name, Object value) {
        BlockProperty<Object> property = (BlockProperty<Object>) state.block().property(name)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Block " + state.block() + " has no property '" + name + "'"));
        return state.with(property, value);
    }

    static BlockState withIfChanged(BlockState state, String name, Object value) {
        if (!state.values().containsKey(name)) {
            return state;
        }
        Object current = state.values().get(name);
        return current != null && current.equals(value) ? state : with(state, name, value);
    }

    static Direction[] horizontal() {
        return new Direction[] {
                Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
        };
    }
}
