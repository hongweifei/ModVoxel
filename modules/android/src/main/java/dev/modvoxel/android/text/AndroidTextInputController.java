package dev.modvoxel.android.text;

import dev.modvoxel.client.text.TextEditor;
import dev.modvoxel.client.text.TextPreedit;

import java.util.Objects;

/**
 * 平台中立地将标准化 {@link AndroidImeEvent} 应用到一个活动共享 {@link TextEditor}。将映射保留在此处使得 IME 语义具有确定性且可进行单元测试，无需 Android UI/InputConnection。
 */
public final class AndroidTextInputController {

    private final TextEditor editor;

    public AndroidTextInputController(TextEditor editor) {
        this.editor = Objects.requireNonNull(editor, "editor");
    }

    /** 当附加的编辑器具有活动的 IME 组合时为真。 */
    public boolean hasComposition() {
        return editor.hasComposition();
    }

    public String displayText() {
        return editor.displayText();
    }

    public int displaySelectionStart() {
        return editor.displaySelectionStart();
    }

    public int displaySelectionEnd() {
        return editor.displaySelectionEnd();
    }

    public String selectedText() {
        return editor.selectedText();
    }

    /** 应用 IME 提交。共享语义仅替换活动的预编辑一次。 */
    public void commit(String text) {
        editor.commit(text);
    }

    public void preedit(String text, int caretCodePoints, int[] blockSizesCodePoints) {
        editor.applyPreedit(new TextPreedit(text, caretCodePoints, blockSizesCodePoints, -1));
    }

    public void finishComposing() {
        if (editor.hasComposition()) {
            editor.commit(editor.preeditText());
        }
    }

    public void composingRegion(int start, int end, String text) {
        if (editor.hasComposition()) {
            editor.cancelComposition();
        }
        editor.select(start, end);
        if (!text.isEmpty()) {
            int codePoints = text.codePointCount(0, text.length());
            preedit(text, codePoints, new int[] { codePoints });
        }
    }

    public void deleteSurrounding(int before, int after) {
        if (editor.hasComposition()) {
            editor.cancelComposition();
        }
        int caret = editor.caret();
        int start = Math.max(0, caret - before);
        int end = Math.min(editor.length(), caret + after);
        if (end <= start) {
            return;
        }
        editor.select(start, end);
        editor.deleteSelection();
    }

    public void select(int start, int end) {
        editor.setSelectionRange(start, end);
    }

    /** 替换整个可见字段，例如外部编辑器突变后。 */
    public void replaceAll(String text, int selectionStart, int selectionEnd) {
        editor.setText(text);
        editor.setSelectionRange(selectionStart, selectionEnd);
    }

    public void key(AndroidImeEvent.KeyAction action, boolean shift, boolean ctrl) {
        switch (action) {
            case DEL -> editor.deleteBackward();
            case FORWARD_DEL -> editor.deleteForward();
            case SELECT_ALL -> editor.selectAll();
            case LEFT -> editor.moveCaret(ctrl ? -2 : -1, shift);
            case RIGHT -> editor.moveCaret(ctrl ? 2 : 1, shift);
            case HOME -> editor.moveToStart(shift);
            case END -> editor.moveToEnd(shift);
            case ESCAPE, ENTER -> {
                // 编辑器级关键语义由模态所有者（符号编辑器）拥有。
            }
        }
    }

    /** 复制当前选择而不改变字段。 */
    public String copySelection() {
        return editor.copySelection();
    }

    /** 剪切当前选择并返回复制的文本。 */
    public String cutSelection() {
        return editor.cutSelection();
    }

    public void paste(String text) {
        editor.paste(text);
    }
}
