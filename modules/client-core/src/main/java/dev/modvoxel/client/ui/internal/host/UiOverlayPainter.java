package dev.modvoxel.client.ui.internal.host;

import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiPainter;
import dev.modvoxel.client.ui.UiRect;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiViewport;

import java.util.ArrayList;
import java.util.List;

/**
 * 在界面堆栈上方绘制主机的瞬态覆盖层（Toast 和悬停/禁用工具提示）。布局与绘制共用同一组几何计算，
 * 以便底层文本遮挡区域与实际浮层背景完全一致。
 */
public final class UiOverlayPainter {

    private UiOverlayPainter() {
    }

    private record ToastLayout(UiToast toast, UiRect rect, float alpha, float iconSize,
            float textX, float textHeight) {
    }

    private record TooltipLayout(UiRect rect, String title, UiIcon icon, float iconSize, float iconGap,
            float padding, float contentX, float contentWidth, float headerHeight,
            String[] lines, float[] lineHeights) {
    }

    public static void drawToasts(UiPainter painter, UiTheme theme, UiViewport viewport,
            List<UiToast> toasts, boolean reducedMotion) {
        List<ToastLayout> layouts = layoutToasts(painter, theme, viewport, toasts, reducedMotion);
        if (layouts.isEmpty()) {
            return;
        }
        UiTheme.Palette palette = theme.palette();
        UiTheme.Spacing spacing = theme.spacing();
        for (ToastLayout layout : layouts) {
            UiToast toast = layout.toast();
            UiRect rect = layout.rect();
            float alpha = layout.alpha();
            float iconSize = layout.iconSize();
            painter.shadow(rect, theme.radii().md());
            painter.fillRound(rect, theme.radii().md(), palette.surfaceOverlay(), alpha);
            painter.strokeRound(rect, theme.radii().md(), theme.borders().regular(), palette.borderStrong(), alpha);
            int statusColor = theme.statusColor(toast.status);
            painter.fillRound(new UiRect(rect.x() + 2.0f, rect.y() + 4.0f, 4.0f, rect.height() - 8.0f),
                    theme.radii().sm(), statusColor, alpha);
            if (toast.icon != null) {
                UiRect iconRect = new UiRect(rect.x() + 14.0f, rect.centerY() - iconSize * 0.5f, iconSize, iconSize);
                painter.fillRound(new UiRect(iconRect.x() - 3.0f, iconRect.y() - 3.0f, iconSize + 6.0f, iconSize + 6.0f),
                        theme.radii().sm(), palette.surfaceSunken(), 0.85f * alpha);
                toast.icon.draw(painter, iconRect, alpha);
            }
            painter.paragraph(toast.message, new UiRect(layout.textX(), rect.y() + spacing.md(),
                    Math.max(20.0f, rect.x1() - layout.textX() - 12.0f), layout.textHeight()),
                    UiTextRole.BODY, palette.text(), alpha);
        }
    }

    /** 返回当前 Toast 栈背景面板的虚拟矩形（最新 Toast 在上方，按绘制顺序）。 */
    public static List<UiRect> toastBounds(UiPainter painter, UiTheme theme, UiViewport viewport,
            List<UiToast> toasts, boolean reducedMotion) {
        List<ToastLayout> layouts = layoutToasts(painter, theme, viewport, toasts, reducedMotion);
        if (layouts.isEmpty()) {
            return List.of();
        }
        List<UiRect> bounds = new ArrayList<>(layouts.size());
        for (ToastLayout layout : layouts) {
            bounds.add(layout.rect());
        }
        return List.copyOf(bounds);
    }

    /** 返回可见提示框背景面板的虚拟矩形；无标题且无正文时返回 {@code null}。 */
    public static UiRect tooltipBounds(UiPainter painter, UiTheme theme, UiViewport viewport,
            UiNode tooltipNode, String text, float pointerX, float pointerY) {
        TooltipLayout layout = layoutTooltip(painter, theme, viewport, tooltipNode, text, pointerX, pointerY);
        return layout == null ? null : layout.rect();
    }

    /** 返回本帧 Underlay 文本需要排除的全部瞬态浮层区域：Toast 面板与提示框面板。 */
    public static List<UiRect> occlusionRects(UiPainter painter, UiTheme theme, UiViewport viewport,
            List<UiToast> toasts, boolean reducedMotion, UiNode tooltipNode, String tooltipText,
            float pointerX, float pointerY) {
        List<UiRect> bounds = new ArrayList<>(toasts.size() + 1);
        bounds.addAll(toastBounds(painter, theme, viewport, toasts, reducedMotion));
        UiRect tooltip = tooltipBounds(painter, theme, viewport, tooltipNode, tooltipText, pointerX, pointerY);
        if (tooltip != null) {
            bounds.add(tooltip);
        }
        return bounds.isEmpty() ? List.of() : List.copyOf(bounds);
    }

    private static List<ToastLayout> layoutToasts(UiPainter painter, UiTheme theme, UiViewport viewport,
            List<UiToast> toasts, boolean reducedMotion) {
        if (toasts.isEmpty()) {
            return List.of();
        }
        UiTheme.Spacing spacing = theme.spacing();
        UiRect safe = viewport.safeRect();
        float margin = spacing.lg();
        float maxWidth = Math.min(380.0f, Math.max(120.0f, viewport.virtualWidth() - margin * 2.0f));
        float x1 = viewport.virtualWidth() - (safe.x() - 0.0f) - margin;
        float x1Safe = Math.min(x1, safe.x1() - margin);
        float y = safe.y() + margin;
        float fast = Math.max(0.001f, theme.motion().fastMs() / 1000.0f);
        float exitWindow = Math.max(0.001f, theme.motion().normalMs() / 1000.0f);
        List<ToastLayout> layouts = new ArrayList<>(toasts.size());
        for (int index = toasts.size() - 1; index >= 0; index--) {
            UiToast toast = toasts.get(index);
            float appear = reducedMotion ? 1.0f : easeOut(Math.min(1.0f, toast.ageSeconds / fast));
            float remaining = toast.durationSeconds - toast.ageSeconds;
            float alpha = reducedMotion ? 1.0f
                    : Math.min(appear, Math.max(0.0f, Math.min(1.0f, remaining / exitWindow)));
            float iconSize = toast.icon != null ? 28.0f : 0.0f;
            float iconGap = toast.icon != null ? spacing.sm() : 0.0f;
            float textWidth = Math.max(80.0f, Math.min(300.0f,
                    viewport.virtualWidth() - margin * 2.0f - 44.0f - iconSize - iconGap));
            float textHeight = painter.wrappedHeight(toast.message, UiTextRole.BODY, textWidth);
            float width = Math.min(maxWidth, textWidth + 44.0f + iconSize + iconGap);
            float height = Math.max(textHeight + spacing.md() * 2.0f, iconSize + spacing.md() * 1.5f);
            float slide = reducedMotion ? 0.0f : (1.0f - appear) * 28.0f;
            float x0 = x1Safe - width + slide;
            UiRect rect = new UiRect(x0, y, width, height);
            float textX = rect.x() + 18.0f + (toast.icon != null ? iconSize + iconGap : 0.0f);
            layouts.add(new ToastLayout(toast, rect, alpha, iconSize, textX, textHeight));
            y += height + spacing.sm();
        }
        return List.copyOf(layouts);
    }

    public static void drawTooltip(UiPainter painter, UiTheme theme, UiViewport viewport,
            UiNode tooltipNode, String text, float pointerX, float pointerY) {
        TooltipLayout layout = layoutTooltip(painter, theme, viewport, tooltipNode, text, pointerX, pointerY);
        if (layout == null) {
            return;
        }
        UiTheme.Palette palette = theme.palette();
        UiRect rect = layout.rect();
        painter.shadow(rect, theme.radii().md());
        painter.fillRound(rect, theme.radii().md(), palette.tooltipSurface(), 1.0f);
        painter.strokeRound(rect, theme.radii().md(), theme.borders().regular(), palette.borderStrong(), 1.0f);
        painter.fillRound(new UiRect(rect.x() + 2.0f, rect.y() + 5.0f, 3.0f, rect.height() - 10.0f),
                theme.radii().pill(), palette.accent(), 0.85f);
        float cursorY = rect.y() + layout.padding() * 0.75f;
        painter.pushClip(rect);
        try {
            if (layout.icon() != null) {
                UiRect iconRect = new UiRect(layout.contentX(), cursorY, layout.iconSize(), layout.iconSize());
                painter.fillRound(new UiRect(iconRect.x() - 3.0f, iconRect.y() - 3.0f,
                                layout.iconSize() + 6.0f, layout.iconSize() + 6.0f),
                        theme.radii().sm(), palette.surfaceSunken(), 0.9f);
                layout.icon().draw(painter, iconRect, 1.0f);
            }
            float textX = layout.contentX() + layout.iconSize() + layout.iconGap();
            if (!layout.title().isEmpty()) {
                painter.textClipped(layout.title(), textX, cursorY + Math.max(0.0f,
                                (layout.headerHeight() - painter.measureHeight(UiTextRole.LABEL)) * 0.5f),
                        Math.max(20.0f, rect.x1() - layout.padding() - textX),
                        UiTextRole.LABEL, palette.text(), 1.0f, TextAlignment.LEFT);
            }
            cursorY += layout.headerHeight() + (layout.title().isEmpty() ? 0.0f : 3.0f);
            for (int index = 0; index < layout.lines().length; index++) {
                String line = layout.lines()[index];
                if (line.isEmpty()) {
                    cursorY += 4.0f;
                    continue;
                }
                float lineHeight = layout.lineHeights()[index];
                UiRect lineRect = new UiRect(layout.contentX(), cursorY, layout.contentWidth(), lineHeight);
                painter.paragraph(line, lineRect, UiTextRole.CAPTION, palette.textMuted(), 1.0f);
                cursorY += lineHeight + 1.0f;
            }
        } finally {
            painter.popClip();
        }
    }

    private static TooltipLayout layoutTooltip(UiPainter painter, UiTheme theme, UiViewport viewport,
            UiNode tooltipNode, String text, float pointerX, float pointerY) {
        if (tooltipNode == null) {
            return null;
        }
        String title = tooltipNode.tooltipTitle();
        UiIcon icon = tooltipNode.tooltipIcon();
        String body = text == null ? "" : text;
        if (body.isEmpty() && title.isEmpty()) {
            return null;
        }
        float pad = theme.spacing().sm();
        float maxWidth = Math.min(340.0f, Math.max(120.0f, viewport.virtualWidth() - 16.0f));
        float iconSize = icon != null ? 28.0f : 0.0f;
        float iconGap = icon != null ? theme.spacing().sm() : 0.0f;
        String[] lines = body.split("\\n");
        float titleWidth = title.isEmpty() ? 0.0f : painter.measureWidth(title, UiTextRole.LABEL);
        float bodyLineWidth = 0.0f;
        for (String line : lines) {
            bodyLineWidth = Math.max(bodyLineWidth, painter.measureWidth(line, UiTextRole.CAPTION));
        }
        float naturalWidth = Math.max(iconSize + iconGap + titleWidth, bodyLineWidth) + pad * 2.0f + 4.0f;
        float minWidth = Math.min(maxWidth, icon != null ? 260.0f : 180.0f);
        float width = Math.min(maxWidth, Math.max(minWidth, naturalWidth));
        float contentWidth = Math.max(40.0f, width - pad * 2.0f - 4.0f);
        float titleHeight = title.isEmpty() ? 0.0f : painter.measureHeight(UiTextRole.LABEL) + 2.0f;
        float headerHeight = Math.max(titleHeight, iconSize);
        float[] lineHeights = new float[lines.length];
        float bodyHeight = 0.0f;
        for (int index = 0; index < lines.length; index++) {
            lineHeights[index] = painter.wrappedHeight(lines[index], UiTextRole.CAPTION, contentWidth);
            bodyHeight += lineHeights[index] + 1.0f;
        }
        float naturalHeight = pad * 1.25f + headerHeight + (title.isEmpty() ? 0.0f : 3.0f)
                + bodyHeight + pad * 0.75f;
        float maxHeight = Math.max(40.0f, viewport.virtualHeight() - 8.0f);
        float height = Math.min(naturalHeight, maxHeight);
        float x = pointerX + 14.0f;
        if (x + width > viewport.virtualWidth() - 4.0f) {
            x = pointerX - width - 10.0f;
        }
        float y = pointerY + 18.0f;
        if (y + height > viewport.virtualHeight() - 4.0f) {
            y = pointerY - height - 8.0f;
        }
        x = Math.max(4.0f, Math.min(viewport.virtualWidth() - width - 4.0f, x));
        y = Math.max(4.0f, Math.min(viewport.virtualHeight() - height - 4.0f, y));
        UiRect rect = new UiRect(x, y, width, height);
        return new TooltipLayout(rect, title, icon, iconSize, iconGap, pad, rect.x() + pad + 4.0f,
                contentWidth, headerHeight, lines, lineHeights);
    }

    public static float easeOut(float t) {
        float inverse = 1.0f - Math.max(0.0f, Math.min(1.0f, t));
        return 1.0f - inverse * inverse;
    }
}
