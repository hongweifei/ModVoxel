package dev.modvoxel.client.ui;

import java.util.Objects;

/**
 * 键盘事件以 UI 术语表示。{@code rawName} 是键绑定捕获使用的平台键名称（例如 {@code "W"}、{@code "F3"}、{@code "SPACE"}）；{@code codePoint} 携带文本字段的键入字符（当键不是可打印字符时为 0）。
 */
public record UiKeyEvent(
        UiKey key,
        String rawName,
        boolean shift,
        boolean ctrl,
        boolean alt,
        boolean repeat,
        int codePoint) {

    public UiKeyEvent {
        key = key == null ? UiKey.OTHER : key;
        rawName = rawName == null ? "" : rawName;
    }

    public static UiKeyEvent of(UiKey key, boolean shift, boolean ctrl, boolean alt) {
        return new UiKeyEvent(key, key.name(), shift, ctrl, alt, false, 0);
    }

    public static UiKeyEvent of(UiKey key) {
        return of(key, false, false, false);
    }

    public static UiKeyEvent character(int codePoint, boolean shift, boolean ctrl, boolean alt) {
        UiKey mapped = switch (codePoint) {
            case ' ' -> UiKey.SPACE;
            case '\n', '\r' -> UiKey.ENTER;
            case '\t' -> UiKey.TAB;
            case '\b' -> UiKey.BACKSPACE;
            default -> UiKey.OTHER;
        };
        String name = codePoint > 0 ? new String(Character.toChars(codePoint)) : "";
        return new UiKeyEvent(mapped, name, shift, ctrl, alt, false, codePoint);
    }

    public static UiKeyEvent raw(String rawName, boolean shift, boolean ctrl, boolean alt) {
        return new UiKeyEvent(UiKey.OTHER, rawName, shift, ctrl, alt, false, 0);
    }

    public boolean is(UiKey expected) {
        return key == expected;
    }

    public boolean hasCharacter() {
        return codePoint > 0 && !ctrl && !alt;
    }

    public boolean printable() {
        return hasCharacter() && codePoint != '\n' && codePoint != '\r' && codePoint != '\t';
    }

    public UiKeyEvent asRepeat() {
        return new UiKeyEvent(key, rawName, shift, ctrl, alt, true, codePoint);
    }

    public static UiKeyEvent requireNonNull(UiKeyEvent event) {
        return Objects.requireNonNull(event, "event");
    }
}
