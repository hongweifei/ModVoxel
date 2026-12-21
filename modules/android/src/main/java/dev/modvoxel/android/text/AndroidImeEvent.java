package dev.modvoxel.android.text;

import java.util.Objects;

/**
 * 规范化的事件从 Android {@code InputConnection}/keyboard 路径传递到 GL 线程。除了其含义之外，事件是平台中立的：Android 桥生成它，{@code GameRenderer} 通过 {@link AndroidTextInputController} 应用它。
 */
public final class AndroidImeEvent {

    /** 从硬件或软 IME 键事件转发的文本编辑键动作。 */
    public enum KeyAction {
        DEL,
        FORWARD_DEL,
        LEFT,
        RIGHT,
        HOME,
        END,
        SELECT_ALL,
        ESCAPE,
        ENTER
    }

    /** 事件善良。 */
    public enum Kind {
        COMMIT,
        PREEDIT,
        FINISH_COMPOSING,
        COMPOSING_REGION,
        DELETE_SURROUNDING,
        SELECT,
        REPLACE_ALL,
        KEY,
        COPY,
        CUT,
        PASTE,
        EDITOR_ACTION
    }

    private final Kind kind;
    private final String text;
    private final int caretCodePoints;
    private final int[] blockSizesCodePoints;
    private final int start;
    private final int end;
    private final int before;
    private final int after;
    private final KeyAction keyAction;
    private final boolean shift;
    private final boolean ctrl;

    private AndroidImeEvent(
            Kind kind, String text, int caretCodePoints, int[] blockSizesCodePoints,
            int start, int end, int before, int after,
            KeyAction keyAction, boolean shift, boolean ctrl) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.text = text == null ? "" : text;
        this.caretCodePoints = caretCodePoints;
        this.blockSizesCodePoints = blockSizesCodePoints == null ? new int[0] : blockSizesCodePoints.clone();
        this.start = start;
        this.end = end;
        this.before = before;
        this.after = after;
        this.keyAction = keyAction;
        this.shift = shift;
        this.ctrl = ctrl;
    }

    public Kind kind() {
        return kind;
    }

    public String text() {
        return text;
    }

    public int caretCodePoints() {
        return caretCodePoints;
    }

    public int[] blockSizesCodePoints() {
        return blockSizesCodePoints.clone();
    }

    public int start() {
        return start;
    }

    public int end() {
        return end;
    }

    public int before() {
        return before;
    }

    public int after() {
        return after;
    }

    public KeyAction keyAction() {
        return keyAction;
    }

    public boolean shift() {
        return shift;
    }

    public boolean ctrl() {
        return ctrl;
    }

    public static AndroidImeEvent commit(String text) {
        return new AndroidImeEvent(Kind.COMMIT, text, 0, new int[0], 0, 0, 0, 0, null, false, false);
    }

    public static AndroidImeEvent preedit(String text, int caretCodePoints, int[] blockSizesCodePoints) {
        return new AndroidImeEvent(
                Kind.PREEDIT, text, caretCodePoints, blockSizesCodePoints,
                0, 0, 0, 0, null, false, false);
    }

    public static AndroidImeEvent finishComposing() {
        return new AndroidImeEvent(
                Kind.FINISH_COMPOSING, "", 0, new int[0], 0, 0, 0, 0, null, false, false);
    }

    public static AndroidImeEvent composingRegion(int start, int end, String text) {
        return new AndroidImeEvent(
                Kind.COMPOSING_REGION, text, 0, new int[0], start, end, 0, 0, null, false, false);
    }

    public static AndroidImeEvent deleteSurrounding(int before, int after) {
        return new AndroidImeEvent(
                Kind.DELETE_SURROUNDING, "", 0, new int[0], 0, 0, before, after, null, false, false);
    }

    public static AndroidImeEvent select(int start, int end) {
        return new AndroidImeEvent(
                Kind.SELECT, "", 0, new int[0], start, end, 0, 0, null, false, false);
    }

    public static AndroidImeEvent replaceAll(String text, int start, int end) {
        return new AndroidImeEvent(
                Kind.REPLACE_ALL, text, 0, new int[0], start, end, 0, 0, null, false, false);
    }

    public static AndroidImeEvent key(KeyAction action, boolean shift, boolean ctrl) {
        return new AndroidImeEvent(
                Kind.KEY, "", 0, new int[0], 0, 0, 0, 0, action, shift, ctrl);
    }

    public static AndroidImeEvent copy() {
        return new AndroidImeEvent(
                Kind.COPY, "", 0, new int[0], 0, 0, 0, 0, null, false, false);
    }

    public static AndroidImeEvent cut() {
        return new AndroidImeEvent(
                Kind.CUT, "", 0, new int[0], 0, 0, 0, 0, null, false, false);
    }

    public static AndroidImeEvent paste(String text) {
        return new AndroidImeEvent(
                Kind.PASTE, text, 0, new int[0], 0, 0, 0, 0, null, false, false);
    }

    public static AndroidImeEvent editorAction() {
        return new AndroidImeEvent(
                Kind.EDITOR_ACTION, "", 0, new int[0], 0, 0, 0, 0, null, false, false);
    }
}
