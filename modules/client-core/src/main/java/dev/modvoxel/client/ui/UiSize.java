package dev.modvoxel.client.ui;

/** 以虚拟 UI 单位表示的宽度/高度对。 */
public record UiSize(float width, float height) {

    public static final UiSize ZERO = new UiSize(0.0f, 0.0f);

    public UiSize {
        if (!Float.isFinite(width) || !Float.isFinite(height) || width < 0.0f || height < 0.0f) {
            throw new IllegalArgumentException("Size must be finite and non-negative");
        }
    }

    public UiSize plus(UiSize other) {
        return new UiSize(width + other.width, height + other.height);
    }

    public UiSize max(UiSize other) {
        return new UiSize(Math.max(width, other.width), Math.max(height, other.height));
    }
}
