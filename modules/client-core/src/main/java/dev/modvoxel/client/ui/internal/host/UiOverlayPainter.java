package dev.modvoxel.client.ui.internal.host;

import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiPainter;
import dev.modvoxel.client.ui.UiRect;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiViewport;

import java.util.List;

/**
 * 在界面堆栈上方绘制主机的瞬态覆盖层（Toast 和悬停/禁用工具提示）。从 {@code UiHost} 中提取，因此布局/输入状态和绘制几何体保持分离。
 */
public final class UiOverlayPainter {

    private UiOverlayPainter() {
    }

    public static void drawToasts(UiPainter painter, UiTheme theme, UiViewport viewport,
            List<UiToast> toasts, boolean reducedMotion) {
        if (toasts.isEmpty()) {
            return;
        }
        UiTheme.Palette palette = theme.palette();
        UiTheme.Spacing spacing = theme.spacing();
        UiRect safe = viewport.safeRect();
        float margin = spacing.lg();
        float maxWidth = Math.min(380.0f, Math.max(120.0f, viewport.virtualWidth() - margin * 2.0f));
        float x1 = viewport.virtualWidth() - (safe.x() - 0.0f) - margin;
        float x1Safe = Math.min(x1, safe.x1() - margin);
        float y = safe.y() + margin;
        float fast = Math.max(0.001f, theme.motion().fastMs() / 1000.0f);
        float exitWindow = Math.max(0.001f, theme.motion().normalMs() / 1000.0f);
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
            painter.shadow(rect, theme.radii().md());
            painter.fillRound(rect, theme.radii().md(), palette.surfaceOverlay(), 0.97f * alpha);
            painter.strokeRound(rect, theme.radii().md(), theme.borders().regular(), palette.borderStrong(), alpha);
            int statusColor = theme.statusColor(toast.status);
            painter.fillRound(new UiRect(rect.x() + 2.0f, rect.y() + 4.0f, 4.0f, rect.height() - 8.0f),
                    theme.radii().sm(), statusColor, alpha);
            float textX = rect.x() + 18.0f;
            if (toast.icon != null) {
                UiRect iconRect = new UiRect(rect.x() + 14.0f, rect.centerY() - iconSize * 0.5f, iconSize, iconSize);
                painter.fillRound(new UiRect(iconRect.x() - 3.0f, iconRect.y() - 3.0f, iconSize + 6.0f, iconSize + 6.0f),
                        theme.radii().sm(), palette.surfaceSunken(), 0.85f * alpha);
                toast.icon.draw(painter, iconRect, alpha);
                textX += iconSize + iconGap;
            }
            painter.paragraph(toast.message, new UiRect(textX, rect.y() + spacing.md(),
                    Math.max(20.0f, rect.x1() - textX - 12.0f), textHeight), UiTextRole.BODY, palette.text(), alpha);
            y += height + spacing.sm();
        }
    }

    public static void drawTooltip(UiPainter painter, UiTheme theme, UiViewport viewport,
            UiNode tooltipNode, String text, float pointerX, float pointerY) {
        if (tooltipNode == null) {
            return;
        }
        String title = tooltipNode.tooltipTitle();
        UiIcon icon = tooltipNode.tooltipIcon();
        if (text.isEmpty() && title.isEmpty()) {
            return;
        }
        UiTheme.Palette palette = theme.palette();
        float pad = theme.spacing().sm();
        float maxWidth = Math.min(340.0f, Math.max(120.0f, viewport.virtualWidth() - 16.0f));
        float iconSize = icon != null ? 28.0f : 0.0f;
        float iconGap = icon != null ? theme.spacing().sm() : 0.0f;
        float contentMax = maxWidth - pad * 2.0f;
        float titleHeight = title.isEmpty() ? 0.0f : painter.measureHeight(UiTextRole.LABEL) + 2.0f;
        float bodyHeight = 0.0f;
        String[] lines = text.split("\\n");
        for (String line : lines) {
            bodyHeight += painter.wrappedHeight(line, UiTextRole.CAPTION, Math.max(40.0f, contentMax));
            bodyHeight += 1.0f;
        }
        float headerHeight = Math.max(titleHeight, iconSize);
        float width = Math.min(maxWidth, Math.max(iconSize + iconGap
                        + (title.isEmpty() ? 0.0f : painter.measureWidth(title, UiTextRole.LABEL)),
                painter.measureWidth(text, UiTextRole.CAPTION)) + pad * 2.0f);
        width = Math.max(width, Math.min(maxWidth, 180.0f));
        if (iconSize > 0.0f) {
            width = Math.min(maxWidth, Math.max(width, 260.0f));
        }
        float height = pad * 1.25f + headerHeight + (title.isEmpty() ? 0f : 3.0f) + bodyHeight + pad * 0.75f;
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
        painter.shadow(rect, theme.radii().md());
        painter.fillRound(rect, theme.radii().md(), palette.tooltipSurface(), 0.985f);
        painter.strokeRound(rect, theme.radii().md(), theme.borders().regular(), palette.borderStrong(), 0.95f);
        painter.fillRound(new UiRect(rect.x() + 2.0f, rect.y() + 5.0f, 3.0f, rect.height() - 10.0f),
                theme.radii().pill(), palette.accent(), 0.85f);
        float contentX = rect.x() + pad + 4.0f;
        float contentWidth = rect.width() - pad * 2.0f - 4.0f;
        float cursorY = rect.y() + pad * 0.75f;
        if (icon != null) {
            UiRect iconRect = new UiRect(contentX, cursorY, iconSize, iconSize);
            painter.fillRound(new UiRect(iconRect.x() - 3.0f, iconRect.y() - 3.0f, iconSize + 6.0f, iconSize + 6.0f),
                    theme.radii().sm(), palette.surfaceSunken(), 0.9f);
            icon.draw(painter, iconRect, 1.0f);
        }
        float textX = contentX + iconSize + iconGap;
        if (!title.isEmpty()) {
            painter.textClipped(title, textX, cursorY + Math.max(0.0f,
                            (headerHeight - painter.measureHeight(UiTextRole.LABEL)) * 0.5f),
                    Math.max(20.0f, rect.x1() - pad - 4.0f - textX), UiTextRole.LABEL, palette.text(), 1.0f,
                    TextAlignment.LEFT);
        }
        cursorY += headerHeight + (title.isEmpty() ? 0.0f : 3.0f);
        float bodyWidth = Math.max(40.0f, contentWidth);
        for (String line : lines) {
            if (line.isEmpty()) {
                cursorY += 4.0f;
                continue;
            }
            UiRect lineRect = new UiRect(contentX, cursorY, contentWidth,
                    painter.wrappedHeight(line, UiTextRole.CAPTION, bodyWidth));
            painter.paragraph(line, lineRect, UiTextRole.CAPTION, palette.textMuted(), 1.0f);
            cursorY += lineRect.height() + 1.0f;
        }
    }

    public static float easeOut(float t) {
        float inverse = 1.0f - Math.max(0.0f, Math.min(1.0f, t));
        return 1.0f - inverse * inverse;
    }
}
