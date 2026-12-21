package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.Locale;

/**
 * 重新设计的 F3 调试覆盖：分段面板（性能/世界/渲染器），带有 FPS 和帧时间历史图表、内存使用情况栏、位置/生物群系/目标/实体/区块计数和后端详细信息。部分标签使用本地化字符串。当 {@code minimal} 为 true（或视口非常小）时，仅绘制紧凑的汇总线集。
 */
public final class DebugOverlayView {

    private DebugOverlayView() {
    }

    public static void draw(UiPainter painter, DebugInfo info, DebugHistory history, boolean minimal) {
        if (info == null) {
            return;
        }
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        UiStrings strings = painter.strings();
        UiViewport viewport = painter.viewport();
        if (viewport.framebufferWidth() <= 0 || viewport.framebufferHeight() <= 0) {
            return;
        }
        UiRect safe = viewport.safeRect();
        float margin = theme.spacing().sm();
        float panelWidth = Math.min(400.0f, viewport.virtualWidth() - margin * 2.0f);
        float pad = theme.spacing().md();
        float labelHeight = painter.measureHeight(UiTextRole.LABEL);
        float captionHeight = painter.measureHeight(UiTextRole.CAPTION);
        float lineHeight = painter.measureHeight(UiTextRole.BODY) + 2.0f;
        float sectionHeight = captionHeight + 3.0f;
        boolean compact = viewport.virtualHeight() < 520.0f;
        boolean shortMode = minimal || compact;

        float contentHeight;
        if (shortMode) {
            contentHeight = labelHeight + lineHeight * 2.0f + 2.0f;
        } else {
            contentHeight = labelHeight + 4.0f
                    + sectionHeight + lineHeight * 3.0f + 4.0f
                    + 3.0f * (captionHeight + 2.0f + GRAPH_HEIGHT + 4.0f)
                    + sectionHeight + lineHeight * 7.0f + 4.0f
                    + sectionHeight + lineHeight * 2.0f + 4.0f;
        }
        float panelHeight = contentHeight + pad * 2.0f;
        UiRect panel = new UiRect(safe.x() + margin, safe.y() + margin, panelWidth, panelHeight);
        painter.fillRound(panel, theme.radii().md(), palette.surfaceOverlay(), 0.90f);
        painter.strokeRound(panel, theme.radii().md(), theme.borders().regular(), palette.borderStrong(), 0.95f);

        float x = panel.x() + pad;
        float right = panel.x1() - pad;
        float y = panel.y() + pad;
        String title = strings.text("debug.title") + "  \u00b7  F3";
        painter.text(title, x, y, UiTextRole.LABEL, palette.accent(), 1.0f, TextAlignment.LEFT);
        painter.textRight("FPS " + format(info.fps(), 1), right, y + labelHeight * 0.5f, UiTextRole.LABEL,
                palette.text(), 1.0f);
        y += labelHeight + 4.0f;

        if (shortMode) {
            painter.text("FPS " + format(info.fps(), 1) + "   FRAME " + format(info.frameMillis(), 2) + " ms   "
                    + info.loadedChunks() + " chunks   " + info.particles() + " particles", x, y,
                    UiTextRole.CAPTION, palette.textMuted(), 1.0f, TextAlignment.LEFT);
            y += lineHeight;
            painter.text(String.format(Locale.ROOT, "POS %.1f %.1f %.1f   %s", info.x(), info.y(), info.z(), info.biome()),
                    x, y, UiTextRole.CAPTION, palette.textMuted(), 1.0f, TextAlignment.LEFT);
            return;
        }

        // 表演部分。
        y = section(painter, strings.text("debug.performance"), x, y, sectionHeight);
        painter.text(String.format(Locale.ROOT, "FPS %.1f   FRAME %.2f ms   FRAMES %d",
                info.fps(), info.frameMillis(), info.renderedFrames()), x, y, UiTextRole.BODY, palette.text(), 1.0f,
                TextAlignment.LEFT);
        y += lineHeight;
        String memory = String.format(Locale.ROOT, "%d / %d MB", info.memoryUsedMb(), info.memoryTotalMb());
        UiRect memoryTrack = new UiRect(x, y + 4.0f, right - x, 5.0f);
        painter.fillRound(memoryTrack, 2.5f, palette.surfaceSunken(), 0.95f);
        float memoryFraction = info.memoryTotalMb() > 0
                ? Math.max(0.0f, Math.min(1.0f, info.memoryUsedMb() / (float) info.memoryTotalMb())) : 0.0f;
        if (memoryFraction > 0.0f) {
            painter.fillRound(new UiRect(memoryTrack.x(), memoryTrack.y(), memoryTrack.width() * memoryFraction,
                    memoryTrack.height()), 2.5f, memoryFraction > 0.85f ? palette.danger()
                    : (memoryFraction > 0.65f ? palette.warning() : palette.focus()), 0.95f);
        }
        painter.textRight(memory, right, y + (lineHeight - captionHeight) * 0.5f, UiTextRole.CAPTION,
                palette.textMuted(), 1.0f);
        painter.textLeft(strings.text("debug.memory"), x, y + lineHeight * 0.5f, UiTextRole.CAPTION,
                palette.textMuted(), 1.0f);
        y += lineHeight + 2.0f;
        y = drawGraph(painter, strings.text("debug.graph.fps"), x, right, y, history, GraphKind.FPS, info, captionHeight);
        y = drawGraph(painter, strings.text("debug.graph.frame"), x, right, y, history, GraphKind.FRAME, info, captionHeight);
        y = drawGraph(painter, strings.text("debug.graph.particles"), x, right, y, history, GraphKind.PARTICLES, info, captionHeight);

        // 世界部分。
        y = section(painter, strings.text("debug.world"), x, y, sectionHeight);
        y = kv(painter, strings.text("debug.position"),
                String.format(Locale.ROOT, "%.2f  %.2f  %.2f", info.x(), info.y(), info.z()), x, right, y, lineHeight, palette);
        y = kv(painter, strings.text("debug.chunk"), info.chunkX() + "  " + info.chunkZ(), x, right, y, lineHeight, palette);
        y = kv(painter, strings.text("debug.biome"),
                UiNames.display(info.biome(), strings.languageCode()), x, right, y, lineHeight, palette);
        y = kv(painter, strings.text("debug.target"),
                localizedTarget(info.target(), strings.languageCode()), x, right, y, lineHeight, palette);
        y = kv(painter, strings.text("debug.entities"), Integer.toString(info.entities()), x, right, y, lineHeight, palette);
        y = kv(painter, strings.text("debug.chunks"), info.loadedChunks() + "  |  " + info.visibleChunks()
                + "  |  " + info.visibleTriangles() + " tris", x, right, y, lineHeight, palette);
        painter.text(String.format(Locale.ROOT, "TIME %.3f   SEED %d", info.timeOfDay(), info.seed()),
                x, y, UiTextRole.CAPTION, palette.textMuted(), 1.0f, TextAlignment.LEFT);
        y += lineHeight + 2.0f;

        // 渲染器部分。
        y = section(painter, strings.text("debug.renderer"), x, y, sectionHeight);
        y = kv(painter, strings.text("debug.backend"), info.backend(), x, right, y, lineHeight, palette);
        kv(painter, strings.text("debug.renderer"), info.renderer(), x, right, y, lineHeight, palette);
    }

    private static String localizedTarget(String target, String languageCode) {
        if (target == null || target.isBlank()) {
            return "";
        }
        int marker = target.indexOf(" @ ");
        if (marker < 0) {
            return UiNames.display(target, languageCode);
        }
        return UiNames.display(target.substring(0, marker), languageCode) + target.substring(marker);
    }

    private static float section(UiPainter painter, String label, float x, float y, float height) {
        UiTheme theme = painter.theme();
        painter.text(label, x, y, UiTextRole.CAPTION, theme.palette().accent(), 1.0f, TextAlignment.LEFT);
        return y + height;
    }

    private static float kv(UiPainter painter, String key, String value, float x, float right, float y, float lineHeight,
            UiTheme.Palette palette) {
        float centerY = y + lineHeight * 0.5f;
        float captionHeight = painter.measureHeight(UiTextRole.CAPTION);
        painter.textLeft(key, x, centerY, UiTextRole.CAPTION, palette.textMuted(), 1.0f);
        painter.textClipped(value, x + 92.0f, centerY - captionHeight * 0.5f,
                Math.max(0.0f, right - (x + 92.0f)), UiTextRole.CAPTION, palette.text(), 1.0f, TextAlignment.LEFT);
        return y + lineHeight;
    }

    private enum GraphKind {
        FPS,
        FRAME,
        PARTICLES
    }

    private static final float GRAPH_HEIGHT = 36.0f;

    private static float drawGraph(UiPainter painter, String label, float x, float right, float y,
            DebugHistory history, GraphKind kind, DebugInfo info, float captionHeight) {
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        float graphHeight = GRAPH_HEIGHT;
        int samples = history == null ? 0 : history.size();
        double current = switch (kind) {
            case FPS -> info.fps();
            case FRAME -> info.frameMillis();
            case PARTICLES -> info.particles();
        };
        String valueLabel = switch (kind) {
            case FPS -> String.format(Locale.ROOT, "%.1f fps", current);
            case FRAME -> String.format(Locale.ROOT, "%.2f ms", current);
            case PARTICLES -> Integer.toString(info.particles());
        };
        painter.text(label, x, y, UiTextRole.CAPTION, palette.textMuted(), 1.0f, TextAlignment.LEFT);
        painter.textRight(valueLabel, right, y + captionHeight * 0.5f, UiTextRole.CAPTION, palette.accent(), 1.0f);
        y += captionHeight + 2.0f;
        UiRect box = new UiRect(x, y, right - x, graphHeight);
        painter.fillRound(box, theme.radii().sm(), palette.surfaceSunken(), 0.92f);
        painter.strokeRound(box, theme.radii().sm(), theme.borders().hairline(), palette.border(), 0.8f);
        int count = Math.max(1, samples);
        double max = 1.0;
        if (samples > 0 && history != null) {
            max = switch (kind) {
                case FPS -> history.maxFps();
                case FRAME -> history.maxFrameMillis();
                case PARTICLES -> history.maxParticles();
            };
        } else {
            max = Math.max(max, Math.abs(current));
        }
        float barWidth = Math.max(1.0f, box.width() / Math.max(1, samples));
        int color = switch (kind) {
            case FPS -> palette.accent();
            case FRAME -> palette.focus();
            case PARTICLES -> palette.success();
        };
        for (int index = 0; index < samples; index++) {
            double value = switch (kind) {
                case FPS -> history.fpsAt(index);
                case FRAME -> history.frameMillisAt(index);
                case PARTICLES -> history.particlesAt(index);
            };
            float fraction = (float) Math.max(0.0, Math.min(1.0, value / max));
            float height = Math.max(1.0f, fraction * (box.height() - 2.0f));
            float bx = box.x() + 1.0f + index * barWidth;
            painter.fill(new UiRect(bx, box.y1() - 1.0f - height, Math.max(1.0f, barWidth - 1.0f), height), color, 0.85f);
        }
        return y + graphHeight + 4.0f;
    }

    private static String format(double value, int decimals) {
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }
}
