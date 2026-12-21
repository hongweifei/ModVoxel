package dev.modvoxel.android.client;

import android.util.Log;
import android.view.MotionEvent;

import dev.modvoxel.android.game.AndroidPlayer;
import dev.modvoxel.android.text.AndroidImeEvent;
import dev.modvoxel.android.text.AndroidSignEditor;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextLayout;
import dev.modvoxel.client.text.TextStyle;
import dev.modvoxel.client.ui.InventoryLayout;
import dev.modvoxel.client.ui.SignEditorRenderer;
import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.client.ui.UiTheme;

/** 拥有活动的符号编辑器会话、其触摸目标数学和特定于符号的 IME 操作。 */
final class UiSignEditorController {

    private final UiCoordinator ui;
    private final GameRenderer renderer;

    private AndroidSignEditor signEditor;
    private float uiMouseX;
    private float uiMouseY;

    UiSignEditorController(UiCoordinator ui, GameRenderer renderer) {
        this.ui = ui;
        this.renderer = renderer;
    }

    boolean isOpen() {
        return signEditor != null;
    }

    AndroidSignEditor editor() {
        return signEditor;
    }

    float mouseX() {
        return uiMouseX;
    }

    float mouseY() {
        return uiMouseY;
    }

    void open(BlockPos position) {
        AndroidSignEditor.open(renderer.session.runtime.world(), position).ifPresent(opened -> {
            signEditor = opened;
            ui.textInput.clearFieldTracking();
            renderer.touchControls.cancel();
            resetTargeting();
            ui.refreshModalState();
            Log.i(GameRenderer.TAG, "Opened sign editor at " + position
                    + " lines=" + java.util.Arrays.toString(opened.model().lines()));
            renderer.runOnUiThread(() -> renderer.textInputBridge.focusField(
                    opened.editor().displayText(),
                    opened.editor().displaySelectionStart(),
                    opened.editor().displaySelectionEnd()));
            ui.textInput.updateActiveImeCaretRectangle();
        });
    }

    void close(boolean save) {
        AndroidSignEditor closing = signEditor;
        if (closing == null) {
            return;
        }
        signEditor = null;
        if (save) {
            closing.save();
            String saved = closing.model().lines()[0].isEmpty() ? "SIGN SAVED" : "SIGN SAVED: "
                    + closing.model().lines()[0];
            if (ui.uiHost != null) {
                ui.uiHost.toast(saved, UiTheme.Status.SUCCESS);
            }
            Log.i(GameRenderer.TAG, "Saved sign editor lines "
                    + java.util.Arrays.toString(closing.model().lines()));
        } else {
            closing.cancel();
            Log.i(GameRenderer.TAG, "Cancelled sign editor without saving");
        }
        resetTargeting();
        ui.refreshModalState();
        ui.textInput.clearFieldTracking();
        renderer.runOnUiThread(() -> renderer.textInputBridge.clearFocus());
    }

    void syncMirror() {
        AndroidSignEditor current = signEditor;
        if (current == null || renderer.textInputBridge == null) {
            return;
        }
        renderer.runOnUiThread(() -> renderer.textInputBridge.syncFromModel(
                current.editor().displayText(),
                current.editor().displaySelectionStart(),
                current.editor().displaySelectionEnd()));
    }

    void handleTouch(int action, float x, float y, int width, int height) {
        uiMouseX = x;
        uiMouseY = y;
        if (action != MotionEvent.ACTION_DOWN || signEditor == null) {
            return;
        }
        SignEditorRenderer.ButtonAction button =
                SignEditorRenderer.buttonAt(x, y, width, height);
        if (button == SignEditorRenderer.ButtonAction.DONE) {
            close(true);
            return;
        }
        if (button == SignEditorRenderer.ButtonAction.CANCEL) {
            close(false);
            return;
        }
        int field = SignEditorRenderer.fieldAt(x, y, width, height);
        if (field < 0) {
            return;
        }
        if (signEditor.model().activeLine() != field) {
            focusLine(field);
            return;
        }
        int caret = signCaretAt(x, y, width, height);
        signEditor.editor().setCaret(caret);
        syncMirror();
        ui.textInput.updateActiveImeCaretRectangle();
    }

    /**
     * 将 IME 事件应用于活动符号编辑器。呼叫者已验证 {@link #isOpen()}。
     */
    void handleImeEvent(AndroidImeEvent event) {
        AndroidSignEditor active = signEditor;
        if (active == null) {
            return;
        }
        switch (event.kind()) {
            case COMMIT, FINISH_COMPOSING, DELETE_SURROUNDING, SELECT, REPLACE_ALL, KEY,
                    COPY, CUT, PASTE, EDITOR_ACTION, PREEDIT, COMPOSING_REGION -> {
                active.applyImeEvent(event);
            }
        }
        if (event.kind() == AndroidImeEvent.Kind.COPY || event.kind() == AndroidImeEvent.Kind.CUT) {
            String text = event.kind() == AndroidImeEvent.Kind.COPY
                    ? active.copySelection()
                    : active.cutSelection();
            renderer.runOnUiThread(() -> renderer.textInputBridge.setClipboardText(text));
            syncMirror();
            ui.textInput.updateActiveImeCaretRectangle();
            return;
        }
        if (event.kind() == AndroidImeEvent.Kind.PASTE) {
            active.paste(event.text());
            syncMirror();
            ui.textInput.updateActiveImeCaretRectangle();
            return;
        }
        if (event.kind() == AndroidImeEvent.Kind.EDITOR_ACTION
                || (event.kind() == AndroidImeEvent.Kind.KEY
                && event.keyAction() == AndroidImeEvent.KeyAction.ENTER)) {
            close(true);
            return;
        }
        if (event.kind() == AndroidImeEvent.Kind.KEY
                && event.keyAction() == AndroidImeEvent.KeyAction.ESCAPE) {
            if (active.editor().hasComposition()) {
                active.editor().cancelComposition();
                syncMirror();
                ui.textInput.updateActiveImeCaretRectangle();
            } else {
                close(false);
            }
            return;
        }
        if (event.kind() == AndroidImeEvent.Kind.KEY) {
            syncMirror();
            ui.textInput.updateActiveImeCaretRectangle();
            return;
        }
        if (event.kind() != AndroidImeEvent.Kind.PREEDIT) {
            syncMirror();
        }
        ui.textInput.updateActiveImeCaretRectangle();
    }

    int[] caretRectangle(int width, int height) {
        AndroidSignEditor current = signEditor;
        TextRenderer textRenderer = renderer.session.textRenderer;
        if (current == null || textRenderer == null) {
            return new int[] {0, 0, 2, Math.max(8, height / 20)};
        }
        SignEditorRenderer.Layout layout = SignEditorRenderer.layout(width, height);
        InventoryLayout.Rect rect = layout.fields()[current.model().activeLine()];
        TextStyle style = TextStyle.of(layout.fontSize(), 0xF2F5FA);
        float lineHeight = textRenderer.measureHeight("A", style);
        float textTop = rect.y0() + (rect.height() - lineHeight) * 0.5f;
        float caretX = rect.x0() + 8.0f;
        float caretTop = textTop;
        float caretHeight = Math.max(8.0f, lineHeight);
        String display = current.editor().displayText();
        if (!display.isEmpty()) {
            TextLayout textLayout = textRenderer.layout(
                    display, style, rect.width() - 16.0f, false, rect.x0() + 8.0f,
                    TextAlignment.LEFT);
            float[] caret = textLayout.caretPosition(current.editor().displayCaret());
            caretX = caret[0];
            caretTop = textTop + caret[1];
            caretHeight = Math.max(8.0f, caret[2]);
        }
        int x = Math.round(Math.max(rect.x0(), Math.min(rect.x1(), caretX)));
        int y = Math.round(Math.max(rect.y0(), Math.min(rect.y1(), caretTop)));
        int caretWidth = Math.max(2, Math.round(layout.fontSize() * 0.12f));
        int clampedHeight = Math.max(1, Math.round(
                Math.min(rect.y1() - y, caretHeight)));
        return new int[] {x, y, caretWidth, clampedHeight};
    }

    private void focusLine(int line) {
        if (signEditor == null) {
            return;
        }
        signEditor.focusLine(line);
        syncMirror();
        ui.textInput.updateActiveImeCaretRectangle();
    }

    private int signCaretAt(float x, float y, int width, int height) {
        AndroidSignEditor editor = signEditor;
        TextRenderer textRenderer = renderer.session.textRenderer;
        if (editor == null || textRenderer == null) {
            return 0;
        }
        SignEditorRenderer.Layout layout = SignEditorRenderer.layout(width, height);
        int line = editor.model().activeLine();
        InventoryLayout.Rect rect = layout.fields()[line];
        TextStyle style = TextStyle.of(layout.fontSize(), 0xF2F5FA);
        float lineHeight = textRenderer.measureHeight("A", style);
        float textTop = rect.y0() + (rect.height() - lineHeight) * 0.5f;
        String display = editor.editor().displayText();
        if (display.isEmpty()) {
            return 0;
        }
        TextLayout textLayout = textRenderer.layout(
                display, style, rect.width() - 16.0f, false, rect.x0() + 8.0f,
                TextAlignment.LEFT);
        return textLayout.caretIndexAt(x, y - textTop);
    }

    private void resetTargeting() {
        AndroidPlayer player = renderer.session.player;
        if (player != null) {
            player.resetTargeting();
        }
    }
}
