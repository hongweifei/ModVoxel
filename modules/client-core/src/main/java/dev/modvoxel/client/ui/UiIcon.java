package dev.modvoxel.client.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * 不可变的程序图标位图（通常为 16x16 RGBA 像素），具有预先计算的水平运行，因此绘制任意数量的实例只需 {@code fillRect} 调用：没有每帧像素循环或分配。图标清晰地缩放（最近邻）到任何虚拟矩形。
 */
public final class UiIcon {

    public record Run(int y, int x0, int x1, int rgb) {
    }

    private final int width;
    private final int height;
    private final int[] pixels;
    private final Run[] runs;
    private final int dominantColor;

    public UiIcon(int width, int height, int[] pixels) {
        if (width < 1 || height < 1 || pixels.length != width * height) {
            throw new IllegalArgumentException("Icon pixel buffer must match width*height");
        }
        this.width = width;
        this.height = height;
        this.pixels = pixels.clone();
        List<Run> built = new ArrayList<>();
        long red = 0;
        long green = 0;
        long blue = 0;
        long weight = 0;
        for (int y = 0; y < height; y++) {
            int x = 0;
            while (x < width) {
                int color = pixels[y * width + x];
                if ((color >>> 24) == 0) {
                    x++;
                    continue;
                }
                int start = x;
                while (x < width && pixels[y * width + x] == color) {
                    x++;
                }
                int rgb = color & 0xFFFFFF;
                built.add(new Run(y, start, x, rgb));
                red += ((rgb >>> 16) & 0xFF);
                green += ((rgb >>> 8) & 0xFF);
                blue += (rgb & 0xFF);
                weight++;
            }
        }
        this.runs = built.toArray(new Run[0]);
        this.dominantColor = weight == 0 ? 0xC9CDD6
                : (int) ((red / weight) << 16 | (green / weight) << 8 | (blue / weight));
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** 压缩 ARGB 像素（0 表示透明）。 */
    public int pixel(int x, int y) {
        return pixels[y * width + x];
    }

    public int dominantColor() {
        return dominantColor;
    }

    public int runCount() {
        return runs.length;
    }

    /** 将图标绘制为 {@code rect}，由画家缩放和剪裁最近邻。 */
    public void draw(UiPainter painter, UiRect rect, float alpha) {
        if (rect.isEmpty()) {
            return;
        }
        draw(painter, rect.x(), rect.y(), rect.width(), rect.height(), alpha);
    }

    /** 将图标绘制到原始边界内而不分配矩形。 */
    public void draw(UiPainter painter, float x, float y, float drawWidth, float drawHeight, float alpha) {
        if (drawWidth <= 0.0f || drawHeight <= 0.0f || alpha <= 0.0f) {
            return;
        }
        float cellW = drawWidth / width;
        float cellH = drawHeight / height;
        for (Run run : runs) {
            float x0 = x + run.x0() * cellW;
            float x1 = x + run.x1() * cellW;
            float y0 = y + run.y() * cellH;
            painter.fill(x0, y0, Math.max(cellW * 0.5f, x1 - x0), cellH,
                    run.rgb(), alpha);
        }
    }

    public void drawCentered(UiPainter painter, UiRect rect, float sizeFraction, float alpha) {
        float size = Math.min(rect.width(), rect.height()) * sizeFraction;
        draw(painter, new UiRect(rect.centerX() - size * 0.5f, rect.centerY() - size * 0.5f, size, size), alpha);
    }
}
