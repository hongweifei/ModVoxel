package dev.modvoxel.client.ui;

/**
 * 死亡覆盖：红色稀松布、“YOU
 * DIED”、游戏时间摘要和重生/返回标题操作。当前的客户端没有生存健康模拟，因此游戏玩法不会自动触发它；具有健康源的平台显式推送此界面（测试/演示可以通过 {@code --screen death} 显示它）。
 */
public final class DeathScreen extends UiScreen {

    private final String playtimeText;
    private final String causeText;
    private final Runnable onRespawn;
    private final Runnable onTitle;

    public DeathScreen(String playtimeText, Runnable onRespawn, Runnable onTitle) {
        this(playtimeText, "", onRespawn, onTitle);
    }

    /** @param causeText 由生存/健康来源提供的可选死亡原因详细信息 */
    public DeathScreen(String playtimeText, String causeText, Runnable onRespawn, Runnable onTitle) {
        super("death");
        this.playtimeText = playtimeText == null ? "" : playtimeText;
        this.causeText = causeText == null ? "" : causeText;
        this.onRespawn = onRespawn;
        this.onTitle = onTitle;
    }

    @Override
    public boolean closable() {
        return false;
    }

    @Override
    public String initialFocusId() {
        return "death.respawn";
    }

    @Override
    public void drawBackdrop(UiPainter painter) {
        UiTheme theme = painter.theme();
        painter.fill(painter.viewport().canvas(), theme.palette().scrim(), 0.68f);
        painter.fill(painter.viewport().canvas(), theme.palette().danger(), 0.16f);
        float vh = painter.viewport().virtualHeight();
        float vw = painter.viewport().virtualWidth();
        painter.fill(new UiRect(0.0f, 0.0f, vw, vh * 0.12f), theme.palette().scrim(), 0.35f);
        painter.fill(new UiRect(0.0f, vh * 0.88f, vw, vh * 0.12f), theme.palette().scrim(), 0.45f);
    }

    @Override
    public boolean onBack() {
        if (onRespawn != null) {
            onRespawn.run();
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
        float width = Math.min(viewport.virtualWidth() - margin * 2.0f, 420.0f);

        UiStack root = new UiStack();
        root.align(UiAlign.CENTER, UiAlign.CENTER);
        UiPanel panel = new UiPanel(UiPanel.Surface.OVERLAY);
        panel.radius(UiPanel.Radius.LG).shadow(true).padding(theme.spacing().xl()).gap(theme.spacing().md());
        panel.width(width);
        panel.crossAlign(UiAlign.CENTER);
        panel.borderTone(UiTone.DANGER);
        panel.id("death.panel");

        panel.add(new UiLabel(strings.text("death.title"), UiTextRole.TITLE).tone(UiTone.DANGER)
                .align(dev.modvoxel.client.text.TextAlignment.CENTER).wrap(false));
        panel.add(new UiLabel(strings.text("death.message"), UiTextRole.BODY).tone(UiTone.MUTED)
                .align(dev.modvoxel.client.text.TextAlignment.CENTER).wrap(true));
        if (!causeText.isEmpty()) {
            panel.add(new UiLabel(strings.format("death.cause", causeText), UiTextRole.BODY)
                    .tone(UiTone.WARNING).align(dev.modvoxel.client.text.TextAlignment.CENTER).wrap(true));
        }
        if (!playtimeText.isEmpty()) {
            panel.add(new UiLabel(strings.format("death.score", playtimeText), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).align(dev.modvoxel.client.text.TextAlignment.CENTER).wrap(false));
        }
        panel.add(UiSpacer.vertical(theme.spacing().xs()));
        UiButton respawn = UiButton.primary(strings.text("death.respawn"), () -> {
            if (onRespawn != null) {
                onRespawn.run();
            }
        });
        respawn.id("death.respawn");
        respawn.stretch(true);
        panel.add(respawn);
        UiButton title = UiButton.secondary(strings.text("death.title_action"), () -> {
            if (onTitle != null) {
                onTitle.run();
            }
        });
        title.id("death.title");
        title.stretch(true);
        panel.add(title);
        root.add(panel);
        return root;
    }
}
