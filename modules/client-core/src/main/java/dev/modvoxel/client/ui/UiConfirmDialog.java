package dev.modvoxel.client.ui;

/**
 * 具有取消和确认操作的确认模式。确认或取消会弹出对话框并仅触发一次匹配的回调；使用 Esc 取消视为取消。
 */
public class UiConfirmDialog extends UiModalDialog {

    private final String body;
    private final String confirmLabelKey;
    private final String cancelLabelKey;
    private final boolean destructive;
    private final Runnable onConfirm;
    private final Runnable onCancel;
    private boolean resolved;

    public UiConfirmDialog(
            String id,
            String titleKey,
            String body,
            String confirmLabelKey,
            String cancelLabelKey,
            boolean destructive,
            Runnable onConfirm,
            Runnable onCancel) {
        super(id, titleKey);
        this.body = body == null ? "" : body;
        this.confirmLabelKey = confirmLabelKey == null ? "common.confirm" : confirmLabelKey;
        this.cancelLabelKey = cancelLabelKey == null ? "common.cancel" : cancelLabelKey;
        this.destructive = destructive;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
    }

    public boolean destructive() {
        return destructive;
    }

    public boolean resolved() {
        return resolved;
    }

    @Override
    protected UiNode buildBody(UiStrings strings, UiTheme theme) {
        return new UiLabel(body, UiTextRole.BODY).tone(UiTone.MUTED).wrap(true).id(id() + ".body");
    }

    @Override
    protected void addFooterActions(UiRow footer, UiStrings strings) {
        footer.add(new UiSpacer());
        UiButton cancel = UiButton.secondary(strings.text(cancelLabelKey), this::cancel);
        cancel.id("dialog.cancel");
        footer.add(cancel);
        UiButton confirm = destructive
                ? UiButton.danger(strings.text(confirmLabelKey), this::confirm)
                : UiButton.primary(strings.text(confirmLabelKey), this::confirm);
        confirm.id("dialog.confirm");
        footer.add(confirm);
    }

    @Override
    public String initialFocusId() {
        return destructive ? "dialog.cancel" : "dialog.confirm";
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

    private void confirm() {
        if (resolved) {
            return;
        }
        resolved = true;
        if (host() != null && host().topScreen() == this) {
            host().pop();
        }
        if (onConfirm != null) {
            onConfirm.run();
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
