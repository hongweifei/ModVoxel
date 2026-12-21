package dev.modvoxel.client.text;

import java.util.List;

/**
 * 使用 {@link TextStyle} 布局字符串的不可变结果。所有偏移量都是 {@link #text()} 的 UTF-16 索引；坐标是帧缓冲区像素，布局原点位于 {@code (0,0)}（左上角），除非布局是使用非零锚点构建的用于右/中心对齐。
 */
public final class TextLayout {

    /** 一个位于一行内的字形（或空白前进）。 */
    public record PlacedGlyph(
            int start,
            int end,
            String cluster,
            String sourceId,
            GlyphSlot slot,
            float penX,
            float x,
            float y) {

        /** 当字形在图集中有一个位图四边形时为真（页面已发出）。 */
        public boolean visible() {
            return slot != null && slot.hasBitmap() && sourceId != null;
        }
    }

    /** 一条视线：源范围，对齐左边缘和基线（以布局像素为单位）。 */
    public record Line(
            int start,
            int end,
            float x,
            float top,
            float baseline,
            float width,
            List<PlacedGlyph> glyphs) {
    }

    private final String text;
    private final TextStyle style;
    private final int rasterPixelSize;
    private final TextMetrics metrics;
    private final List<Line> lines;
    private final float width;
    private final float height;
    private final float lineGap;
    private final float maxWidth;
    private final boolean wrapped;
    private final float anchorX;
    private final TextAlignment alignment;

    TextLayout(
            String text,
            TextStyle style,
            int rasterPixelSize,
            TextMetrics metrics,
            List<Line> lines,
            float lineGap,
            float maxWidth,
            boolean wrapped,
            float anchorX,
            TextAlignment alignment) {
        this.text = text;
        this.style = style;
        this.rasterPixelSize = rasterPixelSize;
        this.metrics = metrics;
        this.lines = List.copyOf(lines);
        this.lineGap = lineGap;
        this.maxWidth = maxWidth;
        this.wrapped = wrapped;
        this.anchorX = anchorX;
        this.alignment = alignment;
        float widest = 0.0f;
        for (Line line : lines) {
            widest = Math.max(widest, line.width());
        }
        this.width = widest;
        float lineHeight = metrics.lineHeight();
        float total = lines.isEmpty()
                ? lineHeight
                : lines.size() * lineHeight + (lines.size() - 1) * lineGap;
        this.height = total;
    }

    public String text() {
        return text;
    }

    public TextStyle style() {
        return style;
    }

    public int rasterPixelSize() {
        return rasterPixelSize;
    }

    public TextMetrics metrics() {
        return metrics;
    }

    public List<Line> lines() {
        return lines;
    }

    public int lineCount() {
        return lines.size();
    }

    public Line line(int index) {
        return lines.get(index);
    }

    public float width() {
        return width;
    }

    public float height() {
        return height;
    }

    public float lineHeight() {
        return metrics.lineHeight();
    }

    public float lineGap() {
        return lineGap;
    }

    public float lineStep() {
        return metrics.lineHeight() + lineGap;
    }

    public float maxWidth() {
        return maxWidth;
    }

    public boolean wrapped() {
        return wrapped;
    }

    public float anchorX() {
        return anchorX;
    }

    public TextAlignment alignment() {
        return alignment;
    }

    /**
     * UTF-16 索引的插入矩形：布局坐标中的 {@code {x, top, height}}。代理对内的索引会捕捉到代理对的开头。
     */
    public float[] caretPosition(int utf16Index) {
        int index = Graphemes.snapIndex(text, utf16Index);
        Line chosen = lines.isEmpty() ? null : lines.get(lines.size() - 1);
        for (Line line : lines) {
            if (index <= line.end()) {
                chosen = line;
                break;
            }
        }
        if (chosen == null) {
            return new float[] {0.0f, 0.0f, lineHeight()};
        }
        if (index < chosen.start()) {
            return new float[] {chosen.x(), chosen.top(), lineHeight()};
        }
        float x = chosen.x();
        for (PlacedGlyph glyph : chosen.glyphs()) {
            if (glyph.start() >= index) {
                break;
            }
            if (glyph.end() <= index) {
                x = chosen.x() + glyph.penX() + glyph.slot().advance();
            } else {
                break;
            }
        }
        return new float[] {x, chosen.top(), lineHeight()};
    }

    /**
     * UTF-16 在布局坐标中最接近 {@code (x, y)} 的插入符号边界索引。布局之外的点钳位到第一行或最后一行。
     */
    public int caretIndexAt(float x, float y) {
        if (lines.isEmpty()) {
            return 0;
        }
        float step = lineStep();
        int lineIndex = step > 0.0f ? (int) Math.floor(y / step) : 0;
        lineIndex = Math.max(0, Math.min(lines.size() - 1, lineIndex));
        if (y <= 0.0f) {
            lineIndex = 0;
        } else if (y >= height) {
            // 保持最近的线路；最后一行内的底部填充仍然映射到它。
            lineIndex = Math.max(lineIndex, lines.size() - 1);
        }
        Line line = lines.get(lineIndex);
        if (x < line.x()) {
            return line.start();
        }
        for (PlacedGlyph glyph : line.glyphs()) {
            float mid = line.x() + glyph.penX() + glyph.slot().advance() * 0.5f;
            if (x < mid) {
                return glyph.start();
            }
        }
        return line.end();
    }
}
