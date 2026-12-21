package dev.modvoxel.android.text;

import android.text.Editable;
import android.text.Selection;

/** 对隐藏的可编辑项执行桥管理的编辑，而不触发 TextWatcher 循环。 */
final class ImeMirrorText {

    private final AndroidTextInputBridge bridge;

    ImeMirrorText(AndroidTextInputBridge bridge) {
        this.bridge = bridge;
    }

    void applyText(String text) {
        if (text.isEmpty()) {
            return;
        }
        Editable editable = bridge.editText.getText();
        int start = Selection.getSelectionStart(editable);
        int end = Selection.getSelectionEnd(editable);
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                editable.replace(Math.min(start, end), Math.max(start, end), text);
                Selection.setSelection(editable, Math.min(start, end) + text.length());
            } finally {
                bridge.internalEdits--;
            }
        }
    }

    void deleteBackward() {
        Editable editable = bridge.editText.getText();
        int start = Selection.getSelectionStart(editable);
        int end = Selection.getSelectionEnd(editable);
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                if (start != end) {
                    editable.delete(Math.min(start, end), Math.max(start, end));
                    Selection.setSelection(editable, Math.min(start, end));
                } else if (start > 0) {
                    editable.delete(start - 1, start);
                    Selection.setSelection(editable, start - 1);
                }
            } finally {
                bridge.internalEdits--;
            }
        }
    }

    void deleteForward() {
        Editable editable = bridge.editText.getText();
        int start = Selection.getSelectionStart(editable);
        int end = Selection.getSelectionEnd(editable);
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                if (start != end) {
                    editable.delete(Math.min(start, end), Math.max(start, end));
                    Selection.setSelection(editable, Math.min(start, end));
                } else if (start < editable.length()) {
                    editable.delete(start, start + 1);
                }
            } finally {
                bridge.internalEdits--;
            }
        }
    }

    void move(int deltaCodePoints, boolean extendSelection) {
        Editable editable = bridge.editText.getText();
        String text = editable.toString();
        int caret = Selection.getSelectionEnd(editable);
        int start = Selection.getSelectionStart(editable);
        int target = caret;
        if (deltaCodePoints > 0) {
            while (target < text.length() && deltaCodePoints-- > 0) {
                target += Character.charCount(text.codePointAt(target));
            }
        } else {
            while (target > 0 && deltaCodePoints++ < 0) {
                target--;
                if (target > 0 && Character.isLowSurrogate(editable.charAt(target))
                        && Character.isHighSurrogate(editable.charAt(target - 1))) {
                    target--;
                }
            }
        }
        target = Math.max(0, Math.min(editable.length(), target));
        if (!extendSelection) {
            start = target;
        }
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                Selection.setSelection(editable, start, target);
            } finally {
                bridge.internalEdits--;
            }
        }
    }

    void setSelection(int caret, boolean extendSelection) {
        Editable editable = bridge.editText.getText();
        int start = Selection.getSelectionStart(editable);
        if (!extendSelection) {
            start = caret;
        }
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                Selection.setSelection(editable, start, caret);
            } finally {
                bridge.internalEdits--;
            }
        }
    }

    void selectAll() {
        Editable editable = bridge.editText.getText();
        synchronized (bridge) {
            bridge.internalEdits++;
            try {
                Selection.setSelection(editable, 0, editable.length());
            } finally {
                bridge.internalEdits--;
            }
        }
    }

    int clampSelection(int value, int other, int length) {
        return Math.max(0, Math.min(length, Math.max(value, 0)));
    }
}
