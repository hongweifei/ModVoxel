package dev.modvoxel.client.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 平台中立的单字段文本编辑模型，具有 IME 组合覆盖、UTF-16 索引、代码点长度限制、选择和剪贴板助手。
 *
 * <p>提交的文本位于 {@link StringBuilder} 中；选择是 {@code [selectionStart, selectionEnd)}，偏移量为 UTF-16。活动的 IME 预编辑是提交文本的<em>不是</em>部分：它覆盖 {@code [compositionStart, compositionStart)} 并通过 {@link #displayText()}、{@link #preeditStartInDisplay()} 和 {@link #displayCaret()} 进行报告。组合插入时的第一个
 * {@link #commit(String)} 调用在组合开始处（仅替换可见的预编辑一次）；进一步提交插入符处的插入，这与 GLFW 匹配，为每个提交的代码点传递一个 {@code char} 回调。当组合处于活动状态时，本地编辑和导航方法将被忽略，因此原始拼音按键永远不会改变或删除提交的文本。</p>
 */
public final class TextEditor {

    public static final int UNLIMITED = Integer.MAX_VALUE;

    private final StringBuilder text = new StringBuilder();
    private final int maxLengthCodePoints;
    private final boolean allowNewlines;
    private final List<Runnable> listeners = new ArrayList<>();
    private int caret;
    private int anchor;
    private boolean composing;
    private String preeditText = "";
    private int compositionStart;
    private int compositionCaret;
    private int[] compositionBlocks = new int[0];
    private int focusedBlock = -1;
    private long revision;

    public TextEditor() {
        this("", UNLIMITED, false);
    }

    public TextEditor(String initialText, int maxLengthCodePoints) {
        this(initialText, maxLengthCodePoints, false);
    }

    public TextEditor(String initialText, int maxLengthCodePoints, boolean allowNewlines) {
        if (maxLengthCodePoints < 0) {
            throw new IllegalArgumentException("maxLengthCodePoints must not be negative");
        }
        this.maxLengthCodePoints = maxLengthCodePoints;
        this.allowNewlines = allowNewlines;
        String sanitized = sanitize(initialText == null ? "" : initialText);
        setTextInternal(truncateCodePoints(sanitized, maxLengthCodePoints));
        this.caret = text.length();
        this.anchor = text.length();
    }

    public int maxLengthCodePoints() {
        return maxLengthCodePoints;
    }

    public boolean allowNewlines() {
        return allowNewlines;
    }

    /** 提交的文本没有任何活动预编辑。 */
    public String text() {
        return text.toString();
    }

    /** UTF-16 提交文本的长度。 */
    public int length() {
        return text.length();
    }

    public int codePointCount() {
        return text.codePointCount(0, text.length());
    }

    public long revision() {
        return revision;
    }

    public void addChangeListener(Runnable listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void removeChangeListener(Runnable listener) {
        listeners.remove(listener);
    }

    // ------------------------------------------------------------------ 选择和插入符

    public int caret() {
        return composing ? compositionStart + compositionCaret : caret;
    }

    public int selectionAnchor() {
        return composing ? caret() : anchor;
    }

    public int selectionStart() {
        return Math.min(selectionAnchor(), caret());
    }

    public int selectionEnd() {
        return Math.max(selectionAnchor(), caret());
    }

    public boolean hasSelection() {
        return !composing && caret != anchor;
    }

    public String selectedText() {
        if (!hasSelection()) {
            return "";
        }
        return text.substring(selectionStart(), selectionEnd());
    }

    /** 设置插入符号而不扩展选择（折断代理分割）。 */
    public void setCaret(int utf16Index) {
        if (composing) {
            return;
        }
        int snapped = Graphemes.snapIndex(text, utf16Index);
        caret = snapped;
        anchor = snapped;
        fireChanged();
    }

    /** 设置选择端点；端点被排序并远离代理分割。 */
    public void select(int anchorUtf16, int caretUtf16) {
        if (composing) {
            return;
        }
        anchor = Graphemes.snapIndex(text, anchorUtf16);
        caret = Graphemes.snapIndex(text, caretUtf16);
        fireChanged();
    }

    public void setSelectionRange(int startUtf16, int endUtf16) {
        if (composing) {
            return;
        }
        int low = Graphemes.snapIndex(text, Math.min(startUtf16, endUtf16));
        int high = Graphemes.snapIndex(text, Math.max(startUtf16, endUtf16));
        anchor = low;
        caret = high;
        fireChanged();
    }

    public void selectAll() {
        if (composing) {
            return;
        }
        anchor = 0;
        caret = text.length();
        fireChanged();
    }

    public void clearSelection() {
        if (composing) {
            return;
        }
        if (caret != anchor) {
            anchor = caret;
            fireChanged();
        }
    }

    /**
     * 将插入符号移动 {@code deltaCodePoints} 字素簇。移动时返回 true。
     */
    public boolean moveCaret(int deltaCodePoints, boolean extendSelection) {
        if (composing || deltaCodePoints == 0) {
            return false;
        }
        int target = TextNavigation.moveCaretTarget(text, caret, deltaCodePoints);
        return moveCaretToInternal(Graphemes.snapIndex(text, target), extendSelection);
    }

    public boolean moveCaretTo(int utf16Index, boolean extendSelection) {
        if (composing) {
            return false;
        }
        return moveCaretToInternal(Graphemes.snapIndex(text, utf16Index), extendSelection);
    }

    private boolean moveCaretToInternal(int target, boolean extendSelection) {
        if (target == caret && (extendSelection || anchor == caret)) {
            return false;
        }
        caret = target;
        if (!extendSelection) {
            anchor = target;
        }
        fireChanged();
        return true;
    }

    /** Ctrl+向左（{@code direction < 0}）/ Ctrl+向右（{@code direction > 0}）文字导航。 */
    public boolean moveWord(int direction, boolean extendSelection) {
        if (composing || direction == 0) {
            return false;
        }
        String snapshot = text.toString();
        int target = TextNavigation.wordTarget(snapshot, caret, direction);
        return moveCaretToInternal(target, extendSelection);
    }

    private static int previousClusterStart(String snapshot, int index) {
        return Graphemes.previousClusterStart(snapshot, index, 0);
    }

    public boolean moveToStart(boolean extendSelection) {
        return moveCaretTo(0, extendSelection);
    }

    public boolean moveToEnd(boolean extendSelection) {
        return moveCaretTo(text.length(), extendSelection);
    }

    /** 选择/扩展插入符号索引周围的整个单词（双击）。 */
    public boolean selectWordAt(int utf16Index) {
        if (composing) {
            return false;
        }
        int[] bounds = TextNavigation.wordBounds(text.toString(), utf16Index);
        if (bounds == null) {
            return false;
        }
        anchor = bounds[0];
        caret = bounds[1];
        fireChanged();
        return true;
    }

    // ------------------------------------------------------------------ 组合 （IME）

    public boolean hasComposition() {
        return composing;
    }

    public String preeditText() {
        return composing ? preeditText : "";
    }

    /** UTF-16 提交文本内预编辑覆盖的偏移量。 */
    public int compositionStart() {
        return compositionStart;
    }

    public int preeditCaret() {
        return composing ? compositionCaret : caret;
    }

    /** 属性子句长度以 UTF-16 个代码单元表示。 */
    public int[] compositionBlocksUtf16() {
        return composing ? compositionBlocks.clone() : new int[0];
    }

    public int focusedBlock() {
        return composing ? focusedBlock : -1;
    }

    /** 使用 GLFW 基于代码点的插入符/方块约定应用 IME 预编辑更新。 */
    public void applyPreedit(TextPreedit preedit) {
        Objects.requireNonNull(preedit, "preedit");
        setComposition(preedit.text(), preedit.caretCodePoints(), preedit.blockSizesCodePoints(),
                preedit.focusedBlock());
    }

    /**
     * 更新活动组合。空的 {@code preedit} 会清除它而不触及提交的文本。启动组合会折叠/替换当前选择。
     */
    public void setComposition(String preedit, int caretCodePoints, int[] blockSizesCodePoints,
            int focusedBlock) {
        String clean = preedit == null ? "" : stripControls(preedit);
        if (clean.isEmpty()) {
            if (composing) {
                clearCompositionInternal();
                fireChanged();
            }
            return;
        }
        if (!composing) {
            int start = selectionStart();
            int end = selectionEnd();
            if (end > start) {
                text.delete(start, end);
            }
            compositionStart = start;
            caret = start;
            anchor = start;
        }
        composing = true;
        preeditText = clean;
        compositionCaret = Math.max(0, Math.min(clean.length(),
                Graphemes.utf16Offset(clean, caretCodePoints)));
        int[] blocks = blockSizesCodePoints == null ? new int[0] : blockSizesCodePoints.clone();
        int[] utf16Blocks = new int[blocks.length];
        int consumed = 0;
        for (int index = 0; index < blocks.length; index++) {
            int segmentStart = Graphemes.utf16Offset(clean, consumed);
            consumed += Math.max(0, blocks[index]);
            int segmentEnd = Graphemes.utf16Offset(clean, consumed);
            utf16Blocks[index] = Math.max(0, segmentEnd - segmentStart);
        }
        compositionBlocks = utf16Blocks;
        this.focusedBlock = blocks.length == 0 ? -1 : Math.max(-1, Math.min(blocks.length - 1, focusedBlock));
        fireChanged();
    }

    /** 方便重载，其中方块大小以 UTF-16 代码单元提供。 */
    public void setCompositionUtf16(String preedit, int caretUtf16, int[] blockSizesUtf16, int focusedBlock) {
        String clean = preedit == null ? "" : stripControls(preedit);
        if (clean.isEmpty()) {
            if (composing) {
                clearCompositionInternal();
                fireChanged();
            }
            return;
        }
        if (!composing) {
            int start = selectionStart();
            int end = selectionEnd();
            if (end > start) {
                text.delete(start, end);
            }
            compositionStart = start;
            caret = start;
            anchor = start;
        }
        composing = true;
        preeditText = clean;
        compositionCaret = Math.max(0, Math.min(clean.length(), caretUtf16));
        int[] blocks = blockSizesUtf16 == null ? new int[0] : blockSizesUtf16.clone();
        compositionBlocks = new int[blocks.length];
        int offset = 0;
        for (int index = 0; index < blocks.length; index++) {
            int size = Math.max(0, blocks[index]);
            compositionBlocks[index] = Math.min(size, Math.max(0, clean.length() - offset));
            offset += size;
        }
        this.focusedBlock = blocks.length == 0 ? -1 : Math.max(-1, Math.min(blocks.length - 1, focusedBlock));
        fireChanged();
    }

    /**
     * 从 IME 或 {@code char} 回调提交文本。替换一次活动的组合，然后正常插入；不合成时选择会被替换。如果可见文本发生更改，则返回 true。
     */
    public boolean commit(String commitText) {
        String clean = sanitize(commitText == null ? "" : commitText);
        boolean wasComposing = composing;
        int insertAt = wasComposing ? compositionStart : selectionStart();
        int deleteEnd = wasComposing ? compositionStart : selectionEnd();
        if (wasComposing) {
            clearCompositionInternal();
        }
        if (deleteEnd > insertAt) {
            text.delete(insertAt, deleteEnd);
        }
        int available = maxLengthCodePoints == UNLIMITED
                ? Integer.MAX_VALUE
                : Math.max(0, maxLengthCodePoints - text.codePointCount(0, text.length()));
        String accepted = truncateCodePoints(clean, available);
        boolean changed = wasComposing || deleteEnd > insertAt || !accepted.isEmpty();
        if (!accepted.isEmpty()) {
            text.insert(insertAt, accepted);
        }
        caret = insertAt + accepted.length();
        anchor = caret;
        if (changed) {
            fireChanged();
        }
        return changed;
    }

    /** 取消活动的组合而不更改提交的文本。 */
    public boolean cancelComposition() {
        if (!composing) {
            return false;
        }
        clearCompositionInternal();
        fireChanged();
        return true;
    }

    private void clearCompositionInternal() {
        composing = false;
        preeditText = "";
        compositionCaret = 0;
        compositionBlocks = new int[0];
        focusedBlock = -1;
        caret = Math.max(0, Math.min(text.length(), compositionStart));
        anchor = caret;
    }

    // ------------------------------------------------------------------编辑

    /** 在插入符处插入文本来替换所选内容。撰写时被忽略。 */
    public boolean insert(String value) {
        if (composing) {
            return false;
        }
        String clean = sanitize(value == null ? "" : value);
        if (clean.isEmpty()) {
            return false;
        }
        int start = selectionStart();
        int end = selectionEnd();
        if (end > start) {
            text.delete(start, end);
        }
        int available = maxLengthCodePoints == UNLIMITED
                ? Integer.MAX_VALUE
                : Math.max(0, maxLengthCodePoints - text.codePointCount(0, text.length()));
        String accepted = truncateCodePoints(clean, available);
        if (!accepted.isEmpty()) {
            text.insert(start, accepted);
        }
        caret = start + accepted.length();
        anchor = caret;
        fireChanged();
        return end > start || !accepted.isEmpty();
    }

    /** 插入一个 Unicode 代码点（例如，来自 GLFW 的 UTF-32 字符回调）。 */
    public boolean insertCodePoint(int codePoint) {
        if (!Character.isValidCodePoint(codePoint)) {
            return false;
        }
        return insert(new String(Character.toChars(codePoint)));
    }

    public boolean deleteBackward() {
        if (composing) {
            return false;
        }
        if (hasSelection()) {
            return deleteSelection();
        }
        if (caret == 0) {
            return false;
        }
        int start = previousClusterStart(text.toString(), caret);
        text.delete(start, caret);
        caret = start;
        anchor = start;
        fireChanged();
        return true;
    }

    public boolean deleteForward() {
        if (composing) {
            return false;
        }
        if (hasSelection()) {
            return deleteSelection();
        }
        if (caret >= text.length()) {
            return false;
        }
        int end = Graphemes.clusterEnd(text.toString(), caret, text.length());
        text.delete(caret, end);
        fireChanged();
        return true;
    }

    public boolean deleteSelection() {
        if (composing || !hasSelection()) {
            return false;
        }
        int start = selectionStart();
        int end = selectionEnd();
        text.delete(start, end);
        caret = start;
        anchor = start;
        fireChanged();
        return true;
    }

    public String copySelection() {
        if (composing) {
            return "";
        }
        return selectedText();
    }

    public String cutSelection() {
        if (composing) {
            return "";
        }
        String copied = selectedText();
        if (!copied.isEmpty()) {
            deleteSelection();
        }
        return copied;
    }

    /** 粘贴剪贴板文本、规范行结尾并替换控制字符。 */
    public boolean paste(String clipboardText) {
        if (clipboardText == null || clipboardText.isEmpty()) {
            return false;
        }
        if (composing) {
            clearCompositionInternal();
        }
        String clean = sanitize(clipboardText);
        if (clean.isEmpty()) {
            return false;
        }
        int start = selectionStart();
        int end = selectionEnd();
        if (end > start) {
            text.delete(start, end);
        }
        int available = maxLengthCodePoints == UNLIMITED
                ? Integer.MAX_VALUE
                : Math.max(0, maxLengthCodePoints - text.codePointCount(0, text.length()));
        String accepted = truncateCodePoints(clean, available);
        if (!accepted.isEmpty()) {
            text.insert(start, accepted);
        }
        caret = start + accepted.length();
        anchor = caret;
        fireChanged();
        return !accepted.isEmpty() || end > start;
    }

    /** 替换所有提交的文本（外部编程更新）并将插入符号移至末尾。 */
    public void setText(String value) {
        clearCompositionInternal();
        setTextInternal(truncateCodePoints(sanitize(value == null ? "" : value), maxLengthCodePoints));
        caret = text.length();
        anchor = caret;
        fireChanged();
    }

    // ------------------------------------------------------------------ 显示助手

    /** 在组合开头插入任何活动的预编辑的可见文本。 */
    public String displayText() {
        if (!composing) {
            return text.toString();
        }
        return text.substring(0, compositionStart) + preeditText + text.substring(compositionStart);
    }

    /** 插入符偏移量在 {@link #displayText()} 以内。 */
    public int displayCaret() {
        return composing ? compositionStart + compositionCaret : caret;
    }

    /** 不组合时，{@link #displayText()} 或 {@code -1} 内预编辑的开始。 */
    public int preeditStartInDisplay() {
        return composing ? compositionStart : -1;
    }

    /** {@link #displayText()} 或 {@code -1} 内的预编辑结束（不包括）。 */
    public int preeditEndInDisplay() {
        return composing ? compositionStart + preeditText.length() : -1;
    }

    /** {@link #displayText()} 内开始选择；作曲时在预编辑开始就崩溃了。 */
    public int displaySelectionStart() {
        return composing ? compositionStart : selectionStart();
    }

    /** {@link #displayText()} 内选择结束；作曲时在预编辑开始就崩溃了。 */
    public int displaySelectionEnd() {
        return composing ? compositionStart : selectionEnd();
    }

    // ------------------------------------------------------------------ 消毒

    private void setTextInternal(String value) {
        text.setLength(0);
        text.append(value);
    }

    private String sanitize(String raw) {
        return TextSanitizer.sanitize(raw, allowNewlines);
    }

    private static String stripControls(String raw) {
        return TextSanitizer.stripControls(raw);
    }

    private static String truncateCodePoints(String value, int maxCodePoints) {
        return TextSanitizer.truncateCodePoints(value, maxCodePoints, UNLIMITED);
    }

    private void fireChanged() {
        revision++;
        if (listeners.isEmpty()) {
            return;
        }
        for (Runnable listener : List.copyOf(listeners)) {
            listener.run();
        }
    }
}
