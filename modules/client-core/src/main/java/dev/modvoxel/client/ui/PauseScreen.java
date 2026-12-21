package dev.modvoxel.client.ui;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * 暂停菜单：世界摘要标题、图标标记的统计卡（种子、位置、游戏时间、模式、区块、维度）、带有字幕的图标操作按钮（恢复、设置、屏幕截图、切换飞行、保存并退出、破坏性确认退出）、键盘/游戏手柄提示和分层暗淡+晕影背景。世界刻打开时暂停；回调保留原始桌面语义（屏幕截图、飞行切换、保存并退出、退出确认）。
 */
public final class PauseScreen extends UiScreen {

    /** 实时世界的快照/暂停信息卡中显示的玩家事实。 */
    public record PauseInfo(
            String worldName,
            long seed,
            double x,
            double y,
            double z,
            long playtimeSeconds,
            String dimension,
            int chunks,
            boolean flying) {
        public PauseInfo {
            worldName = worldName == null ? "" : worldName;
            dimension = dimension == null ? "" : dimension;
            playtimeSeconds = Math.max(0L, playtimeSeconds);
            chunks = Math.max(0, chunks);
        }
    }

    private final Supplier<PauseInfo> infoSupplier;
    private final Runnable onResume;
    private final Supplier<UiScreen> settingsFactory;
    private final Runnable onScreenshot;
    private final Runnable onSaveAndQuit;
    private final Runnable onQuit;
    private final Runnable onToggleFly;
    private boolean suppressResume;

    public PauseScreen(
            Supplier<PauseInfo> infoSupplier,
            Runnable onResume,
            Supplier<UiScreen> settingsFactory,
            Runnable onScreenshot,
            Runnable onSaveAndQuit,
            Runnable onQuit,
            Runnable onToggleFly) {
        super("pause");
        this.infoSupplier = Objects.requireNonNull(infoSupplier, "infoSupplier");
        this.onResume = onResume;
        this.settingsFactory = settingsFactory;
        this.onScreenshot = onScreenshot;
        this.onSaveAndQuit = onSaveAndQuit;
        this.onQuit = onQuit;
        this.onToggleFly = onToggleFly;
    }

    @Override
    public String initialFocusId() {
        return "pause.resume";
    }

    @Override
    public void drawBackdrop(UiPainter painter) {
        drawScrim(painter, 1.0f);
        UiTheme theme = painter.theme();
        UiViewport viewport = painter.viewport();
        // 面板后面微妙的中央发光以增加深度。
        painter.circle(viewport.virtualWidth() * 0.5f, viewport.virtualHeight() * 0.48f,
                Math.min(viewport.virtualWidth(), viewport.virtualHeight()) * 0.38f,
                theme.palette().accent(), 0.05f, 28);
    }

    @Override
    public void onClose() {
        if (!suppressResume && onResume != null) {
            onResume.run();
        }
    }

    @Override
    protected UiNode build() {
        UiHost host = host();
        UiStrings strings = host.strings();
        UiTheme theme = host.theme();
        UiViewport viewport = host.viewport();
        PauseInfo info = infoSupplier.get();
        boolean compact = viewport.virtualHeight() < 600.0f;
        boolean narrow = viewport.virtualWidth() < 760.0f;
        float margin = theme.spacing().md();
        float panelWidth = Math.min(viewport.virtualWidth() - margin * 2.0f, 780.0f);
        float maxHeight = Math.max(240.0f, viewport.virtualHeight() - margin * 2.0f);
        float padding = compact ? theme.spacing().md() : theme.spacing().lg();

        UiStack root = new UiStack();
        root.align(UiAlign.CENTER, UiAlign.CENTER);
        UiPanel panel = new UiPanel(UiPanel.Surface.RAISED);
        panel.radius(UiPanel.Radius.LG).shadow(true).padding(padding)
                .gap(compact ? theme.spacing().xs() : theme.spacing().sm())
                .borderTone(UiTone.BORDER_STRONG);
        panel.width(panelWidth);
        panel.maxHeight(maxHeight);
        panel.id("pause.panel");

        UiRow header = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
        UiColumn titleColumn = new UiColumn(2.0f);
        titleColumn.grow(1.0f);
        UiRow titleRow = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        titleRow.add(new PauseGlyph(UiGlyph.PAUSE, 22.0f));
        titleRow.add(new UiLabel(strings.text("pause.title"), UiTextRole.TITLE).tone(UiTone.DEFAULT).singleLine());
        titleColumn.add(titleRow);
        if (!narrow) {
            titleColumn.add(new UiLabel(strings.text("pause.subtitle"), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).singleLine());
        }
        header.add(titleColumn);
        UiLabel worldBadge = new UiLabel(info.worldName().isEmpty()
                ? strings.text("title.singleplayer") : info.worldName(), UiTextRole.LABEL)
                .tone(UiTone.MUTED).singleLine();
        worldBadge.maxWidth(Math.max(80.0f, panelWidth * 0.34f));
        header.add(worldBadge);
        panel.add(header);
        panel.add(UiSeparator.horizontal());

        UiScrollView scroll = new UiScrollView();
        scroll.grow(1.0f);
        UiColumn content = new UiColumn(compact ? theme.spacing().sm() : theme.spacing().md());
        content.crossAlign(UiAlign.STRETCH);

        UiGrid stats = new UiGrid(narrow ? 1 : 3, theme.spacing().xs());
        stats.add(statCard(strings.text("pause.seed"), Long.toString(info.seed()), UiGlyph.SEED, theme));
        stats.add(statCard(strings.text("pause.position"),
                String.format(Locale.ROOT, "%.1f, %.1f, %.1f", info.x(), info.y(), info.z()), UiGlyph.WORLDS, theme));
        stats.add(statCard(strings.text("pause.playtime"), formatPlaytime(info.playtimeSeconds()), UiGlyph.CLOCK, theme));
        stats.add(statCard(strings.text("pause.mode"),
                strings.text(info.flying() ? "pause.mode.fly" : "pause.mode.walk"), UiGlyph.FLY, theme));
        stats.add(statCard(strings.text("pause.chunks"), Integer.toString(info.chunks()), UiGlyph.CHEST, theme));
        if (!info.dimension().isEmpty()) {
            stats.add(statCard(strings.text("pause.dimension"),
                    UiNames.display(info.dimension(), strings.languageCode()), UiGlyph.STAR, theme));
        }
        content.add(stats);

        UiColumn actions = new UiColumn(compact ? theme.spacing().xxs() : theme.spacing().xs());
        actions.crossAlign(UiAlign.STRETCH);
        UiButton resume = UiButton.primary(strings.text("pause.resume"), this::resume).glyph(UiGlyph.RESUME);
        resume.id("pause.resume");
        if (!compact) {
            resume.subtitle(strings.text("pause.resume.subtitle"));
        }
        actions.add(resume);
        UiButton settings = UiButton.secondary(strings.text("pause.settings"), this::openSettings).glyph(UiGlyph.SETTINGS);
        settings.id("pause.settings");
        actions.add(settings);
        UiRow quick = new UiRow(theme.spacing().xs());
        UiButton screenshot = UiButton.secondary(strings.text("pause.screenshot"), () -> {
            if (onScreenshot != null) {
                onScreenshot.run();
            }
        }).glyph(UiGlyph.SCREENSHOT);
        screenshot.id("pause.screenshot");
        screenshot.grow(1.0f);
        quick.add(screenshot);
        UiButton fly = UiButton.secondary(strings.text("pause.fly_toggle") + ": "
                + strings.text(info.flying() ? "common.on" : "common.off"), this::toggleFly).glyph(UiGlyph.FLY);
        fly.id("pause.fly");
        fly.grow(1.0f);
        quick.add(fly);
        actions.add(quick);
        UiButton saveQuit = UiButton.secondary(strings.text("pause.save_quit"), this::saveAndQuit).glyph(UiGlyph.SAVE);
        saveQuit.id("pause.save_quit");
        actions.add(saveQuit);
        UiButton quit = UiButton.danger(strings.text("pause.quit"), this::confirmQuit).glyph(UiGlyph.QUIT);
        quit.id("pause.quit");
        actions.add(quit);
        content.add(actions);

        scroll.setContent(content);
        panel.add(scroll);

        if (!narrow) {
            UiRow footer = new UiRow(theme.spacing().sm()).crossAlign(UiAlign.CENTER);
            footer.add(new UiLabel(strings.text("pause.hints"), UiTextRole.CAPTION)
                    .tone(UiTone.MUTED).singleLine());
            panel.add(footer);
        }

        root.add(panel);
        return root;
    }

    private UiNode statCard(String label, String value, UiGlyph glyph, UiTheme theme) {
        UiPanel card = new UiPanel(UiPanel.Surface.SUNKEN).border(true).radius(UiPanel.Radius.SM)
                .padding(theme.spacing().sm()).gap(2.0f);
        UiRow top = new UiRow(theme.spacing().xs()).crossAlign(UiAlign.CENTER);
        top.add(new PauseGlyph(glyph, 14.0f));
        top.add(new UiLabel(label, UiTextRole.CAPTION).tone(UiTone.MUTED).singleLine());
        card.add(top);
        card.add(new UiLabel(value, UiTextRole.LABEL).singleLine());
        return card;
    }

    private void resume() {
        suppressResume = false;
        if (host() != null) {
            host().pop();
        }
    }

    private void openSettings() {
        if (settingsFactory != null && host() != null) {
            UiScreen settings = settingsFactory.get();
            if (settings != null) {
                host().push(settings);
            }
        }
    }

    private void toggleFly() {
        if (onToggleFly != null) {
            onToggleFly.run();
        }
        rebuild();
    }

    private void saveAndQuit() {
        suppressResume = true;
        if (onSaveAndQuit != null) {
            onSaveAndQuit.run();
        }
        if (host() != null) {
            host().pop();
        }
    }

    /** 打开退出确认对话框（也由确定性演示/调整大小工具使用）。 */
    public void requestQuitConfirmation() {
        confirmQuit();
    }

    private void confirmQuit() {
        if (host() == null) {
            return;
        }
        UiStrings strings = host().strings();
        host().pushModal(new UiConfirmDialog(
                "pause.quit.confirm",
                "pause.quit_confirm.title",
                strings.text("pause.quit_confirm.body"),
                "pause.quit_confirm.action",
                "common.cancel",
                true,
                () -> {
                    suppressResume = true;
                    if (host() != null && host().topScreen() == this) {
                        host().pop();
                    }
                    if (onQuit != null) {
                        onQuit.run();
                    }
                },
                null));
    }

    static String formatPlaytime(long seconds) {
        long safe = Math.max(0L, seconds);
        long hours = safe / 3600L;
        long minutes = (safe % 3600L) / 60L;
        long secs = safe % 60L;
        return String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, secs);
    }

    private static final class PauseGlyph extends UiNode {
        private final UiGlyph glyph;

        PauseGlyph(UiGlyph glyph, float size) {
            this.glyph = glyph;
            size(size, size);
        }

        @Override
        public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
            float w = hasFixedWidth() ? preferredWidth() : 18.0f;
            float h = hasFixedHeight() ? preferredHeight() : 18.0f;
            return clampSize(Math.min(w, availableWidth), Math.min(h, availableHeight));
        }

        @Override
        public void draw(UiPainter painter) {
            UiGlyphs.draw(painter, glyph, bounds(), painter.theme().palette().accent(), 1.0f);
        }
    }
}
