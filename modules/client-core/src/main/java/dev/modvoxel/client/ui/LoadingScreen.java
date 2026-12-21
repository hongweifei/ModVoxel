package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * 世界加载/生成进度界面由平台供应商的真实区块计数器驱动。显示标题、副标题、微调器、带有“就绪/总计”文本和提示的确定进度条；动画在减少运动的情况下变为静态。
 */
public final class LoadingScreen extends UiScreen {

    /** 实时加载进度快照。 */
    public record Progress(float fraction, int ready, int total, String stage) {
        public Progress {
            fraction = Math.max(0.0f, Math.min(1.0f, Float.isFinite(fraction) ? fraction : 0.0f));
            ready = Math.max(0, ready);
            total = Math.max(0, total);
            stage = stage == null ? "" : stage;
        }
    }

    private final Supplier<Progress> progressSupplier;

    public LoadingScreen(Supplier<Progress> progressSupplier) {
        super("loading");
        this.progressSupplier = Objects.requireNonNull(progressSupplier, "progressSupplier");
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
    public void drawBackdrop(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiViewport viewport = painter.viewport();
        UiTheme.Palette palette = theme.palette();
        float width = viewport.virtualWidth();
        float height = viewport.virtualHeight();
        painter.fill(viewport.canvas(), palette.surface(), 1.0f);
        for (int band = 0; band < 8; band++) {
            float t = band / 7.0f;
            int color = UiColors.mix(palette.surface(), palette.surfaceSunken(), 0.2f + 0.6f * t);
            painter.fill(new UiRect(0.0f, height * band / 8.0f, width, height / 8.0f + 1.0f), color, 1.0f);
        }
    }

    @Override
    protected UiNode build() {
        UiHost host = host();
        UiStrings strings = host.strings();
        UiTheme theme = host.theme();
        UiViewport viewport = host.viewport();
        Progress progress = progressSupplier.get();
        float margin = theme.spacing().lg();
        float width = Math.min(viewport.virtualWidth() - margin * 2.0f, 520.0f);

        UiStack root = new UiStack();
        root.align(UiAlign.CENTER, UiAlign.CENTER);
        UiPanel panel = new UiPanel(UiPanel.Surface.GHOST).border(false).padding(theme.spacing().xl())
                .gap(theme.spacing().md()).crossAlign(UiAlign.CENTER);
        panel.width(width);
        panel.id("loading.panel");

        panel.add(new UiLabel(strings.text("loading.title"), UiTextRole.TITLE).tone(UiTone.DEFAULT)
                .align(TextAlignment.CENTER).wrap(false));
        panel.add(new UiLabel(strings.text("loading.subtitle"), UiTextRole.BODY).tone(UiTone.MUTED)
                .align(TextAlignment.CENTER).wrap(true));
        panel.add(new UiSpinner(40.0f));
        UiProgressBar bar = new UiProgressBar();
        bar.width(width - theme.spacing().xl() * 2.0f);
        bar.maximum(1.0f).value(progress.fraction()).tone(UiTone.ACCENT)
                .label(progress.stage().isEmpty() ? strings.text("loading.title") : progress.stage())
                .valueText(Math.round(progress.fraction() * 100.0f) + "%");
        panel.add(bar);
        String counter = progress.total() > 0
                ? strings.format("loading.progress", progress.ready(), progress.total())
                : strings.text("common.loading");
        panel.add(new UiLabel(counter, UiTextRole.CAPTION).tone(UiTone.MUTED)
                .align(TextAlignment.CENTER).wrap(false));
        panel.add(UiSeparator.horizontal());
        String[] tipKeys = {"loading.tip", "loading.tip2", "loading.tip3"};
        int tipIndex = host.reducedMotion() ? 0 : (int) (host.clock() / 7.0f) % tipKeys.length;
        panel.add(new UiLabel(strings.text(tipKeys[tipIndex]), UiTextRole.CAPTION).tone(UiTone.MUTED)
                .align(TextAlignment.CENTER).wrap(true));
        root.add(panel);
        return root;
    }
}
