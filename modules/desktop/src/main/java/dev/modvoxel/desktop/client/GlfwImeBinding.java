package dev.modvoxel.desktop.client;

import dev.modvoxel.client.text.TextPreedit;
import dev.modvoxel.desktop.input.ImeFocusController;
import dev.modvoxel.desktop.input.InputState;
import dev.modvoxel.desktop.input.PreeditCursorTracker;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWCharCallbackI;
import org.lwjgl.glfw.GLFWIMEStatusCallbackI;
import org.lwjgl.glfw.GLFWPreeditCallbackI;
import org.lwjgl.glfw.GLFWPreeditCandidateCallbackI;
import org.lwjgl.glfw.GLFWWindowFocusCallbackI;
import org.lwjgl.system.MemoryUtil;

import java.util.Arrays;

import static org.lwjgl.glfw.GLFW.GLFW_FALSE;
import static org.lwjgl.glfw.GLFW.GLFW_IME;
import static org.lwjgl.glfw.GLFW.GLFW_TRUE;
import static org.lwjgl.glfw.GLFW.glfwGetInputMode;
import static org.lwjgl.glfw.GLFW.glfwResetPreeditText;
import static org.lwjgl.glfw.GLFW.glfwSetCharCallback;
import static org.lwjgl.glfw.GLFW.glfwSetIMEStatusCallback;
import static org.lwjgl.glfw.GLFW.glfwSetInputMode;
import static org.lwjgl.glfw.GLFW.glfwSetPreeditCallback;
import static org.lwjgl.glfw.GLFW.glfwSetPreeditCandidateCallback;
import static org.lwjgl.glfw.GLFW.glfwSetPreeditCursorRectangle;
import static org.lwjgl.glfw.GLFW.glfwSetWindowFocusCallback;

/**
 * GLFW IME 一个 {@link ClientWindow} 的绑定：character/预编辑/IME-status/focus 回调以及来自 {@link ImeFocusController}
 * 的所有权策略。IME 仅在文本字段请求输入并且窗口获得焦点时启用；游戏按键永远不会切换它。
 */
final class GlfwImeBinding {

    private final ClientWindow window;
    private final InputState input;
    private final ImeFocusController focus = new ImeFocusController();
    private final PreeditCursorTracker cursorTracker = new PreeditCursorTracker();
    private boolean debug;
    // LWJGL 将回调作为本机上行调用传递；在窗口存在期间保留强引用。
    private GLFWCharCallbackI charCallback;
    private GLFWPreeditCallbackI preeditCallback;
    private GLFWIMEStatusCallbackI imeStatusCallback;
    private GLFWPreeditCandidateCallbackI preeditCandidateCallback;
    private GLFWWindowFocusCallbackI focusCallback;

    GlfwImeBinding(ClientWindow window, InputState input) {
        this.window = window;
        this.input = input;
    }

    void installCallbacks() {
        long handle = window.handle;
        charCallback = (glfwWindow, codepoint) -> {
            input.onChar(codepoint);
            if (debug && Character.isValidCodePoint(codepoint)) {
                imeLog("commit U+" + String.format("%04X", codepoint) + " '"
                        + new String(Character.toChars(codepoint)) + "'");
            }
        };
        glfwSetCharCallback(handle, charCallback);
        preeditCallback = (glfwWindow, preeditCount, preeditString, blockCount, blockSizes,
                focusedBlock, caret) -> {
            StringBuilder text = new StringBuilder();
            for (int index = 0; index < preeditCount; index++) {
                text.appendCodePoint(MemoryUtil.memGetInt(preeditString + 4L * index));
            }
            int[] blocks = new int[Math.max(0, blockCount)];
            for (int index = 0; index < blocks.length; index++) {
                blocks[index] = MemoryUtil.memGetInt(blockSizes + 4L * index);
            }
            String value = text.toString();
            input.onPreedit(new TextPreedit(value, caret, blocks, focusedBlock));
            if (debug) {
                imeLog(preeditCount == 0
                        ? "preedit clear"
                        : "preedit text='" + value.replace("\n", "\\n") + "' caret=" + caret
                                + " blocks=" + Arrays.toString(blocks) + " focused=" + focusedBlock);
            }
        };
        glfwSetPreeditCallback(handle, preeditCallback);
        imeStatusCallback = glfwWindow -> {
            // 即使在我们激活窗口后，GLFW 的 Win32 IME 层也可以重新激活 IME
            // 创建时禁用 GLFW_IME。状态通知永远不会被信任“启用”
            // 输入；它们仅提供执行文本字段所有权政策的机会
            // 当当前没有文本字段拥有输入时，关闭该模式。
            boolean mode = glfwGetInputMode(glfwWindow, GLFW_IME) == GLFW_TRUE;
            input.onImeStatus(mode);
            imeLog("ime-status mode=" + mode + " requested=" + focus.requested()
                    + " focused=" + focus.windowFocused());
            if (focus.shouldDisableIme(mode)) {
                glfwSetInputMode(glfwWindow, GLFW_IME, GLFW_FALSE);
                glfwResetPreeditText(glfwWindow);
                cursorTracker.reset();
                imeLog("enforced IME disabled: no text field owns input");
            }
        };
        glfwSetIMEStatusCallback(handle, imeStatusCallback);
        preeditCandidateCallback = (glfwWindow, candidatesCount, selectedIndex, pageStart, pageSize) ->
                imeLog("candidates count=" + candidatesCount + " selected=" + selectedIndex
                        + " pageStart=" + pageStart + " pageSize=" + pageSize);
        glfwSetPreeditCandidateCallback(handle, preeditCandidateCallback);
        focusCallback = (glfwWindow, focused) -> {
            boolean changed = focus.onWindowFocus(focused);
            if (changed) {
                applyImeMode(focus.active(), focused ? "window-focus" : "window-blur");
            }
            if (focused
                    && focus.shouldDisableIme(glfwGetInputMode(glfwWindow, GLFW_IME) == GLFW_TRUE)) {
                applyImeMode(false, "window-focus-no-text-field");
            }
            if (!focused) {
                resetPreedit();
                cursorTracker.reset();
                input.onPreedit(TextPreedit.empty());
                imeLog("window focus lost: composition cleared, requested=" + focus.requested());
            } else {
                imeLog("window focus gained: requested=" + focus.requested()
                        + " active=" + focus.active());
            }
        };
        glfwSetWindowFocusCallback(handle, focusCallback);
    }

    void initializeMode() {
        boolean focused = GLFW.glfwGetWindowAttrib(window.handle, GLFW.GLFW_FOCUSED) != 0;
        focus.onWindowFocus(focused);
        // 强制关闭 IME，直到真正的文本字段请求输入；GLFW/Windows 可能会重新激活它
        // 在窗口激活时，状态/焦点回调和每个帧同步强制执行。
        applyImeMode(false, "window-created");
    }

    void shutdown() {
        long handle = window.handle;
        glfwSetInputMode(handle, GLFW_IME, GLFW_FALSE);
        glfwResetPreeditText(handle);
        cursorTracker.reset();
    }

    void clearCallbacks() {
        charCallback = null;
        preeditCallback = null;
        imeStatusCallback = null;
        preeditCandidateCallback = null;
        focusCallback = null;
    }

    void setDebug(boolean enabled) {
        this.debug = enabled;
    }

    boolean isDebug() {
        return debug;
    }

    private void imeLog(String message) {
        if (debug) {
            System.out.println("[ime] " + message);
            System.out.flush();
        }
    }

    private void applyImeMode(boolean enable, String reason) {
        if (window.closed) {
            return;
        }
        long handle = window.handle;
        if (enable) {
            glfwSetInputMode(handle, GLFW_IME, GLFW_TRUE);
        } else {
            glfwResetPreeditText(handle);
            glfwSetInputMode(handle, GLFW_IME, GLFW_FALSE);
            cursorTracker.reset();
        }
        imeLog("IME " + (enable ? "enabled" : "disabled") + " reason=" + reason);
    }

    /**
     * 幂等地记录文本字段是否拥有输入焦点并应用有效的 {@code GLFW_IME} 模式（仅在请求且窗口获得焦点时启用）。游戏调用者总是通过 {@code false}；Shift 和其他游戏键从来不会调用此键。
     *
     * @return true 当有效 GLFW_IME 模式改变时
     */
    boolean syncTextInputFocus(boolean textFieldFocused) {
        if (window.closed) {
            return false;
        }
        boolean changed = focus.sync(textFieldFocused);
        long handle = window.handle;
        if (changed) {
            applyImeMode(focus.active(), "text-field-focus=" + textFieldFocused);
        } else if (focus.shouldDisableIme(glfwGetInputMode(handle, GLFW_IME) == GLFW_TRUE)) {
            // 每个帧安全网：如果平台在状态回调后面重新启用 IME
            // 返回，立即将其关闭。从不启用游戏输入。
            applyImeMode(false, "enforce-no-text-field");
        }
        return changed;
    }

    /** 当前启用 GLFW_IME 时为真（文本字段聚焦和窗口聚焦）。 */
    boolean isTextInputActive() {
        return focus.active();
    }

    /** 当文本字段请求输入焦点（独立于窗口焦点）时为 true。 */
    boolean isTextInputRequested() {
        return focus.requested();
    }

    /** 重置活动的 IME 组合（退出/取消/字段开关）。 */
    void resetPreedit() {
        if (!window.closed) {
            glfwResetPreeditText(window.handle);
            imeLog("preedit reset requested");
        }
    }

    /** 设置窗口内容区域坐标中的 IME 候选锚点（去重/钳位）。 */
    void setPreeditCursorRectangle(int x, int y, int width, int height) {
        if (window.closed) {
            return;
        }
        if (cursorTracker.update(x, y, width, height)) {
            long handle = window.handle;
            glfwSetPreeditCursorRectangle(handle,
                    cursorTracker.x(), cursorTracker.y(),
                    cursorTracker.width(), cursorTracker.height());
            imeLog("candidate-rect x=" + cursorTracker.x() + " y=" + cursorTracker.y()
                    + " w=" + cursorTracker.width() + " h=" + cursorTracker.height());
        }
    }

    /**
     * 从帧缓冲区像素设置候选锚点，将 HiDPI 帧缓冲区坐标转换为窗口内容区域坐标。重复的相同矩形不会调用 GLFW。
     */
    void setPreeditCursorRectangleFramebuffer(int x, int y, int width, int height) {
        if (window.closed) {
            return;
        }
        int[] rect = PreeditCursorTracker.fromFramebuffer(
                x, y, width, height,
                window.metrics.framebufferWidth(), window.metrics.framebufferHeight(),
                window.metrics.windowWidth(), window.metrics.windowHeight());
        if (rect != null) {
            setPreeditCursorRectangle(rect[0], rect[1], rect[2], rect[3]);
        }
    }

    /** 忘记最后一个候选矩形，因此始终发送下一个更新（字段切换/关闭）。 */
    void resetPreeditCursorRectangle() {
        cursorTracker.reset();
        imeLog("candidate-rect reset");
    }
}
