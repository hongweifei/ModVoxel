package dev.modvoxel.android.text;

import android.text.Editable;
import android.text.Selection;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;

/** Android InputConnection 适配器，将 IME 文本操作规范化为 AndroidImeEvents。 */
final class ImeConnection extends BaseInputConnection {

    private final AndroidTextInputBridge bridge;

    ImeConnection(AndroidTextInputBridge bridge, View targetView) {
        super(targetView, true);
        this.bridge = bridge;
    }

    @Override
    public boolean commitText(CharSequence text, int newCursorPosition) {
        String committed = text == null ? "" : text.toString();
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                super.commitText(text, newCursorPosition);
            } finally {
                bridge.internalEdits--;
            }
        }
        bridge.mirrorComposing = false;
        bridge.mirrorPreeditText = "";
        bridge.dispatchEvent(AndroidImeEvent.commit(committed));
        return true;
    }

    @Override
    public boolean setComposingText(CharSequence text, int newCursorPosition) {
        Editable editable = bridge.editText.getText();
        int selectionStart = Selection.getSelectionStart(editable);
        int selectionEnd = Selection.getSelectionEnd(editable);
        int start = bridge.mirrorComposing
                ? bridge.mirrorCompositionStart
                : Math.min(selectionStart, selectionEnd);
        String composition = text == null ? "" : text.toString();
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                super.setComposingText(text, newCursorPosition);
            } finally {
                bridge.internalEdits--;
            }
        }
        int finalStart = Selection.getSelectionStart(editable);
        if (composition.isEmpty()) {
            bridge.mirrorComposing = false;
            bridge.mirrorPreeditText = "";
            bridge.dispatchEvent(AndroidImeEvent.preedit("", 0, new int[0]));
        } else {
            bridge.mirrorComposing = true;
            bridge.mirrorCompositionStart = start;
            bridge.mirrorPreeditText = composition;
            int caretUtf16 = Math.max(0, Math.min(
                    composition.length(), finalStart - start));
            int caretCodePoints = composition.codePointCount(0, caretUtf16);
            int codePoints = composition.codePointCount(0, composition.length());
            int[] blocks = codePoints > 0 ? new int[] {codePoints} : new int[0];
            bridge.dispatchEvent(AndroidImeEvent.preedit(composition, caretCodePoints, blocks));
        }
        return true;
    }

    @Override
    public boolean finishComposingText() {
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                super.finishComposingText();
            } finally {
                bridge.internalEdits--;
            }
        }
        if (bridge.mirrorComposing) {
            bridge.mirrorComposing = false;
            bridge.mirrorPreeditText = "";
            bridge.dispatchEvent(AndroidImeEvent.finishComposing());
        }
        return true;
    }

    @Override
    public boolean setComposingRegion(int start, int end) {
        Editable editable = bridge.editText.getText();
        int low = Math.max(0, Math.min(start, end));
        int high = Math.max(0, Math.min(editable.length(), Math.max(start, end)));
        String region = high > low ? editable.subSequence(low, high).toString() : "";
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                super.setComposingRegion(start, end);
            } finally {
                bridge.internalEdits--;
            }
        }
        if (!region.isEmpty()) {
            bridge.mirrorComposing = true;
            bridge.mirrorCompositionStart = low;
            bridge.mirrorPreeditText = region;
            bridge.dispatchEvent(AndroidImeEvent.composingRegion(low, high, region));
        }
        return true;
    }

    @Override
    public boolean deleteSurroundingText(int beforeLength, int afterLength) {
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                super.deleteSurroundingText(beforeLength, afterLength);
            } finally {
                bridge.internalEdits--;
            }
        }
        Editable editable = bridge.editText.getText();
        bridge.dispatchEvent(AndroidImeEvent.replaceAll(
                editable.toString(),
                Selection.getSelectionStart(editable),
                Selection.getSelectionEnd(editable)));
        return true;
    }

    @Override
    public boolean sendKeyEvent(KeyEvent event) {
        if (event != null && event.getAction() == KeyEvent.ACTION_DOWN
                && bridge.handleSoftKey(event)) {
            return true;
        }
        return event == null || event.getAction() == KeyEvent.ACTION_DOWN
                || bridge.handledKeyCode(event.getKeyCode());
    }

    @Override
    public boolean performEditorAction(int editorActionId) {
        bridge.dispatchEvent(AndroidImeEvent.editorAction());
        return true;
    }

    @Override
    public boolean setSelection(int start, int end) {
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                super.setSelection(start, end);
            } finally {
                bridge.internalEdits--;
            }
        }
        bridge.dispatchEvent(AndroidImeEvent.select(start, end));
        return true;
    }

    @Override
    public void closeConnection() {
        super.closeConnection();
    }
}
