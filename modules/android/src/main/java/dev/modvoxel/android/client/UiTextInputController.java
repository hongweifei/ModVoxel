package dev.modvoxel.android.client;

import dev.modvoxel.android.text.AndroidImeEvent;
import dev.modvoxel.android.text.AndroidTextInputBridge;
import dev.modvoxel.client.text.TextInputEvent;
import dev.modvoxel.client.text.TextPreedit;
import dev.modvoxel.client.ui.UiKey;
import dev.modvoxel.client.ui.UiKeyEvent;
import dev.modvoxel.client.ui.UiTextFieldWidget;

import java.util.Objects;

/**
 * 将共享 UI 文本字段与 Android IME 桥同步，并将规范化 IME 事件路由到框架 UI 主机或活动标志编辑器。
 */
final class UiTextInputController {

    private final UiCoordinator ui;
    private final GameRenderer renderer;

    private UiTextFieldWidget lastFrameworkField;
    private long lastFrameworkRevision = -1L;
    private int lastFrameworkSelectionStart = -1;
    private int lastFrameworkSelectionEnd = -1;
    private String lastFrameworkMirror = "";

    UiTextInputController(UiCoordinator ui, GameRenderer renderer) {
        this.ui = ui;
        this.renderer = renderer;
    }

    void clearFieldTracking() {
        lastFrameworkField = null;
        lastFrameworkRevision = -1L;
        lastFrameworkSelectionStart = -1;
        lastFrameworkSelectionEnd = -1;
        lastFrameworkMirror = "";
    }

    void syncFrameworkTextInput() {
        syncFrameworkTextInput(false);
    }

    /**
     * 使隐藏的 Android IME 目标与聚焦的共享 UI 文本字段保持同步。在 GL 线程上调用；桥接器在 UI 线程上执行实际的 EditText/IME 调用。
     */
    void syncFrameworkTextInput(boolean requestKeyboard) {
        AndroidTextInputBridge bridge = renderer.textInputBridge;
        if (ui.signEditor.isOpen()) {
            if (lastFrameworkField != null) {
                clearFieldTracking();
            }
            return;
        }
        UiTextFieldWidget field = null;
        if (ui.uiHost != null && ui.uiHost.focusedTextInput()
                && ui.uiHost.focusedNode() instanceof UiTextFieldWidget focused
                && focused.enabled()) {
            field = focused;
        }
        boolean fieldChanged = field != lastFrameworkField;
        if (fieldChanged) {
            clearFieldTracking();
            lastFrameworkField = field;
            if (field != null) {
                var editor = field.editor();
                String display = editor.displayText();
                int start = editor.displaySelectionStart();
                int end = editor.displaySelectionEnd();
                lastFrameworkRevision = editor.revision();
                lastFrameworkSelectionStart = start;
                lastFrameworkSelectionEnd = end;
                lastFrameworkMirror = display;
                final String fieldDisplay = display;
                final int fieldStart = start;
                final int fieldEnd = end;
                final boolean showKeyboard = requestKeyboard;
                renderer.runOnUiThread(() -> bridge.focusField(
                        fieldDisplay, fieldStart, fieldEnd, showKeyboard));
            } else if (bridge.isTextFieldFocused()) {
                renderer.runOnUiThread(bridge::clearFocus);
            }
            updateActiveImeCaretRectangle();
        }
        if (field == null) {
            return;
        }
        if (requestKeyboard && !fieldChanged) {
            renderer.runOnUiThread(bridge::showSoftKeyboard);
        }
        var editor = field.editor();
        long revision = editor.revision();
        if (revision == lastFrameworkRevision) {
            return;
        }
        syncFocusedFieldMirror(field, editor);
    }

    private void syncFocusedFieldMirror(
            UiTextFieldWidget field,
            dev.modvoxel.client.text.TextEditor editor) {
        AndroidTextInputBridge bridge = renderer.textInputBridge;
        lastFrameworkRevision = editor.revision();
        if (editor.hasComposition()) {
            return;
        }
        String display = editor.displayText();
        int start = editor.displaySelectionStart();
        int end = editor.displaySelectionEnd();
        if (display.equals(lastFrameworkMirror)
                && start == lastFrameworkSelectionStart
                && end == lastFrameworkSelectionEnd) {
            return;
        }
        lastFrameworkMirror = display;
        lastFrameworkSelectionStart = start;
        lastFrameworkSelectionEnd = end;
        final String fieldDisplay = display;
        final int fieldStart = start;
        final int fieldEnd = end;
        renderer.runOnUiThread(() -> bridge.syncFromModel(fieldDisplay, fieldStart, fieldEnd));
        updateActiveImeCaretRectangle();
    }

    /**
     * 将活动编辑器的插入符/选择矩形报告给 Android 的 IME 光标锚点 API。帧缓冲区坐标与完整界面根视图（边到边、切口短裤）相匹配。
     */
    void updateActiveImeCaretRectangle() {
        AndroidTextInputBridge bridge = renderer.textInputBridge;
        if (bridge == null) {
            return;
        }
        if (ui.signEditor.isOpen()) {
            if (renderer.gl.surfaceWidth <= 0 || renderer.gl.surfaceHeight <= 0) {
                return;
            }
            int[] rect = scaleRectToView(
                    ui.signEditor.caretRectangle(renderer.gl.surfaceWidth, renderer.gl.surfaceHeight));
            var editor = ui.signEditor.editor().editor();
            int selectionStart = editor.displaySelectionStart();
            int selectionEnd = editor.displaySelectionEnd();
            renderer.runOnUiThread(() -> bridge.setPreeditCursorRectangle(
                    rect[0], rect[1], rect[2], rect[3], selectionStart, selectionEnd));
            return;
        }
        if (ui.uiHost == null || !ui.uiHost.focusedTextInput()) {
            return;
        }
        if (!(ui.uiHost.focusedNode() instanceof UiTextFieldWidget field)) {
            return;
        }
        float[] caret = ui.uiHost.focusedTextCaretRectangle();
        if (caret == null) {
            return;
        }
        int[] rect = scaleRectToView(new int[] {
                Math.round(caret[0]), Math.round(caret[1]),
                Math.max(1, Math.round(caret[2])), Math.max(1, Math.round(caret[3]))
        });
        int selectionStart = field.editor().displaySelectionStart();
        int selectionEnd = field.editor().displaySelectionEnd();
        renderer.runOnUiThread(() -> bridge.setPreeditCursorRectangle(
                rect[0], rect[1], rect[2], rect[3], selectionStart, selectionEnd));
    }

    private int[] scaleRectToView(int[] rect) {
        float scaleX = ui.hostViewWidth > 0 && renderer.gl.surfaceWidth > 0
                ? ui.hostViewWidth / (float) renderer.gl.surfaceWidth : 1.0f;
        float scaleY = ui.hostViewHeight > 0 && renderer.gl.surfaceHeight > 0
                ? ui.hostViewHeight / (float) renderer.gl.surfaceHeight : 1.0f;
        if (scaleX == 1.0f && scaleY == 1.0f) {
            return rect;
        }
        return new int[] {
                Math.round(rect[0] * scaleX),
                Math.round(rect[1] * scaleY),
                Math.max(1, Math.round(rect[2] * scaleX)),
                Math.max(1, Math.round(rect[3] * scaleY))
        };
    }

    /** 从 UI 线程上的 Android IME 桥接收标准化的事件。 */
    void onImeEvent(AndroidImeEvent event) {
        Objects.requireNonNull(event, "event");
        renderer.commands.add(() -> handleImeEvent(event));
    }

    private void handleImeEvent(AndroidImeEvent event) {
        if (ui.signEditor.isOpen()) {
            ui.signEditor.handleImeEvent(event);
            return;
        }
        handleFrameworkImeEvent(event);
    }

    private void handleFrameworkImeEvent(AndroidImeEvent event) {
        if (ui.uiHost == null || !ui.uiHost.focusedTextInput()
                || !(ui.uiHost.focusedNode() instanceof UiTextFieldWidget field)
                || !field.enabled()) {
            return;
        }
        var editor = field.editor();
        switch (event.kind()) {
            case COMMIT -> commitUiText(event.text());
            case PREEDIT -> ui.uiHost.textInput(new TextInputEvent.Preedit(new TextPreedit(
                    event.text(), event.caretCodePoints(), event.blockSizesCodePoints(),
                    event.blockSizesCodePoints().length > 0 ? 0 : -1)));
            case FINISH_COMPOSING -> {
                if (editor.hasComposition()) {
                    commitUiText(editor.preeditText());
                }
            }
            case COMPOSING_REGION -> {
                if (editor.hasComposition()) {
                    editor.cancelComposition();
                }
                editor.select(event.start(), event.end());
                if (!event.text().isEmpty()) {
                    int codePoints = event.text().codePointCount(0, event.text().length());
                    ui.uiHost.textInput(new TextInputEvent.Preedit(new TextPreedit(
                            event.text(), codePoints, new int[] {codePoints}, 0)));
                }
            }
            case DELETE_SURROUNDING -> {
                if (editor.hasComposition()) {
                    editor.cancelComposition();
                }
                for (int count = 0; count < event.before(); count++) {
                    ui.uiHost.key(UiKeyEvent.of(UiKey.BACKSPACE));
                }
                for (int count = 0; count < event.after(); count++) {
                    ui.uiHost.key(UiKeyEvent.of(UiKey.DELETE));
                }
            }
            case SELECT -> editor.setSelectionRange(event.start(), event.end());
            case REPLACE_ALL -> replaceUiField(field, event.text(), event.start(), event.end());
            case KEY -> dispatchUiImeKey(event);
            case COPY -> {
                String selected = editor.selectedText();
                renderer.runOnUiThread(() -> renderer.textInputBridge.setClipboardText(selected));
            }
            case CUT -> {
                String selected = editor.selectedText();
                if (!selected.isEmpty()) {
                    ui.uiHost.key(UiKeyEvent.of(UiKey.BACKSPACE));
                }
                renderer.runOnUiThread(() -> renderer.textInputBridge.setClipboardText(selected));
            }
            case PASTE -> commitUiText(event.text());
            case EDITOR_ACTION -> ui.uiHost.key(UiKeyEvent.of(UiKey.ENTER));
        }
        syncFocusedFieldMirror(field, editor);
        updateActiveImeCaretRectangle();
        ui.refreshModalState();
    }

    private void commitUiText(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        for (int index = 0; index < text.length(); ) {
            int codePoint = text.codePointAt(index);
            index += Character.charCount(codePoint);
            ui.uiHost.textInput(new TextInputEvent.CommitCodePoint(codePoint));
        }
    }

    private void replaceUiField(
            UiTextFieldWidget field, String text, int selectionStart, int selectionEnd) {
        var editor = field.editor();
        if (editor.hasComposition()) {
            editor.cancelComposition();
        }
        editor.selectAll();
        if (text == null || text.isEmpty()) {
            ui.uiHost.key(UiKeyEvent.of(UiKey.BACKSPACE));
        } else {
            commitUiText(text);
        }
        editor.setSelectionRange(selectionStart, selectionEnd);
    }

    private void dispatchUiImeKey(AndroidImeEvent event) {
        AndroidImeEvent.KeyAction action = event.keyAction();
        if (action == null) {
            return;
        }
        switch (action) {
            case DEL -> ui.uiHost.key(new UiKeyEvent(
                    UiKey.BACKSPACE, "DEL", event.shift(), event.ctrl(), false, false, 0));
            case FORWARD_DEL -> ui.uiHost.key(new UiKeyEvent(
                    UiKey.DELETE, "DELETE", event.shift(), event.ctrl(), false, false, 0));
            case LEFT -> ui.uiHost.key(new UiKeyEvent(
                    UiKey.LEFT, "LEFT", event.shift(), event.ctrl(), false, false, 0));
            case RIGHT -> ui.uiHost.key(new UiKeyEvent(
                    UiKey.RIGHT, "RIGHT", event.shift(), event.ctrl(), false, false, 0));
            case HOME -> ui.uiHost.key(new UiKeyEvent(
                    UiKey.HOME, "HOME", event.shift(), event.ctrl(), false, false, 0));
            case END -> ui.uiHost.key(new UiKeyEvent(
                    UiKey.END, "END", event.shift(), event.ctrl(), false, false, 0));
            case SELECT_ALL -> ui.uiHost.key(new UiKeyEvent(
                    UiKey.OTHER, "A", false, true, false, false, 0));
            case ESCAPE -> ui.uiHost.key(UiKeyEvent.of(UiKey.ESCAPE));
            case ENTER -> ui.uiHost.key(UiKeyEvent.of(UiKey.ENTER));
        }
    }
}
