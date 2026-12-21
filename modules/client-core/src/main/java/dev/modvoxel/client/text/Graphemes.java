package dev.modvoxel.client.text;

/**
 * 在 UTF-16 索引上运行的字素簇和换行助手。所有布局和编辑 API 都使用 UTF-16 偏移量（匹配 {@link String}）；代码点助手仅在平台 IME 报告 UTF-32 值（GLFW 预编辑/char
 * 回调）时使用。
 */
public final class Graphemes {

    private Graphemes() {
    }

    /** 从 {@code start} 开始的字素簇的结束（不包括 UTF-16 偏移）。 */
    public static int clusterEnd(String text, int start, int limit) {
        if (start >= limit) {
            return start;
        }
        int first = text.codePointAt(start);
        int index = start + Character.charCount(first);
        if (first == '\r' && index < limit && text.charAt(index) == '\n') {
            return index + 1;
        }
        int previous = first;
        boolean emojiZwjChain = isRegionalIndicator(first);
        while (index < limit) {
            int next = text.codePointAt(index);
            if (next == '\r' || next == '\n') {
                break;
            }
            int type = Character.getType(next);
            boolean extend = type == Character.NON_SPACING_MARK
                    || type == Character.COMBINING_SPACING_MARK
                    || type == Character.ENCLOSING_MARK
                    || (next >= 0xFE00 && next <= 0xFE0F)
                    || (next >= 0xE0100 && next <= 0xE01EF)
                    || (next >= 0x1F3FB && next <= 0x1F3FF)
                    || next == 0x20E3
                    || previous == 0x200D
                    || next == 0x200D
                    || (emojiZwjChain && isRegionalIndicator(next));
            if (!extend) {
                break;
            }
            if (next == 0x200D) {
                emojiZwjChain = true;
            }
            previous = next;
            index += Character.charCount(next);
        }
        return index;
    }

    /** {@code index} 之前的簇的 UTF-16 边界；永远不会分裂代理对。 */
    public static int previousClusterStart(String text, int index, int floor) {
        int start = Math.max(0, Math.min(text.length(), floor));
        int limit = Math.max(start, Math.min(text.length(), index));
        int previous = start;
        while (start < limit) {
            previous = start;
            start = clusterEnd(text, start, limit);
        }
        return previous == limit && previous == start ? Math.max(0, Math.min(text.length(), index)) : previous;
    }

    /** {@code text} 中的 Unicode 代码点数量。 */
    public static int codePointCount(CharSequence text) {
        return Character.codePointCount(text, 0, text.length());
    }

    /** 将 {@code text} 内的代码点偏移量转换为 UTF-16 偏移量（钳位）。 */
    public static int utf16Offset(String text, int codePointOffset) {
        int index = 0;
        int remaining = codePointOffset;
        while (remaining > 0 && index < text.length()) {
            int cp = text.codePointAt(index);
            index += Character.charCount(cp);
            remaining--;
        }
        return index;
    }

    /** 将 {@code text} 内的 UTF-16 偏移量转换为代码点偏移量（以分割为基础）。 */
    public static int codePointOffset(String text, int utf16Offset) {
        int clamped = Math.max(0, Math.min(text.length(), utf16Offset));
        return text.codePointCount(0, clamped);
    }

    /** 将 UTF-16 索引固定在远离代理对中间的位置。 */
    public static int snapIndex(CharSequence text, int index) {
        int length = text.length();
        int clamped = Math.max(0, Math.min(length, index));
        if (clamped > 0 && clamped < length
                && Character.isLowSurrogate(text.charAt(clamped))
                && Character.isHighSurrogate(text.charAt(clamped - 1))) {
            return clamped - 1;
        }
        return clamped;
    }

    /** 对于 CJK 表意文字/假名/韩文来说，可能会在各个字符之间中断。 */
    public static boolean isCjkBreakable(int codePoint) {
        return (codePoint >= 0x2E80 && codePoint <= 0x9FFF)
                || (codePoint >= 0xAC00 && codePoint <= 0xD7AF)
                || (codePoint >= 0xF900 && codePoint <= 0xFAFF)
                || (codePoint >= 0xFF00 && codePoint <= 0xFFEF)
                || (codePoint >= 0x20000 && codePoint <= 0x3FFFF)
                || (codePoint >= 0x3040 && codePoint <= 0x30FF);
    }

    /** 结束标点不得开始换行。 */
    public static boolean isForbiddenLineStart(int codePoint) {
        return switch (codePoint) {
            case '，', '。', '！', '？', '、', '；', '：', '」', '』', '）', '》', '】', '〕', '〉',
                    '…', '—', '～', '．', ',', '.', '!', '?', ';', ':', ')', ']', '}', '%' -> true;
            default -> false;
        };
    }

    /** 开头标点符号不得结束换行。 */
    public static boolean isForbiddenLineEnd(int codePoint) {
        return switch (codePoint) {
            case '「', '『', '（', '《', '【', '〔', '〈', '“', '‘', '(', '[', '{', '￥', '$' -> true;
            default -> false;
        };
    }

    /** Ctrl+左/右导航和双击选择使用的单词字符。 */
    public static boolean isWordCodePoint(int codePoint) {
        return Character.isLetterOrDigit(codePoint) || codePoint == '_' || codePoint == '\'';
    }

    private static boolean isRegionalIndicator(int codePoint) {
        return codePoint >= 0x1F1E6 && codePoint <= 0x1F1FF;
    }
}
