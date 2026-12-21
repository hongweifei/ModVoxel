package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

/**
 * 断开连接/错误界面显示原因和“返回标题”操作。当运行时报告致命会话错误或多人游戏连接占位符关闭时使用；当前的客户端没有实时网络层，因此它是显式可达的/平台驱动的。
 */
public final class DisconnectScreen extends UiScreen {

    private final String reason;
    private final Runnable onTitle;
    private final Runnable onRetry;

    public DisconnectScreen(String reason, Runnable onTitle) {
        this(reason, onTitle, null);
    }

    public DisconnectScreen(String reason, Runnable onTitle, Runnable onRetry) {
        super("disconnect");
        this.reason = reason == null || reason.isBlank() ? "" : reason;
        this.onTitle = onTitle;
        this.onRetry = onRetry;
    }

    @Override
    public boolean closable() {
        return false;
    }

    @Override
    public boolean opaque() {
        return true;
    }

    @Override
    public String initialFocusId() {
        return "disconnect.back";
    }

    @Override
    public void drawBackdrop(UiPainter painter) {
        UiTheme theme = painter.theme();
        painter.fill(painter.viewport().canvas(), theme.palette().surface(), 1.0f);
    }

    @Override
    public boolean onBack() {
        if (onTitle != null) {
            onTitle.run();
        }
        return true;
    }

    @Override
    protected UiNode build() {
        UiHost host = host();
        UiStrings strings = host.strings();
        UiTheme theme = host.theme();
        UiViewport viewport = host.viewport();
        float margin = theme.spacing().lg();
        float width = Math.min(viewport.virtualWidth() - margin * 2.0f, 480.0f);
        String shownReason = reason.isEmpty() ? strings.text("disconnect.default_reason") : reason;

        UiStack root = new UiStack();
        root.align(UiAlign.CENTER, UiAlign.CENTER);
        UiPanel panel = new UiPanel(UiPanel.Surface.RAISED);
        panel.radius(UiPanel.Radius.LG).shadow(true).padding(theme.spacing().xl()).gap(theme.spacing().md());
        panel.width(width);
        panel.crossAlign(UiAlign.CENTER);
        panel.borderTone(UiTone.WARNING);
        panel.add(new UiLabel(strings.text("disconnect.title"), UiTextRole.HEADING).tone(UiTone.WARNING)
                .align(TextAlignment.CENTER).wrap(false));
        panel.add(new UiLabel(shownReason, UiTextRole.BODY).tone(UiTone.MUTED)
                .align(TextAlignment.CENTER).wrap(true));
        panel.add(UiSpacer.vertical(theme.spacing().xs()));
        if (onRetry != null) {
            UiButton retry = UiButton.primary(strings.text("disconnect.retry"), onRetry);
            retry.id("disconnect.retry");
            retry.stretch(true);
            panel.add(retry);
        }
        UiButton back = onRetry == null
                ? UiButton.primary(strings.text("disconnect.back"), () -> {
                    if (onTitle != null) {
                        onTitle.run();
                    }
                })
                : UiButton.secondary(strings.text("disconnect.back"), () -> {
                    if (onTitle != null) {
                        onTitle.run();
                    }
                });
        back.id("disconnect.back");
        back.stretch(true);
        panel.add(back);
        root.add(panel);
        return root;
    }
}
