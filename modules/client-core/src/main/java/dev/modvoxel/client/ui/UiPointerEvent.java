package dev.modvoxel.client.ui;

import java.util.Objects;

/**
 * 虚拟 UI 单位中的指针事件。{@code wheel} 是 {@link Type#WHEEL} 的带符号轮增量（正向上滚动内容/上一个物品）。{@code button} 是 {@link Button#NONE} 移动和轮子事件。
 */
public record UiPointerEvent(
        Type type,
        float x,
        float y,
        Button button,
        float wheel,
        boolean shift,
        boolean ctrl,
        boolean alt) {

    public enum Type {
        MOVE,
        PRESS,
        RELEASE,
        WHEEL
    }

    public enum Button {
        NONE,
        LEFT,
        RIGHT,
        MIDDLE
    }

    public UiPointerEvent {
        Objects.requireNonNull(type, "type");
        button = button == null ? Button.NONE : button;
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(wheel)) {
            throw new IllegalArgumentException("Pointer coordinates and wheel delta must be finite");
        }
    }

    public static UiPointerEvent move(float x, float y, boolean shift, boolean ctrl, boolean alt) {
        return new UiPointerEvent(Type.MOVE, x, y, Button.NONE, 0.0f, shift, ctrl, alt);
    }

    public static UiPointerEvent press(float x, float y, Button button, boolean shift, boolean ctrl, boolean alt) {
        return new UiPointerEvent(Type.PRESS, x, y, button, 0.0f, shift, ctrl, alt);
    }

    public static UiPointerEvent release(float x, float y, Button button, boolean shift, boolean ctrl, boolean alt) {
        return new UiPointerEvent(Type.RELEASE, x, y, button, 0.0f, shift, ctrl, alt);
    }

    public static UiPointerEvent wheel(float x, float y, float delta, boolean shift, boolean ctrl, boolean alt) {
        return new UiPointerEvent(Type.WHEEL, x, y, Button.NONE, delta, shift, ctrl, alt);
    }
}
