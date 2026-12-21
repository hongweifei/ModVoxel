package dev.modvoxel.desktop.input;

import dev.modvoxel.client.text.TextInputEvent;
import dev.modvoxel.client.text.TextPreedit;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * 每个窗口输入状态由 GLFW 回调填充，并由桌面会话/控制器每帧使用一次。跟踪边缘触发的按下/释放和按住按钮，以及未捕获光标时用于 UI 命中测试的光标坐标。
 */
public final class InputState {

    private static final int KEY_COUNT = GLFW.GLFW_KEY_LAST + 1;

    private final boolean[] keysDown = new boolean[KEY_COUNT];
    private final List<Integer> keyPresses = new ArrayList<>(4);
    private final List<Integer> keyRepeats = new ArrayList<>(4);
    private final List<TextInputEvent> textEvents = new ArrayList<>(8);
    private boolean imeEnabled;
    private boolean captured;
    private boolean leftDown;
    private boolean rightDown;
    private boolean leftPressed;
    private boolean rightPressed;
    private boolean leftReleased;
    private boolean rightReleased;
    private double mouseDx;
    private double mouseDy;
    private double cursorX;
    private double cursorY;
    private boolean hasCursor;
    private double lastCursorX;
    private double lastCursorY;
    private boolean hasLastCursor;
    private double scrollY;

    public boolean isCaptured() {
        return captured;
    }

    public void setCaptured(boolean captured) {
        this.captured = captured;
        this.hasLastCursor = false;
        this.mouseDx = 0.0;
        this.mouseDy = 0.0;
    }

    public void onCursorPos(double x, double y) {
        this.cursorX = x;
        this.cursorY = y;
        this.hasCursor = true;
        if (!captured) {
            this.lastCursorX = x;
            this.lastCursorY = y;
            this.hasLastCursor = true;
            return;
        }
        if (hasLastCursor) {
            mouseDx += x - lastCursorX;
            mouseDy += y - lastCursorY;
        }
        lastCursorX = x;
        lastCursorY = y;
        hasLastCursor = true;
    }

    public void onMouseButton(int button, int action) {
        boolean left = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
        boolean right = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        if (!left && !right) {
            return;
        }
        if (action == GLFW.GLFW_PRESS) {
            if (left) {
                leftDown = true;
                leftPressed = true;
            } else {
                rightDown = true;
                rightPressed = true;
            }
        } else if (action == GLFW.GLFW_RELEASE) {
            if (left) {
                leftDown = false;
                leftReleased = true;
            } else {
                rightDown = false;
                rightReleased = true;
            }
        }
    }

    /**
     * GLFW 滚动回调约定：正数 {@code yOffset} 为滚轮向上。偏移量保持不变，每帧消耗一次；热键循环将其减去，因此向上选择前一个槽位，向下选择下一个。Modal 界面在列表不可滚动时消耗/丢弃滚动。
     */
    public void onScroll(double offsetY) {
        scrollY += offsetY;
    }

    public void onKey(int key, int action) {
        if (key < 0 || key >= KEY_COUNT) {
            return;
        }
        if (action == GLFW.GLFW_PRESS) {
            keysDown[key] = true;
            keyPresses.add(key);
        } else if (action == GLFW.GLFW_REPEAT) {
            keyRepeats.add(key);
        } else if (action == GLFW.GLFW_RELEASE) {
            keysDown[key] = false;
        }
    }

    public void onChar(int codePoint) {
        if (Character.isValidCodePoint(codePoint)) {
            textEvents.add(new TextInputEvent.CommitCodePoint(codePoint));
        }
    }

    public void onPreedit(TextPreedit preedit) {
        textEvents.add(new TextInputEvent.Preedit(preedit == null ? TextPreedit.empty() : preedit));
    }

    public void onImeStatus(boolean enabled) {
        this.imeEnabled = enabled;
        textEvents.add(new TextInputEvent.ImeStatus(enabled));
    }

    public void clearInputs() {
        keysDown[GLFW.GLFW_KEY_ESCAPE] = false;
    }

    public boolean isKeyDown(int key) {
        return key >= 0 && key < KEY_COUNT && keysDown[key];
    }

    public boolean consumeKeyPress(int key) {
        for (int index = 0; index < keyPresses.size(); index++) {
            if (keyPresses.get(index) == key) {
                keyPresses.remove(index);
                return true;
            }
        }
        return false;
    }

    public void clearKeyPresses() {
        keyPresses.clear();
    }

    /** 排队按键的只读快照（用于抑制键诊断/测试）。 */
    public List<Integer> queuedKeyPresses() {
        return List.copyOf(keyPresses);
    }

    /** 消耗一个排队的按键重复事件来表示 {@code key}。 */
    public boolean consumeKeyRepeat(int key) {
        for (int index = 0; index < keyRepeats.size(); index++) {
            if (keyRepeats.get(index) == key) {
                keyRepeats.remove(index);
                return true;
            }
        }
        return false;
    }

    public void clearKeyRepeats() {
        keyRepeats.clear();
    }

    /** 排队按键重复事件的只读快照。 */
    public List<Integer> queuedKeyRepeats() {
        return List.copyOf(keyRepeats);
    }

    /** 按回调顺序返回并清除所有排队的文本/IME 事件。 */
    public List<TextInputEvent> drainTextEvents() {
        if (textEvents.isEmpty()) {
            return List.of();
        }
        List<TextInputEvent> drained = List.copyOf(textEvents);
        textEvents.clear();
        return drained;
    }

    /** 丢弃待提交的/预编辑文本而不触摸键状态。 */
    public void clearTextEvents() {
        textEvents.clear();
    }

    public boolean imeEnabled() {
        return imeEnabled;
    }

    /** 恢复在检查方块交互时消耗的右按钮压力。 */
    public void requeueRightPress() {
        rightDown = true;
        rightPressed = true;
    }

    public double consumeMouseDx() {
        double value = mouseDx;
        mouseDx = 0.0;
        return value;
    }

    public double consumeMouseDy() {
        double value = mouseDy;
        mouseDy = 0.0;
        return value;
    }

    public double consumeScroll() {
        double value = scrollY;
        scrollY = 0.0;
        return value;
    }

    public boolean isLeftDown() {
        return leftDown;
    }

    public boolean isRightDown() {
        return rightDown;
    }

    public boolean consumeLeftPress() {
        boolean value = leftPressed;
        leftPressed = false;
        return value;
    }

    public boolean consumeRightPress() {
        boolean value = rightPressed;
        rightPressed = false;
        return value;
    }

    public boolean consumeLeftRelease() {
        boolean value = leftReleased;
        leftReleased = false;
        return value;
    }

    public boolean consumeRightRelease() {
        boolean value = rightReleased;
        rightReleased = false;
        return value;
    }

    public double mouseX() {
        return cursorX;
    }

    public double mouseY() {
        return cursorY;
    }

    public boolean hasCursor() {
        return hasCursor;
    }
}
