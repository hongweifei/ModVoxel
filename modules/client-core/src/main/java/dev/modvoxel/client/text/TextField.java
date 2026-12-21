package dev.modvoxel.client.text;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * 用占位符、焦点状态和可选验证包裹 {@link TextEditor} 的有界文本字段。字段边界和命中测试由 UI 层（符号编辑器渲染器/会话）提供，因此该模型保持平台中立且与渲染器无关。
 */
public final class TextField {

    private final String id;
    private final TextEditor editor;
    private final String placeholder;
    private final Predicate<String> validator;
    private boolean focused;

    public TextField(String id, String initialText, String placeholder, int maxLengthCodePoints) {
        this(id, initialText, placeholder, maxLengthCodePoints, null);
    }

    public TextField(
            String id,
            String initialText,
            String placeholder,
            int maxLengthCodePoints,
            Predicate<String> validator) {
        this.id = Objects.requireNonNull(id, "id");
        this.editor = new TextEditor(initialText == null ? "" : initialText, maxLengthCodePoints, false);
        this.placeholder = placeholder == null ? "" : placeholder;
        this.validator = validator;
    }

    public String id() {
        return id;
    }

    public TextEditor editor() {
        return editor;
    }

    public String placeholder() {
        return placeholder;
    }

    public String value() {
        return editor.text();
    }

    public boolean focused() {
        return focused;
    }

    public boolean setFocused(boolean focused) {
        if (this.focused == focused) {
            return false;
        }
        this.focused = focused;
        return true;
    }

    /** 当验证器存在并且提交的文本满足它时为真。 */
    public boolean isValid() {
        if (validator == null) {
            return true;
        }
        return validator.test(editor.text());
    }

    /** 显示包含活动预编辑的文本，或在空且未聚焦时显示占位符。 */
    public String displayValue() {
        String value = editor.displayText();
        if (value.isEmpty() && !focused && !placeholder.isEmpty()) {
            return placeholder;
        }
        return value;
    }
}
