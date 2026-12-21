package dev.modvoxel.client.text;

/**
 * 有序文本输入事件由平台窗口/IME 桥生成并由共享文本编辑模型使用。事件保持回调顺序，以便在预编辑清除之前到达的提交仅应用一次。
 */
public sealed interface TextInputEvent {

    /** 一个提交的 Unicode 代码点（GLFW 字符回调 UTF-32 约定）。 */
    record CommitCodePoint(int codePoint) implements TextInputEvent {
        public CommitCodePoint {
            if (!Character.isValidCodePoint(codePoint)) {
                throw new IllegalArgumentException("Invalid Unicode code point: " + codePoint);
            }
        }
    }

    /** 一次预编辑/组合更新（空文本会清除活动的组合）。 */
    record Preedit(TextPreedit preedit) implements TextInputEvent {
        public Preedit {
            if (preedit == null) {
                throw new IllegalArgumentException("Preedit must not be null");
            }
        }
    }

    /** IME 开/关状态变化。 */
    record ImeStatus(boolean enabled) implements TextInputEvent {
    }
}
