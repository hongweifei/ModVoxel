package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.text.GlyphAtlas;
import dev.modvoxel.client.text.GlyphSlot;
import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextLayout;
import dev.modvoxel.client.text.TextLayoutEngine;
import dev.modvoxel.client.text.TextMeshBuilder;
import dev.modvoxel.client.text.TextMetrics;
import dev.modvoxel.client.text.TextStyle;

import java.util.Objects;

/**
 * GPU UI 的文本渲染器：通过 {@link TextLayoutEngine} 对字符串进行整形，并将图集支持的四边形发出到 {@link UiCanvas} 的每页文本网格。文本使用专用纹理文本管线绘制；实心 UI（面板、图标、选择背景）保留在画布中实心网格。坐标是具有左上角原点的帧缓冲区像素，与 {@link UiCanvas} 匹配。
 *
 * <p>渲染器与平台无关：字形光栅化由从平台 {@code GlyphSource}s 构建的 {@link FontCatalog} 提供。在构建 UI 中的第一个帧时调用 {@link #beginFrame()}/{@link #endFrame()}，因此图集驱逐永远不会使帧中引用的字形无效。</p>
 */
public final class TextRenderer {

    private final FontCatalog catalog;
    private final GlyphAtlas atlas;
    private final TextLayoutEngine engine;

    public TextRenderer(FontCatalog catalog, GlyphAtlas atlas) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.atlas = Objects.requireNonNull(atlas, "atlas");
        this.engine = new TextLayoutEngine(catalog, atlas);
    }

    public TextRenderer(FontCatalog catalog) {
        this(catalog, new GlyphAtlas());
    }

    public FontCatalog catalog() {
        return catalog;
    }

    public GlyphAtlas atlas() {
        return atlas;
    }

    public TextLayoutEngine engine() {
        return engine;
    }

    /** 标记每帧 UI 建筑的开始；图集页面在 {@link #endFrame()} 之前无法被逐出。 */
    public void beginFrame() {
        atlas.beginFrame();
    }

    public void endFrame() {
        atlas.endFrame();
    }

    public TextMetrics metrics(TextStyle style) {
        return engine.metrics(style);
    }

    public TextLayout layout(String text, TextStyle style, float maxWidth, boolean wrap) {
        return engine.layout(text, style, maxWidth, wrap);
    }

    public TextLayout layout(
            String text,
            TextStyle style,
            float maxWidth,
            boolean wrap,
            float anchorX,
            TextAlignment alignment) {
        return engine.layout(text, style, maxWidth, wrap, anchorX, alignment);
    }

    /** 未包裹时测量的宽度为 {@code text}。 */
    public float measureWidth(String text, TextStyle style) {
        return engine.measureWidth(text, style);
    }

    /** 测量高度为 {@code text}，带有硬换行且无换行。 */
    public float measureHeight(String text, TextStyle style) {
        return engine.measureHeight(text, style);
    }

    /** 截断单行字符串以适合 {@code maxWidth} 并带有尾随省略号。 */
    public String ellipsize(String text, TextStyle style, float maxWidth) {
        return engine.ellipsize(text, style, maxWidth);
    }

    /** 绘制单行/锚定文本，其中 {@code (x, y)} 作为文本方块的左上角。 */
    public void draw(
            UiCanvas canvas,
            String text,
            float x,
            float y,
            TextStyle style,
            TextAlignment alignment) {
        Objects.requireNonNull(canvas, "canvas");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(style, "style");
        Objects.requireNonNull(alignment, "alignment");
        if (text.isEmpty() || style.alpha() <= 0.0f) {
            return;
        }
        TextLayout layout = engine.layout(text, style, 0.0f, false, 0.0f, alignment);
        drawLayout(canvas, layout, x, y, style);
    }

    /** 无论样式的阴影标志如何，都使用投影绘制锚定文本。 */
    public void drawShadowed(
            UiCanvas canvas,
            String text,
            float x,
            float y,
            TextStyle style,
            TextAlignment alignment) {
        draw(canvas, text, x, y, style.withShadow(true), alignment);
    }

    /** 绘制剪辑为 {@code maxWidth} 的换行/锚定文本。 */
    public void drawWrapped(
            UiCanvas canvas,
            String text,
            float x,
            float y,
            float maxWidth,
            TextStyle style,
            TextAlignment alignment) {
        Objects.requireNonNull(canvas, "canvas");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(style, "style");
        Objects.requireNonNull(alignment, "alignment");
        if (text.isEmpty() || style.alpha() <= 0.0f) {
            return;
        }
        TextLayout layout = engine.layout(text, style, maxWidth, true, 0.0f, alignment);
        drawLayout(canvas, layout, x, y, style);
    }

    /** 在画布像素中绘制由 {@code (originX, originY)} 转换的预先计算的布局。 */
    public void drawLayout(UiCanvas canvas, TextLayout layout, float originX, float originY, TextStyle style) {
        Objects.requireNonNull(canvas, "canvas");
        Objects.requireNonNull(layout, "layout");
        Objects.requireNonNull(style, "style");
        if (style.alpha() <= 0.0f) {
            return;
        }
        float r = UiCanvas.red(style.rgb());
        float g = UiCanvas.green(style.rgb());
        float b = UiCanvas.blue(style.rgb());
        float a = clamp01(style.alpha());
        if (style.shadow()) {
            float offset = style.shadowOffset();
            drawGlyphs(canvas, layout, originX + offset, originY + offset,
                    UiCanvas.red(TextStyle.SHADOW_RGB), UiCanvas.green(TextStyle.SHADOW_RGB),
                    UiCanvas.blue(TextStyle.SHADOW_RGB), a * 0.75f);
        }
        drawGlyphs(canvas, layout, originX, originY, r, g, b, a);
    }

    private void drawGlyphs(
            UiCanvas canvas, TextLayout layout, float originX, float originY,
            float r, float g, float b, float a) {
        java.util.List<TextLayout.Line> lines = layout.lines();
        for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            TextLayout.Line line = lines.get(lineIndex);
            float lineX = originX + line.x();
            float baseline = originY + line.baseline();
            java.util.List<TextLayout.PlacedGlyph> glyphs = line.glyphs();
            for (int glyphIndex = 0; glyphIndex < glyphs.size(); glyphIndex++) {
                TextLayout.PlacedGlyph glyph = glyphs.get(glyphIndex);
                if (!glyph.visible()) {
                    continue;
                }
                GlyphSlot slot = glyph.slot();
                TextMeshBuilder builder = canvas.textBuilder(slot.page());
                builder.setClip(canvas.clipMinX(), canvas.clipMinY(), canvas.clipMaxX(), canvas.clipMaxY());
                float x0 = lineX + glyph.x();
                float y0 = baseline + glyph.y();
                if (canvas.hasTextOcclusion()) {
                    addGlyphOccluded(builder, canvas, x0, y0, x0 + slot.width(), y0 + slot.height(),
                            slot.u0(), slot.v0(), slot.u1(), slot.v1(), r, g, b, a);
                } else {
                    builder.addGlyph(x0, y0, x0 + slot.width(), y0 + slot.height(),
                            slot.u0(), slot.v0(), slot.u1(), slot.v1(), r, g, b, a);
                }
            }
        }
    }

    /** 依次围绕全部轴对齐遮挡矩形分割字形四边形，整个过程不分配临时对象。 */
    private static void addGlyphOccluded(
            TextMeshBuilder builder, UiCanvas canvas,
            float x0, float y0, float x1, float y1,
            float u0, float v0, float u1, float v1,
            float r, float g, float b, float a) {
        addGlyphOccluded(builder, canvas, 0, x0, y0, x1, y1, x0, y0, x1, y1, u0, v0, u1, v1, r, g, b, a);
    }

    private static void addGlyphOccluded(
            TextMeshBuilder builder, UiCanvas canvas, int occlusionIndex,
            float sx0, float sy0, float sx1, float sy1,
            float gx0, float gy0, float gx1, float gy1,
            float u0, float v0, float u1, float v1,
            float r, float g, float b, float a) {
        if (sx1 <= sx0 || sy1 <= sy0) {
            return;
        }
        if (occlusionIndex >= canvas.textOcclusionCount()) {
            addSubGlyph(builder, sx0, sy0, sx1, sy1, gx0, gy0, gx1, gy1, u0, v0, u1, v1, r, g, b, a);
            return;
        }
        float ox0 = canvas.textOcclusionMinX(occlusionIndex);
        float oy0 = canvas.textOcclusionMinY(occlusionIndex);
        float ox1 = canvas.textOcclusionMaxX(occlusionIndex);
        float oy1 = canvas.textOcclusionMaxY(occlusionIndex);
        float ix0 = Math.max(sx0, ox0);
        float iy0 = Math.max(sy0, oy0);
        float ix1 = Math.min(sx1, ox1);
        float iy1 = Math.min(sy1, oy1);
        if (ix1 <= ix0 || iy1 <= iy0) {
            addGlyphOccluded(builder, canvas, occlusionIndex + 1, sx0, sy0, sx1, sy1,
                    gx0, gy0, gx1, gy1, u0, v0, u1, v1, r, g, b, a);
            return;
        }
        if (ix0 <= sx0 && ix1 >= sx1 && iy0 <= sy0 && iy1 >= sy1) {
            return;
        }
        if (iy0 > sy0) {
            addGlyphOccluded(builder, canvas, occlusionIndex + 1, sx0, sy0, sx1, iy0,
                    gx0, gy0, gx1, gy1, u0, v0, u1, v1, r, g, b, a);
        }
        if (iy1 < sy1) {
            addGlyphOccluded(builder, canvas, occlusionIndex + 1, sx0, iy1, sx1, sy1,
                    gx0, gy0, gx1, gy1, u0, v0, u1, v1, r, g, b, a);
        }
        if (ix0 > sx0) {
            addGlyphOccluded(builder, canvas, occlusionIndex + 1, sx0, iy0, ix0, iy1,
                    gx0, gy0, gx1, gy1, u0, v0, u1, v1, r, g, b, a);
        }
        if (ix1 < sx1) {
            addGlyphOccluded(builder, canvas, occlusionIndex + 1, ix1, iy0, sx1, iy1,
                    gx0, gy0, gx1, gy1, u0, v0, u1, v1, r, g, b, a);
        }
    }

    private static void addSubGlyph(
            TextMeshBuilder builder,
            float sx0, float sy0, float sx1, float sy1,
            float gx0, float gy0, float gx1, float gy1,
            float u0, float v0, float u1, float v1,
            float r, float g, float b, float a) {
        if (sx1 <= sx0 || sy1 <= sy0) {
            return;
        }
        float invW = 1.0f / (gx1 - gx0);
        float invH = 1.0f / (gy1 - gy0);
        float du = u1 - u0;
        float dv = v1 - v0;
        float su0 = u0 + (sx0 - gx0) * invW * du;
        float su1 = u0 + (sx1 - gx0) * invW * du;
        float sv0 = v0 + (sy0 - gy0) * invH * dv;
        float sv1 = v0 + (sy1 - gy0) * invH * dv;
        builder.addGlyph(sx0, sy0, sx1, sy1, su0, sv0, su1, sv1, r, g, b, a);
    }

    /** 在文本后面绘制选择突出显示（发射到文本网格中，因此在字形之前绘制）。 */
    public void drawSelection(
            UiCanvas canvas,
            TextLayout layout,
            float originX,
            float originY,
            int startUtf16,
            int endUtf16,
            int rgb,
            float alpha) {
        if (startUtf16 >= endUtf16 || alpha <= 0.0f || atlas.pageCount() == 0) {
            return;
        }
        TextMeshBuilder builder = decorationBuilder(canvas);
        if (builder == null) {
            return;
        }
        float r = UiCanvas.red(rgb);
        float g = UiCanvas.green(rgb);
        float b = UiCanvas.blue(rgb);
        float a = clamp01(alpha);
        float whiteU = atlas.whiteU();
        float whiteV = atlas.whiteV();
        float lineHeight = layout.lineHeight();
        java.util.List<TextLayout.Line> lines = layout.lines();
        for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            TextLayout.Line line = lines.get(lineIndex);
            int from = Math.max(startUtf16, line.start());
            int to = Math.min(endUtf16, line.end());
            if (from >= to) {
                continue;
            }
            float x0 = originX + lineCaretX(line, from);
            float x1 = originX + lineCaretX(line, to);
            if (x1 > x0) {
                builder.addSolid(x0, originY + line.top() + 1.0f,
                        x1, originY + line.top() + lineHeight - 1.0f,
                        whiteU, whiteV, r, g, b, a);
            }
        }
    }

    /** 在 UTF-16 范围下绘制下划线（用于 IME 预编辑组合）。 */
    public void drawUnderline(
            UiCanvas canvas,
            TextLayout layout,
            float originX,
            float originY,
            int startUtf16,
            int endUtf16,
            int rgb,
            float alpha,
            float thickness) {
        if (startUtf16 >= endUtf16 || alpha <= 0.0f || atlas.pageCount() == 0) {
            return;
        }
        TextMeshBuilder builder = decorationBuilder(canvas);
        if (builder == null) {
            return;
        }
        float r = UiCanvas.red(rgb);
        float g = UiCanvas.green(rgb);
        float b = UiCanvas.blue(rgb);
        float a = clamp01(alpha);
        float whiteU = atlas.whiteU();
        float whiteV = atlas.whiteV();
        float t = Math.max(1.0f, thickness);
        java.util.List<TextLayout.Line> lines = layout.lines();
        for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            TextLayout.Line line = lines.get(lineIndex);
            int from = Math.max(startUtf16, line.start());
            int to = Math.min(endUtf16, line.end());
            if (from >= to) {
                continue;
            }
            float x0 = originX + lineCaretX(line, from);
            float x1 = originX + lineCaretX(line, to);
            if (x1 > x0) {
                float underlineY = originY + line.baseline() + Math.max(1.0f, layout.metrics().descent() * 0.45f);
                builder.addUnderline(x0, underlineY, x1 - x0, t, whiteU, whiteV, r, g, b, a);
            }
        }
    }

    /** 在 UTF-16 索引处绘制垂直插入插入符（在字形之后绘制，因此它保持在顶部）。 */
    public void drawCaret(
            UiCanvas canvas,
            TextLayout layout,
            float originX,
            float originY,
            int utf16Index,
            int rgb,
            float alpha,
            float thickness) {
        if (alpha <= 0.0f || atlas.pageCount() == 0) {
            return;
        }
        TextMeshBuilder builder = decorationBuilder(canvas);
        if (builder == null) {
            return;
        }
        float[] caret = layout.caretPosition(utf16Index);
        builder.addCaret(originX + caret[0], originY + caret[1] + 2.0f,
                originY + caret[1] + caret[2] - 2.0f, thickness,
                atlas.whiteU(), atlas.whiteV(),
                UiCanvas.red(rgb), UiCanvas.green(rgb), UiCanvas.blue(rgb), clamp01(alpha));
    }

    private TextMeshBuilder decorationBuilder(UiCanvas canvas) {
        TextMeshBuilder builder = canvas.textBuilder(0);
        builder.setClip(canvas.clipMinX(), canvas.clipMinY(), canvas.clipMaxX(), canvas.clipMaxY());
        return builder;
    }

    /** 插入符 x 坐标相对于行内索引的布局左边缘。 */
    private static float lineCaretX(TextLayout.Line line, int utf16Index) {
        float x = line.x();
        java.util.List<TextLayout.PlacedGlyph> glyphs = line.glyphs();
        for (int index = 0; index < glyphs.size(); index++) {
            TextLayout.PlacedGlyph glyph = glyphs.get(index);
            if (glyph.start() >= utf16Index) {
                break;
            }
            if (glyph.end() <= utf16Index) {
                x = line.x() + glyph.penX() + glyph.slot().advance();
            } else {
                break;
            }
        }
        return x;
    }

    private static float clamp01(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }
}
