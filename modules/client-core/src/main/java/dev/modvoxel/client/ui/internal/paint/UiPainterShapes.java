package dev.modvoxel.client.ui.internal.paint;

import dev.modvoxel.client.ui.UiColors;
import dev.modvoxel.client.ui.UiPainter;
import dev.modvoxel.client.ui.UiRect;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiViewport;

/**
 * {@code UiPainter} 使用的形状/渐变助手。所有坐标均为虚拟 UI 单位；画家本身拥有画布、剪辑堆栈和内容转换。
 */
public final class UiPainterShapes {

    private UiPainterShapes() {
    }

    public static void gradient(UiPainter painter, UiRect rect, int topRgb, int bottomRgb,
            float topAlpha, float bottomAlpha) {
        if (rect.isEmpty()) {
            return;
        }
        int bands = 128;
        float bandHeight = rect.height() / bands;
        for (int band = 0; band < bands; band++) {
            float t = band / (float) (bands - 1);
            int rgb = UiColors.mix(topRgb, bottomRgb, t);
            float alpha = topAlpha + (bottomAlpha - topAlpha) * t;
            float y0 = rect.y() + band * bandHeight;
            float y1 = band == bands - 1 ? rect.y1() : y0 + bandHeight;
            painter.fill(new UiRect(rect.x(), y0, rect.width(), y1 - y0), rgb, alpha);
        }
    }

    public static void gradientHorizontal(UiPainter painter, UiRect rect, int leftRgb, int rightRgb,
            float leftAlpha, float rightAlpha) {
        if (rect.isEmpty()) {
            return;
        }
        int bands = 64;
        float bandWidth = rect.width() / bands;
        for (int band = 0; band < bands; band++) {
            float t = band / (float) (bands - 1);
            int rgb = UiColors.mix(leftRgb, rightRgb, t);
            float alpha = leftAlpha + (rightAlpha - leftAlpha) * t;
            float x0 = rect.x() + band * bandWidth;
            float x1 = band == bands - 1 ? rect.x1() : x0 + bandWidth;
            painter.fill(new UiRect(x0, rect.y(), x1 - x0, rect.height()), rgb, alpha);
        }
    }

    public static void vignette(UiPainter painter, UiRect rect, int rgb, float strength) {
        if (rect.isEmpty() || strength <= 0.0f) {
            return;
        }
        float edgeAlpha = UiPainter.clampAlpha(strength * 0.45f);
        float edge = Math.min(rect.width(), rect.height()) * 0.24f;
        if (edge <= 0.0f) {
            return;
        }
        gradientHorizontal(painter, new UiRect(rect.x(), rect.y(), edge, rect.height()),
                rgb, rgb, edgeAlpha, 0.0f);
        gradientHorizontal(painter, new UiRect(rect.x1() - edge, rect.y(), edge, rect.height()),
                rgb, rgb, 0.0f, edgeAlpha);
        gradient(painter, new UiRect(rect.x(), rect.y(), rect.width(), edge), rgb, rgb, edgeAlpha, 0.0f);
        gradient(painter, new UiRect(rect.x(), rect.y1() - edge, rect.width(), edge), rgb, rgb, 0.0f, edgeAlpha);
    }

    public static void fillRound(UiPainter painter, float x, float y, float width, float height,
            float radius, int rgb, float alpha) {
        painter.fillRound(x, y, width, height, radius, rgb, alpha);
    }

    public static void stroke(UiPainter painter, float x, float y, float width, float height,
            float strokeWidth, int rgb, float alpha) {
        if (alpha <= 0.0f || width <= 0.0f || height <= 0.0f || strokeWidth <= 0.0f) {
            return;
        }
        float scale = painter.viewport().scale() * painter.contentScale();
        float t = Math.max(1.0f, Math.round(strokeWidth * scale)) / scale;
        t = Math.min(t, Math.min(width, height) * 0.5f);
        if (t <= 0.0f) {
            return;
        }
        float x1 = x + width;
        float y1 = y + height;
        painter.fill(x, y, width, t, rgb, alpha);
        painter.fill(x, y1 - t, width, t, rgb, alpha);
        painter.fill(x, y + t, t, height - 2.0f * t, rgb, alpha);
        painter.fill(x1 - t, y + t, t, height - 2.0f * t, rgb, alpha);
    }

    public static void strokeRound(UiPainter painter, float x, float y, float rectWidth, float rectHeight,
            float radius, float strokeWidth, int rgb, float alpha) {
        painter.strokeRound(x, y, rectWidth, rectHeight, radius, strokeWidth, rgb, alpha);
    }

    public static void shadow(UiPainter painter, UiRect rect, float radius) {
        UiTheme theme = painter.theme();
        int layers = theme.elevation().shadowLayers();
        if (layers <= 0 || theme.elevation().shadowAlpha() <= 0.0f) {
            return;
        }
        float offset = theme.elevation().shadowOffset();
        float alpha = theme.elevation().shadowAlpha();
        for (int layer = layers; layer >= 1; layer--) {
            float spread = offset * layer * 0.6f;
            UiRect shadowRect = new UiRect(rect.x() - spread, rect.y() - spread + offset * layer,
                    rect.width() + spread * 2.0f, rect.height() + spread * 2.0f);
            painter.fillRound(shadowRect, radius + spread, theme.palette().shadow(), alpha / (layer + 0.5f));
        }
    }

    public static void hairline(UiPainter painter, UiRect area) {
        painter.fill(new UiRect(area.x(), area.centerY() - 0.5f, area.width(), 1.0f),
                painter.theme().palette().border(), 0.9f);
    }
}
