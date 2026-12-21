package dev.modvoxel.client.ui;

import java.util.Objects;

/**
 * UI 虚拟单位中的不可变矩形（左上角原点）。UI 框架对所有布局使用虚拟单位，并且仅在绘制时到 {@link UiViewport} 转换为帧缓冲区像素。
 */
public record UiRect(float x, float y, float width, float height) {

    public static final UiRect EMPTY = new UiRect(0.0f, 0.0f, 0.0f, 0.0f);

    public UiRect {
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(width) || !Float.isFinite(height)) {
            throw new IllegalArgumentException("Rect values must be finite");
        }
        if (width < 0.0f) {
            width = 0.0f;
        }
        if (height < 0.0f) {
            height = 0.0f;
        }
    }

    public static UiRect of(float x, float y, float width, float height) {
        return new UiRect(x, y, width, height);
    }

    public static UiRect fromBounds(float x0, float y0, float x1, float y1) {
        return new UiRect(Math.min(x0, x1), Math.min(y0, y1),
                Math.abs(x1 - x0), Math.abs(y1 - y0));
    }

    public static UiRect anchored(float anchorX, float anchorY, float width, float height, UiAnchor anchor) {
        Objects.requireNonNull(anchor, "anchor");
        float x = switch (anchor.horizontal()) {
            case START -> anchorX;
            case CENTER -> anchorX - width * 0.5f;
            case END -> anchorX - width;
        };
        float y = switch (anchor.vertical()) {
            case START -> anchorY;
            case CENTER -> anchorY - height * 0.5f;
            case END -> anchorY - height;
        };
        return new UiRect(x, y, width, height);
    }

    public float x1() {
        return x + width;
    }

    public float y1() {
        return y + height;
    }

    public float centerX() {
        return x + width * 0.5f;
    }

    public float centerY() {
        return y + height * 0.5f;
    }

    public boolean isEmpty() {
        return width <= 0.0f || height <= 0.0f;
    }

    public boolean contains(float px, float py) {
        return px >= x && py >= y && px < x1() && py < y1();
    }

    public boolean contains(UiRect other) {
        Objects.requireNonNull(other, "other");
        return other.x >= x && other.y >= y && other.x1() <= x1() && other.y1() <= y1();
    }

    public boolean intersects(UiRect other) {
        Objects.requireNonNull(other, "other");
        return other.x < x1() && other.x1() > x && other.y < y1() && other.y1() > y;
    }

    public UiRect inset(float amount) {
        return new UiRect(x + amount, y + amount, Math.max(0.0f, width - amount * 2.0f),
                Math.max(0.0f, height - amount * 2.0f));
    }

    public UiRect inset(UiInsets insets) {
        Objects.requireNonNull(insets, "insets");
        return new UiRect(x + insets.left(), y + insets.top(),
                Math.max(0.0f, width - insets.horizontal()), Math.max(0.0f, height - insets.vertical()));
    }

    public UiRect outset(UiInsets insets) {
        Objects.requireNonNull(insets, "insets");
        return new UiRect(x - insets.left(), y - insets.top(),
                width + insets.horizontal(), height + insets.vertical());
    }

    public UiRect translated(float dx, float dy) {
        return new UiRect(x + dx, y + dy, width, height);
    }

    public UiRect intersect(UiRect other) {
        Objects.requireNonNull(other, "other");
        float nx0 = Math.max(x, other.x);
        float ny0 = Math.max(y, other.y);
        float nx1 = Math.min(x1(), other.x1());
        float ny1 = Math.min(y1(), other.y1());
        if (nx1 <= nx0 || ny1 <= ny0) {
            return EMPTY;
        }
        return new UiRect(nx0, ny0, nx1 - nx0, ny1 - ny0);
    }

    public UiRect union(UiRect other) {
        Objects.requireNonNull(other, "other");
        if (isEmpty()) {
            return other;
        }
        if (other.isEmpty()) {
            return this;
        }
        float nx0 = Math.min(x, other.x);
        float ny0 = Math.min(y, other.y);
        float nx1 = Math.max(x1(), other.x1());
        float ny1 = Math.max(y1(), other.y1());
        return new UiRect(nx0, ny0, nx1 - nx0, ny1 - ny0);
    }

    public UiRect withPosition(float newX, float newY) {
        return new UiRect(newX, newY, width, height);
    }

    public UiRect withSize(float newWidth, float newHeight) {
        return new UiRect(x, y, newWidth, newHeight);
    }
}
