package dev.modvoxel.desktop.input;

import dev.modvoxel.client.text.SignEditor;
import dev.modvoxel.client.text.TextEditor;
import dev.modvoxel.client.text.TextInputEvent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 模态符号编辑器的确定性键盘和 IME 事件路由。
 *
 * <p>该路由器独立于 GLFW 窗口，因此测试可以使用 {@link InputState} 和假 {@link Host} 来驱动它。当文本字段聚焦时，原始按键会应用于活动的 {@link TextEditor} 或被丢弃，绝不会传到游戏热键/移动处理。当 IME 提交或预编辑更新与键事件发生在同一帧时（例如用于选择或取消候选词的 Enter 或 Escape），这些键事件归 IME 处理并被抑制，不会保存/关闭告示牌编辑器或插入原始拉丁文本。</p>
 */
public final class SignEditorInput {

    /** 路由器所需的平台服务；通过桌面会话和测试来实现。 */
    public interface Host {
        boolean isKeyDown(int glfwKey);

        String clipboardText();

        void setClipboardText(String text);

        /** 要求 window/IME 中止本机组合。 */
        void resetPreedit();
    }

    /** 密钥处理路径请求的高级操作。 */
    public enum Action {
        NONE,
        SAVE,
        CANCEL
    }

    /**
     * @param action 保存/取消请求，或 {@link Action#NONE}
     * @param lineChanged 活动标志线已更改（调用者应重置候选矩形）
     * @param textChanged 文本或插入符号可能已更改（调用者应刷新候选矩形）
     * @param suppressedKeys 看到这个帧的原始密钥代码是故意不路由到游戏的
     */
    public record Result(Action action, boolean lineChanged, boolean textChanged,
            List<Integer> suppressedKeys) {
        public Result {
            Objects.requireNonNull(action, "action");
            suppressedKeys = List.copyOf(suppressedKeys);
        }
    }

    private SignEditorInput() {
    }

    public static Result handle(InputState input, SignEditor editor, Host host) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(editor, "editor");
        Objects.requireNonNull(host, "host");
        TextEditor field = editor.editor();

        boolean hadComposition = field.hasComposition();
        boolean sawTextPreedit = false;
        boolean commitReplacedComposition = false;
        boolean textChanged = false;
        for (TextInputEvent event : input.drainTextEvents()) {
            if (event instanceof TextInputEvent.CommitCodePoint commit) {
                // commit() 恰好替换活动的预编辑一次；稍后附加代码点。
                if (field.hasComposition()) {
                    commitReplacedComposition = true;
                }
                field.commit(new String(Character.toChars(commit.codePoint())));
                textChanged = true;
            } else if (event instanceof TextInputEvent.Preedit preedit) {
                // 预编辑仅覆盖编辑器；它从不写入提交的文本。
                if (!preedit.preedit().text().isEmpty()) {
                    sawTextPreedit = true;
                }
                field.applyPreedit(preedit.preedit());
                textChanged = true;
            }
            // TextInputEvent.ImeStatus 是信息性的；它永远不会切换 IME 模式。
        }
        boolean imeOwnedKeys = hadComposition || sawTextPreedit || commitReplacedComposition;

        Action action = Action.NONE;
        boolean lineChanged = false;
        boolean changed = textChanged;
        if (imeOwnedKeys) {
            // IME 这个帧消耗了候选选择键。如果组合仍然处于活动状态，
            // Escape 在本地取消；否则 Escape/Enter 只是关闭 IME 交互
            // 并且不得关闭或保存标志编辑器。
            if (field.hasComposition() && input.consumeKeyPress(GLFW.GLFW_KEY_ESCAPE)) {
                field.cancelComposition();
                host.resetPreedit();
                changed = true;
            }
        } else if (field.hasComposition()) {
            // 组合处于活动状态，本帧不提交：IME 处理全部文本按键；仅有
            // Escape 在本地取消组合。
            if (input.consumeKeyPress(GLFW.GLFW_KEY_ESCAPE)) {
                field.cancelComposition();
                host.resetPreedit();
                changed = true;
            }
        } else {
            boolean ctrl = host.isKeyDown(GLFW.GLFW_KEY_LEFT_CONTROL)
                    || host.isKeyDown(GLFW.GLFW_KEY_RIGHT_CONTROL);
            boolean shift = host.isKeyDown(GLFW.GLFW_KEY_LEFT_SHIFT)
                    || host.isKeyDown(GLFW.GLFW_KEY_RIGHT_SHIFT);
            if (pressed(input, GLFW.GLFW_KEY_ESCAPE)) {
                action = Action.CANCEL;
            } else if (pressed(input, GLFW.GLFW_KEY_ENTER) || pressed(input, GLFW.GLFW_KEY_KP_ENTER)) {
                action = Action.SAVE;
            } else {
                if (ctrl && pressed(input, GLFW.GLFW_KEY_A)) {
                    field.selectAll();
                    changed = true;
                }
                if (ctrl && pressed(input, GLFW.GLFW_KEY_C)) {
                    host.setClipboardText(field.copySelection());
                }
                if (ctrl && pressed(input, GLFW.GLFW_KEY_X)) {
                    host.setClipboardText(field.cutSelection());
                    changed = true;
                }
                if (ctrl && pressed(input, GLFW.GLFW_KEY_V)) {
                    field.paste(host.clipboardText());
                    changed = true;
                }
                int backspaces = keySteps(input, GLFW.GLFW_KEY_BACKSPACE);
                for (int step = 0; step < backspaces; step++) {
                    field.deleteBackward();
                }
                int deletes = keySteps(input, GLFW.GLFW_KEY_DELETE);
                for (int step = 0; step < deletes; step++) {
                    field.deleteForward();
                }
                int leftSteps = keySteps(input, GLFW.GLFW_KEY_LEFT);
                for (int step = 0; step < leftSteps; step++) {
                    if (ctrl) {
                        field.moveWord(-1, shift);
                    } else {
                        field.moveCaret(-1, shift);
                    }
                }
                int rightSteps = keySteps(input, GLFW.GLFW_KEY_RIGHT);
                for (int step = 0; step < rightSteps; step++) {
                    if (ctrl) {
                        field.moveWord(1, shift);
                    } else {
                        field.moveCaret(1, shift);
                    }
                }
                if (backspaces + deletes + leftSteps + rightSteps > 0) {
                    changed = true;
                }
                if (pressed(input, GLFW.GLFW_KEY_HOME)) {
                    field.moveToStart(shift);
                    changed = true;
                }
                if (pressed(input, GLFW.GLFW_KEY_END)) {
                    field.moveToEnd(shift);
                    changed = true;
                }
                boolean previousLine = pressed(input, GLFW.GLFW_KEY_UP)
                        || (shift && pressed(input, GLFW.GLFW_KEY_TAB));
                boolean nextLine = pressed(input, GLFW.GLFW_KEY_DOWN)
                        || (!shift && pressed(input, GLFW.GLFW_KEY_TAB));
                if (previousLine && !nextLine) {
                    int before = editor.activeLine();
                    editor.focusPreviousLine();
                    lineChanged = editor.activeLine() != before || lineChanged;
                } else if (nextLine) {
                    int before = editor.activeLine();
                    editor.focusNextLine();
                    lineChanged = editor.activeLine() != before || lineChanged;
                }
                if (lineChanged) {
                    host.resetPreedit();
                    changed = true;
                }
            }
        }

        // 任何未使用的键事件（WASD，1-9，F3，原始拼音字母，……）都被放置在此处
        // 并报告 --ime-debug 日志记录。它永远无法达到游戏动作。
        List<Integer> suppressed = new ArrayList<>(input.queuedKeyPresses());
        suppressed.addAll(input.queuedKeyRepeats());
        input.clearKeyPresses();
        input.clearKeyRepeats();
        return new Result(action, lineChanged, changed, suppressed);
    }

    private static boolean pressed(InputState input, int key) {
        if (input.consumeKeyPress(key)) {
            return true;
        }
        return input.consumeKeyRepeat(key);
    }

    /**
     * 耗尽一次按键和可重复编辑键的每个排队重复，因此不会在帧末尾无提示地丢失重复事件。返回要应用的编辑步骤数。
     */
    private static int keySteps(InputState input, int key) {
        int steps = 0;
        while (input.consumeKeyPress(key)) {
            steps++;
        }
        while (input.consumeKeyRepeat(key)) {
            steps++;
        }
        return steps;
    }
}
