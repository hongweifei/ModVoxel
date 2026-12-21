package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextField;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 收集单行文本的模态对话框（世界名称、未来模组设置）。确认之前运行验证；验证消息内嵌显示，并且对话框保持打开状态。Esc 或 Cancel 会弹出对话框并触发 {@code onCancel} 一次。
 */
public final class UiTextPromptDialog extends UiModalDialog {

    private final String bodyKey;
    private final String confirmLabelKey;
    private final String cancelLabelKey;
    private final Function<String, String> validator;
    private final Consumer<String> onConfirm;
    private final Runnable onCancel;
    private final TextField field;
    private String errorMessage = "";
    private boolean resolved;

    public UiTextPromptDialog(
            String id,
            String titleKey,
            String bodyKey,
            String initialValue,
            String placeholder,
            String confirmLabelKey,
            String cancelLabelKey,
            Function<String, String> validator,
            Consumer<String> onConfirm,
            Runnable onCancel) {
        super(id, titleKey);
        this.bodyKey = bodyKey == null ? "" : bodyKey;
        this.confirmLabelKey = confirmLabelKey == null ? "common.confirm" : confirmLabelKey;
        this.cancelLabelKey = cancelLabelKey == null ? "common.cancel" : cancelLabelKey;
        this.validator = validator;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
        this.field = new TextField(id + ".input", initialValue == null ? "" : initialValue,
                placeholder == null ? "" : placeholder, 64);
    }

    public TextField inputField() {
        return field;
    }

    public String errorMessage() {
        return errorMessage;
    }

    @Override
    public String initialFocusId() {
        return id() + ".input";
    }

    @Override
    protected UiNode buildBody(UiStrings strings, UiTheme theme) {
        UiColumn column = new UiColumn(theme.spacing().sm()).crossAlign(UiAlign.STRETCH);
        if (!bodyKey.isEmpty()) {
            column.add(new UiLabel(strings.text(bodyKey), UiTextRole.BODY).tone(UiTone.MUTED).wrap(true));
        }
        UiTextFieldWidget input = new UiTextFieldWidget(field);
        input.id(id() + ".input");
        input.onSubmit(value -> submit());
        input.onValueChanged(() -> {
            if (!errorMessage.isEmpty()) {
                errorMessage = "";
                rebuild();
            }
        });
        column.add(input);
        if (!errorMessage.isEmpty()) {
            column.add(new UiLabel(errorMessage, UiTextRole.CAPTION).tone(UiTone.DANGER).wrap(true)
                    .id(id() + ".error"));
        }
        return column;
    }

    @Override
    protected void addFooterActions(UiRow footer, UiStrings strings) {
        footer.add(new UiSpacer());
        UiButton cancel = UiButton.secondary(strings.text(cancelLabelKey), this::cancel);
        cancel.id("dialog.cancel");
        footer.add(cancel);
        UiButton confirm = UiButton.primary(strings.text(confirmLabelKey), this::submit);
        confirm.id("dialog.confirm");
        footer.add(confirm);
    }

    private void cancel() {
        if (resolved) {
            return;
        }
        resolved = true;
        if (host() != null && host().topScreen() == this) {
            host().pop();
        }
        if (onCancel != null) {
            onCancel.run();
        }
    }

    private void submit() {
        if (resolved) {
            return;
        }
        String value = field.value();
        String error = validator == null ? null : validator.apply(value);
        if (error != null && !error.isEmpty()) {
            errorMessage = error;
            rebuild();
            return;
        }
        resolved = true;
        if (host() != null && host().topScreen() == this) {
            host().pop();
        }
        if (onConfirm != null) {
            onConfirm.accept(value == null ? "" : value.trim());
        }
    }

    @Override
    public void onClose() {
        if (!resolved) {
            resolved = true;
            if (onCancel != null) {
                onCancel.run();
            }
        }
    }
}
