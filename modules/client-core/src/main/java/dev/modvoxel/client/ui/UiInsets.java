package dev.modvoxel.client.ui;

/** UI 虚拟单元中的不可变边缘插入（上、右、下、左）。 */
public record UiInsets(float top, float right, float bottom, float left) {

    public static final UiInsets ZERO = new UiInsets(0.0f, 0.0f, 0.0f, 0.0f);

    public UiInsets {
        if (!Float.isFinite(top) || !Float.isFinite(right) || !Float.isFinite(bottom) || !Float.isFinite(left)) {
            throw new IllegalArgumentException("Insets must be finite");
        }
        top = Math.max(0.0f, top);
        right = Math.max(0.0f, right);
        bottom = Math.max(0.0f, bottom);
        left = Math.max(0.0f, left);
    }

    public static UiInsets all(float value) {
        return new UiInsets(value, value, value, value);
    }

    public static UiInsets symmetric(float horizontal, float vertical) {
        return new UiInsets(vertical, horizontal, vertical, horizontal);
    }

    public float horizontal() {
        return left + right;
    }

    public float vertical() {
        return top + bottom;
    }

    public UiInsets plus(UiInsets other) {
        return new UiInsets(top + other.top, right + other.right, bottom + other.bottom, left + other.left);
    }

    public UiInsets withTop(float value) {
        return new UiInsets(value, right, bottom, left);
    }
}
