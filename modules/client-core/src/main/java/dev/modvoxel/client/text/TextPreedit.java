package dev.modvoxel.client.text;

import java.util.Objects;

/**
 * 平台中立 IME 预编辑 （组合）更新。{@code text} 是可见的组合字符串，{@code caretCodePoints} 是 Unicode 代码点中预编辑内的脱字号偏移量（GLFW 约定），{@code blockSizesCodePoints}
 * 保存代码点中的属性子句长度，{@code focusedBlock} 索引活动子句（如果没有，则为 {@code -1}）。
 */
public record TextPreedit(
        String text,
        int caretCodePoints,
        int[] blockSizesCodePoints,
        int focusedBlock) {

    public TextPreedit {
        text = text == null ? "" : text;
        blockSizesCodePoints = blockSizesCodePoints == null
                ? new int[0]
                : blockSizesCodePoints.clone();
        for (int size : blockSizesCodePoints) {
            if (size < 0) {
                throw new IllegalArgumentException("Preedit block sizes must not be negative");
            }
        }
    }

    @Override
    public int[] blockSizesCodePoints() {
        return blockSizesCodePoints.clone();
    }

    public static TextPreedit empty() {
        return new TextPreedit("", 0, new int[0], -1);
    }
}
