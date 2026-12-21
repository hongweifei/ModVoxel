package dev.modvoxel.client.text;

/** TextEditor 的纯文本规范化、控制剥离和代码点截断助手。 */
final class TextSanitizer {

    private TextSanitizer() {
    }

    static String sanitize(String raw, boolean allowNewlines) {
        String normalized = raw.replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder out = new StringBuilder(normalized.length());
        for (int index = 0; index < normalized.length(); ) {
            int cp = normalized.codePointAt(index);
            if (Character.isHighSurrogate((char) cp)) {
                int next = normalized.offsetByCodePoints(index, 1);
                if (next < normalized.length() && Character.isLowSurrogate(normalized.charAt(next))) {
                    out.appendCodePoint(cp);
                    index += 2;
                    continue;
                }
                index++;
                continue;
            }
            if (Character.isLowSurrogate((char) cp)) {
                index++;
                continue;
            }
            index += Character.charCount(cp);
            if (cp == '\n') {
                if (allowNewlines) {
                    out.append('\n');
                } else {
                    out.append(' ');
                }
            } else if (cp == '\t') {
                out.append(' ');
            } else if (cp < 0x20 || cp == 0x7F) {
                // 删除其他控制字符。
            } else {
                out.appendCodePoint(cp);
            }
        }
        return out.toString();
    }

    static String stripControls(String raw) {
        StringBuilder out = new StringBuilder(raw.length());
        for (int index = 0; index < raw.length(); ) {
            int cp = raw.codePointAt(index);
            index += Character.charCount(cp);
            if (cp >= 0x20 && cp != 0x7F) {
                out.appendCodePoint(cp);
            }
        }
        return out.toString();
    }

    static String truncateCodePoints(String value, int maxCodePoints, int unlimited) {
        if (maxCodePoints == unlimited || value.isEmpty()) {
            return value;
        }
        int count = value.codePointCount(0, value.length());
        if (count <= maxCodePoints) {
            return value;
        }
        if (maxCodePoints <= 0) {
            return "";
        }
        int end = value.offsetByCodePoints(0, maxCodePoints);
        return value.substring(0, end);
    }
}
