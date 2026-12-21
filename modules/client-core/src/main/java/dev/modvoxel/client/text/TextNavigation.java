package dev.modvoxel.client.text;

/** TextEditor 共享的纯插入符号/单词导航计算。 */
final class TextNavigation {

    private TextNavigation() {
    }

    static int moveCaretTarget(CharSequence text, int caret, int deltaCodePoints) {
        int target = caret;
        if (deltaCodePoints > 0) {
            for (int step = 0; step < deltaCodePoints && target < text.length(); step++) {
                int end = Graphemes.clusterEnd(text.toString(), target, text.length());
                target = Math.max(end, target + Character.charCount(Character.codePointAt(text, target)));
            }
        } else {
            String snapshot = text.toString();
            for (int step = 0; step < -deltaCodePoints && target > 0; step++) {
                target = Math.min(Graphemes.previousClusterStart(snapshot, target, 0), target - 1);
                if (target > 0 && Character.isLowSurrogate(snapshot.charAt(target))
                        && Character.isHighSurrogate(snapshot.charAt(target - 1))) {
                    target--;
                }
            }
        }
        return target;
    }

    static int wordTarget(String snapshot, int caret, int direction) {
        int target = caret;
        if (direction < 0) {
            while (target > 0 && !Graphemes.isWordCodePoint(snapshot.codePointBefore(target))) {
                target = previousClusterStart(snapshot, target);
            }
            while (target > 0 && Graphemes.isWordCodePoint(snapshot.codePointBefore(target))) {
                target = previousClusterStart(snapshot, target);
            }
        } else {
            int length = snapshot.length();
            while (target < length && !Graphemes.isWordCodePoint(snapshot.codePointAt(target))) {
                target = Graphemes.clusterEnd(snapshot, target, length);
            }
            while (target < length && Graphemes.isWordCodePoint(snapshot.codePointAt(target))) {
                target = Graphemes.clusterEnd(snapshot, target, length);
            }
        }
        return target;
    }

    /** 返回索引处单词周围的 {@code [start, end)}，或者不在单词上时返回 null。 */
    static int[] wordBounds(String snapshot, int utf16Index) {
        if (snapshot.isEmpty()) {
            return null;
        }
        int index = Graphemes.snapIndex(snapshot, utf16Index);
        if (index >= snapshot.length()) {
            index = Graphemes.previousClusterStart(snapshot, snapshot.length(), 0);
        }
        if (!Graphemes.isWordCodePoint(snapshot.codePointAt(index))) {
            return null;
        }
        int start = index;
        while (start > 0 && Graphemes.isWordCodePoint(snapshot.codePointBefore(start))) {
            start = previousClusterStart(snapshot, start);
        }
        int end = index;
        while (end < snapshot.length() && Graphemes.isWordCodePoint(snapshot.codePointAt(end))) {
            end = Graphemes.clusterEnd(snapshot, end, snapshot.length());
        }
        return new int[] {start, end};
    }

    private static int previousClusterStart(String snapshot, int index) {
        return Graphemes.previousClusterStart(snapshot, index, 0);
    }
}
