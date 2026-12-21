package dev.modvoxel.android.text;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.Selection;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import dev.modvoxel.android.log.AndroidModLogFactory;

import java.util.Objects;

/**
 * 用于共享 Unicode 编辑器的隐藏 Android 文本字段桥。
 *
 * <p>透明、无覆盖的 {@link ImeEditText} 是 IME 目标。IME 操作通过 {@link ImeConnection} 到达，硬件/软键事件通过 {@link ImeKeyHandler} 到达，镜像编辑通过 {@link ImeMirrorText} 到达，光标锚点更新通过 {@link ImeCursorAnchor} 到达。所有这些都归一化为 GL 线程所有者通过
 * {@link AndroidTextInputController} 消耗的 {@link AndroidImeEvent}。可编辑镜像在 UI 线程上更新，用于 IME 自己的查询/选择，而权威提交文本和组合则位于 GL 线程上的共享模型中。</p>
 */
public final class AndroidTextInputBridge {

    private static final String TAG = AndroidModLogFactory.TAG;

    /** 在 UI 线程上接收标准化的事件；实现将它们转发到 GL 线程。 */
    public interface Listener {
        void onEvent(AndroidImeEvent event);
    }

    final Context context;
    final ImeEditText editText;
    Listener listener;
    private final TextWatcherProxy watcher = new TextWatcherProxy();
    volatile boolean active;
    boolean mirrorComposing;
    int mirrorCompositionStart;
    String mirrorPreeditText = "";
    int internalEdits;
    private final ImeMirrorText mirror;
    private final ImeKeyHandler keyHandler;
    private final ImeCursorAnchor cursorAnchor;

    public AndroidTextInputBridge(Context context, ImeEditText editText) {
        this.context = Objects.requireNonNull(context, "context");
        this.editText = Objects.requireNonNull(editText, "editText");
        this.mirror = new ImeMirrorText(this);
        this.keyHandler = new ImeKeyHandler(this, mirror);
        this.cursorAnchor = new ImeCursorAnchor(this);
        editText.setSingleLine(true);
        editText.setCursorVisible(false);
        editText.setHighlightColor(Color.TRANSPARENT);
        editText.setBackground(null);
        editText.addTextChangedListener(watcher);
        editText.attach(this);
    }

    public void setListener(Listener listener) {
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    /** 确实如此，虽然该桥拥有一个活动文本字段并且应该控制游戏输入。 */
    public boolean isTextFieldFocused() {
        return active;
    }

    /** 聚焦隐藏编辑器并请求平台软键盘。 */
    public void focusField(String displayText, int selectionStart, int selectionEnd) {
        focusField(displayText, selectionStart, selectionEnd, true);
    }

    /**
     * 聚焦隐藏的编辑器。以编程方式聚焦的 UI 字段可以传递 {@code showSoftInput=false}，因此仅当用户点击该字段时键盘才会打开。
     */
    public void focusField(
            String displayText, int selectionStart, int selectionEnd, boolean showSoftInput) {
        Objects.requireNonNull(displayText, "displayText");
        int start = mirror.clampSelection(selectionStart, selectionEnd, displayText.length());
        int end = mirror.clampSelection(selectionEnd, selectionStart, displayText.length());
        synchronized (this) {
            internalEdits++;
            try {
                editText.setText(displayText);
                Selection.setSelection(editText.getText(), start, end);
            } finally {
                internalEdits--;
            }
        }
        active = true;
        cursorAnchor.reset();
        editText.requestFocus();
        if (showSoftInput) {
            showSoftKeyboard();
        }
    }

    /** 请求当前焦点隐藏编辑器的软键盘。 */
    public void showSoftKeyboard() {
        if (!active) {
            return;
        }
        InputMethodManager manager = inputMethodManager();
        editText.post(() -> {
            if (!active) {
                return;
            }
            boolean shown = manager.showSoftInput(
                    editText, InputMethodManager.SHOW_IMPLICIT);
            if (!shown) {
                Log.w(TAG, "Soft keyboard request returned false for the focused text field; "
                        + "the InputConnection remains active for hardware/IME input");
            }
        });
    }

    /** 清除焦点并隐藏软键盘。 */
    public void clearFocus() {
        if (!active) {
            return;
        }
        InputMethodManager manager = inputMethodManager();
        if (editText.getWindowToken() != null) {
            manager.hideSoftInputFromWindow(editText.getWindowToken(), 0);
        }
        editText.clearFocus();
        active = false;
        mirrorComposing = false;
        mirrorCompositionStart = 0;
        mirrorPreeditText = "";
        cursorAnchor.reset();
        synchronized (this) {
            internalEdits++;
            try {
                editText.setText("");
            } finally {
                internalEdits--;
            }
        }
    }

    /** 将 GL 线程模型更新镜像回隐藏的可编辑区域（绝不会在组合期间）。 */
    public void syncFromModel(String displayText, int selectionStart, int selectionEnd) {
        Objects.requireNonNull(displayText, "displayText");
        if (!active) {
            return;
        }
        int start = mirror.clampSelection(selectionStart, selectionEnd, displayText.length());
        int end = mirror.clampSelection(selectionEnd, selectionStart, displayText.length());
        Editable editable = editText.getText();
        String current = editable.toString();
        synchronized (this) {
            internalEdits++;
            try {
                if (!current.equals(displayText)) {
                    editText.setText(displayText);
                    editable = editText.getText();
                }
                Selection.setSelection(editable, start, end);
            } finally {
                internalEdits--;
            }
        }
    }

    /**
     * 通过 {@link InputMethodManager#updateCursorAnchorInfo} 将帧缓冲区像素中的焦点编辑器插入符号矩形报告给活动的 IME。该矩形在与根视图相同的左上角坐标空间中携带 {@code (left, top, width, height)}；几何/选择未更改的重复更新将被忽略。
     */
    public void setPreeditCursorRectangle(
            int left, int top, int width, int height, int selectionStart, int selectionEnd) {
        cursorAnchor.update(left, top, width, height, selectionStart, selectionEnd);
    }

    /** 读取平台主剪贴板文本。 */
    public String getClipboardText() {
        ClipboardManager clipboard = clipboardManager();
        if (clipboard == null) {
            throw new IllegalStateException("ClipboardService unavailable for text input");
        }
        ClipData.Item item = clipboard.getPrimaryClip() != null
                ? clipboard.getPrimaryClip().getItemAt(0)
                : null;
        if (item == null) {
            return "";
        }
        String text = item.coerceToText(context).toString();
        return text == null ? "" : text;
    }

    /** 将文本写入 UI 线程上的平台主剪贴板。 */
    public void setClipboardText(String text) {
        Objects.requireNonNull(text, "text");
        ClipboardManager clipboard = clipboardManager();
        if (clipboard == null) {
            throw new IllegalStateException("ClipboardService unavailable for text input");
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("ModVoxel text", text));
    }

    /** 处理传递到隐藏编辑器的硬件/直接键盘键。 */
    public boolean handleHardwareKey(KeyEvent event) {
        if (event == null || event.getAction() != KeyEvent.ACTION_DOWN || !active) {
            return false;
        }
        return keyHandler.handle(event);
    }

    /** 处理 {@link android.view.inputmethod.BaseInputConnection#sendKeyEvent} 中的键事件。 */
    public boolean handleSoftKey(KeyEvent event) {
        if (event == null || event.getAction() != KeyEvent.ACTION_DOWN || !active) {
            return false;
        }
        return keyHandler.handle(event);
    }

    void dispatchEvent(AndroidImeEvent event) {
        Listener current = listener;
        if (current != null) {
            current.onEvent(event);
        }
    }

    InputMethodManager inputMethodManager() {
        Objects.requireNonNull(context, "context");
        return (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
    }

    private ClipboardManager clipboardManager() {
        return (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
    }

    /** Android IME 使用的可编辑目标。 */
    public static final class ImeEditText extends EditText {

        private AndroidTextInputBridge bridge;

        public ImeEditText(Context context) {
            super(context);
            setAlpha(0.0f);
            setBackground(null);
            setTextColor(Color.TRANSPARENT);
            setCursorVisible(false);
            setFocusable(true);
            setFocusableInTouchMode(true);
            setClickable(false);
        }

        void attach(AndroidTextInputBridge bridge) {
            this.bridge = Objects.requireNonNull(bridge, "bridge");
        }

        @Override
        public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
            outAttrs.inputType = EditorInfo.TYPE_CLASS_TEXT
                    | EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
            outAttrs.imeOptions = EditorInfo.IME_ACTION_DONE
                    | EditorInfo.IME_FLAG_NO_EXTRACT_UI
                    | EditorInfo.IME_FLAG_NO_FULLSCREEN;
            outAttrs.initialSelStart = Selection.getSelectionStart(getText());
            outAttrs.initialSelEnd = Selection.getSelectionEnd(getText());
            return bridge.newInputConnection(this);
        }

        @Override
        public boolean onKeyDown(int keyCode, KeyEvent event) {
            if (bridge.isTextFieldFocused() && bridge.handleHardwareKey(event)) {
                return true;
            }
            return super.onKeyDown(keyCode, event);
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            if (bridge.isTextFieldFocused() && bridge.handledKeyCode(keyCode)) {
                return true;
            }
            return super.onKeyUp(keyCode, event);
        }
    }

    /** 返回绑定到隐藏编辑器的连接。 */
    InputConnection newInputConnection(View targetView) {
        return new ImeConnection(this, targetView);
    }

    /** 对于该桥消耗其下行事件的关键代码来说，这是正确的。 */
    boolean handledKeyCode(int keyCode) {
        return switch (keyCode) {
            case KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_FORWARD_DEL,
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                    KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.KEYCODE_MOVE_END,
                    KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                    KeyEvent.KEYCODE_ESCAPE,
                    KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_V -> true;
            default -> false;
        };
    }

    private final class TextWatcherProxy implements android.text.TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        @Override
        public void afterTextChanged(Editable s) {
            synchronized (AndroidTextInputBridge.this) {
                if (internalEdits > 0 || !active || listener == null) {
                    return;
                }
                dispatchEvent(AndroidImeEvent.replaceAll(
                        s.toString(),
                        Selection.getSelectionStart(s),
                        Selection.getSelectionEnd(s)));
            }
        }
    }
}
