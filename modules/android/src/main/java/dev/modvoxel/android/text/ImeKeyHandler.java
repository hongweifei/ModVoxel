package dev.modvoxel.android.text;

import android.text.Editable;
import android.view.KeyEvent;

/** 将 Android 硬件/直接键事件映射到标准化 IME 事件并镜像编辑。 */
final class ImeKeyHandler {

    private final AndroidTextInputBridge bridge;
    private final ImeMirrorText mirror;

    ImeKeyHandler(AndroidTextInputBridge bridge, ImeMirrorText mirror) {
        this.bridge = bridge;
        this.mirror = mirror;
    }

    boolean handle(KeyEvent event) {
        int key = event.getKeyCode();
        boolean shift = event.isShiftPressed();
        boolean ctrl = event.isCtrlPressed();
        int code = event.getUnicodeChar(event.getMetaState());
        if (ctrl) {
            switch (key) {
                case KeyEvent.KEYCODE_A -> {
                    mirror.selectAll();
                    bridge.dispatchEvent(AndroidImeEvent.key(
                            AndroidImeEvent.KeyAction.SELECT_ALL, false, true));
                    return true;
                }
                case KeyEvent.KEYCODE_C -> {
                    bridge.dispatchEvent(AndroidImeEvent.copy());
                    return true;
                }
                case KeyEvent.KEYCODE_X -> {
                    bridge.dispatchEvent(AndroidImeEvent.cut());
                    return true;
                }
                case KeyEvent.KEYCODE_V -> {
                    String text = bridge.getClipboardText();
                    if (!text.isEmpty()) {
                        mirror.applyText(text);
                        bridge.dispatchEvent(AndroidImeEvent.paste(text));
                    }
                    return true;
                }
                default -> {
                }
            }
        }
        if (code >= 0x20 && code != 0x7F && code != 0xFFFD) {
            String chars = new String(Character.toChars(code));
            mirror.applyText(chars);
            bridge.dispatchEvent(AndroidImeEvent.commit(chars));
            return true;
        }
        switch (key) {
            case KeyEvent.KEYCODE_DEL -> {
                mirror.deleteBackward();
                bridge.dispatchEvent(AndroidImeEvent.key(
                        AndroidImeEvent.KeyAction.DEL, false, false));
                return true;
            }
            case KeyEvent.KEYCODE_FORWARD_DEL -> {
                mirror.deleteForward();
                bridge.dispatchEvent(AndroidImeEvent.key(
                        AndroidImeEvent.KeyAction.FORWARD_DEL, false, false));
                return true;
            }
            case KeyEvent.KEYCODE_DPAD_LEFT -> {
                mirror.move(-1, shift);
                bridge.dispatchEvent(AndroidImeEvent.key(
                        AndroidImeEvent.KeyAction.LEFT, shift, false));
                return true;
            }
            case KeyEvent.KEYCODE_DPAD_RIGHT -> {
                mirror.move(1, shift);
                bridge.dispatchEvent(AndroidImeEvent.key(
                        AndroidImeEvent.KeyAction.RIGHT, shift, false));
                return true;
            }
            case KeyEvent.KEYCODE_MOVE_HOME -> {
                mirror.setSelection(0, shift);
                bridge.dispatchEvent(AndroidImeEvent.key(
                        AndroidImeEvent.KeyAction.HOME, shift, false));
                return true;
            }
            case KeyEvent.KEYCODE_MOVE_END -> {
                Editable editable = bridge.editText.getText();
                mirror.setSelection(editable.length(), shift);
                bridge.dispatchEvent(AndroidImeEvent.key(
                        AndroidImeEvent.KeyAction.END, shift, false));
                return true;
            }
            case KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                bridge.dispatchEvent(AndroidImeEvent.editorAction());
                return true;
            }
            case KeyEvent.KEYCODE_ESCAPE -> {
                bridge.dispatchEvent(AndroidImeEvent.key(
                        AndroidImeEvent.KeyAction.ESCAPE, false, false));
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
