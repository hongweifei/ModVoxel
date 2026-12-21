package dev.modvoxel.client.ui;

import java.util.Objects;

/** 水平+垂直锚定用于叠加、HUD 元素和上下文放置。 */
public record UiAnchor(Axis horizontal, Axis vertical) {

    public enum Axis {
        START,
        CENTER,
        END
    }

    public static final UiAnchor TOP_LEFT = new UiAnchor(Axis.START, Axis.START);
    public static final UiAnchor TOP_CENTER = new UiAnchor(Axis.CENTER, Axis.START);
    public static final UiAnchor TOP_RIGHT = new UiAnchor(Axis.END, Axis.START);
    public static final UiAnchor CENTER = new UiAnchor(Axis.CENTER, Axis.CENTER);
    public static final UiAnchor BOTTOM_LEFT = new UiAnchor(Axis.START, Axis.END);
    public static final UiAnchor BOTTOM_CENTER = new UiAnchor(Axis.CENTER, Axis.END);
    public static final UiAnchor BOTTOM_RIGHT = new UiAnchor(Axis.END, Axis.END);

    public UiAnchor {
        Objects.requireNonNull(horizontal, "horizontal");
        Objects.requireNonNull(vertical, "vertical");
    }

    public static UiAnchor parse(String value) {
        Objects.requireNonNull(value, "value");
        return switch (value.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "top-left", "top_left" -> TOP_LEFT;
            case "top-center", "top_center" -> TOP_CENTER;
            case "top-right", "top_right" -> TOP_RIGHT;
            case "center" -> CENTER;
            case "bottom-left", "bottom_left" -> BOTTOM_LEFT;
            case "bottom-center", "bottom_center" -> BOTTOM_CENTER;
            case "bottom-right", "bottom_right" -> BOTTOM_RIGHT;
            default -> throw new IllegalArgumentException("Unknown anchor '" + value + "'");
        };
    }
}
