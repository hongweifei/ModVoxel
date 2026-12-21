package dev.modvoxel.android.text;

import android.graphics.Matrix;
import android.text.Editable;
import android.util.Log;
import android.view.inputmethod.CursorAnchorInfo;
import android.view.inputmethod.InputMethodManager;

import dev.modvoxel.android.log.AndroidModLogFactory;

/** 缓存并将隐藏编辑器的插入符号/选择矩形报告给活动的 IME。 */
final class ImeCursorAnchor {

    private final AndroidTextInputBridge bridge;
    private boolean cursorRectangleSet;
    private int lastX;
    private int lastY;
    private int lastWidth;
    private int lastHeight;
    private int lastSelectionStart;
    private int lastSelectionEnd;

    ImeCursorAnchor(AndroidTextInputBridge bridge) {
        this.bridge = bridge;
    }

    void update(int left, int top, int width, int height, int selectionStart, int selectionEnd) {
        int x = Math.max(0, left);
        int y = Math.max(0, top);
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        synchronized (bridge) {
            if (!bridge.active) {
                return;
            }
            if (cursorRectangleSet
                    && lastX == x && lastY == y
                    && lastWidth == w && lastHeight == h
                    && lastSelectionStart == selectionStart
                    && lastSelectionEnd == selectionEnd) {
                return;
            }
            lastX = x;
            lastY = y;
            lastWidth = w;
            lastHeight = h;
            lastSelectionStart = selectionStart;
            lastSelectionEnd = selectionEnd;
            cursorRectangleSet = true;
        }
        bridge.editText.post(() -> apply(x, y, w, h, selectionStart, selectionEnd));
    }

    void reset() {
        synchronized (bridge) {
            cursorRectangleSet = false;
        }
    }

    private void apply(int x, int y, int width, int height, int selectionStart, int selectionEnd) {
        if (!bridge.active) {
            return;
        }
        InputMethodManager manager = bridge.inputMethodManager();
        if (manager == null) {
            return;
        }
        Editable editable = bridge.editText.getText();
        int length = editable.length();
        int start = Math.max(0, Math.min(length, selectionStart));
        int end = Math.max(0, Math.min(length, selectionEnd));
        if (start > end) {
            int swap = start;
            start = end;
            end = swap;
        }
        CursorAnchorInfo.Builder builder = new CursorAnchorInfo.Builder()
                .setSelectionRange(start, end)
                .setInsertionMarkerLocation(x, y, y + height, y + height,
                        CursorAnchorInfo.FLAG_HAS_VISIBLE_REGION)
                .setMatrix(new Matrix());
        String preedit;
        int compositionStart;
        synchronized (bridge) {
            preedit = bridge.mirrorComposing ? bridge.mirrorPreeditText : "";
            compositionStart = bridge.mirrorCompositionStart;
        }
        if (!preedit.isEmpty() && compositionStart >= 0
                && compositionStart <= length - preedit.length()) {
            builder.setComposingText(compositionStart, preedit);
        }
        try {
            manager.updateCursorAnchorInfo(bridge.editText, builder.build());
        } catch (RuntimeException failure) {
            Log.w(AndroidModLogFactory.TAG, "Failed to update IME cursor anchor rectangle", failure);
        }
    }
}
