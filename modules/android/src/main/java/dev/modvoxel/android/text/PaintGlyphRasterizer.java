package dev.modvoxel.android.text;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;

import dev.modvoxel.client.text.FontMetrics;
import dev.modvoxel.client.text.GlyphBitmap;

import java.util.Objects;

/**
 * {@link AndroidGlyphSource} 的真正 Android 光栅化。
 *
 * <p>使用 {@code Typeface.create("sans-serif", style)} 加上 {@code Paint} 进行测量、覆盖（{@code Paint.hasGlyph}）和画布渲染。字形位图仅存储共享 R8 字形图集所需的 8 位 alpha 覆盖范围，因此着色器输出保持单色；超出第一阶段覆盖范围的
 * 彩色字形脚本会降级为空字形，不会伪造颜色数据。</p>
 */
final class PaintGlyphRasterizer implements AndroidGlyphSource.Rasterizer {

    private static final int PADDING = 1;

    @Override
    public boolean covers(int codePoint, int typefaceStyle) {
        if (!Character.isValidCodePoint(codePoint)) {
            return false;
        }
        Paint paint = paint(16, typefaceStyle);
        return paint.hasGlyph(new String(Character.toChars(codePoint)));
    }

    @Override
    public FontMetrics metrics(int pixelSize, int typefaceStyle) {
        Paint.FontMetrics fontMetrics = paint(pixelSize, typefaceStyle).getFontMetrics();
        float ascent = Math.max(0.0f, -fontMetrics.ascent);
        float descent = Math.max(0.0f, fontMetrics.descent);
        float leading = Math.max(0.0f, fontMetrics.leading);
        return new FontMetrics(ascent, descent, leading);
    }

    @Override
    public GlyphBitmap rasterize(String cluster, int pixelSize, int typefaceStyle) {
        Objects.requireNonNull(cluster, "cluster");
        if (cluster.isEmpty()) {
            return new GlyphBitmap(0, 0, 0, 0, 0.0f, new byte[0]);
        }
        Paint paint = paint(pixelSize, typefaceStyle);
        float advance = Math.max(0.0f, paint.measureText(cluster, 0, cluster.length()));
        if (cluster.isBlank()) {
            return new GlyphBitmap(0, 0, 0, 0, advance, new byte[0]);
        }
        int baseCodePoint = cluster.codePointAt(0);
        if (!covers(baseCodePoint, typefaceStyle)) {
            return null;
        }
        Rect bounds = new Rect();
        paint.getTextBounds(cluster, 0, cluster.length(), bounds);
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            return null;
        }
        int minX = bounds.left - PADDING;
        int minY = bounds.top - PADDING;
        int width = Math.max(1, bounds.width() + 2 * PADDING);
        int height = Math.max(1, bounds.height() + 2 * PADDING);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        text.setTypeface(Typeface.create(AndroidGlyphSource.DEFAULT_FAMILY, typefaceStyle));
        text.setTextSize(pixelSize);
        text.setFakeBoldText(false);
        text.setColor(Color.WHITE);
        canvas.drawText(cluster, -minX, -minY, text);
        int[] colors = new int[width * height];
        bitmap.getPixels(colors, 0, width, 0, 0, width, height);
        byte[] alpha = new byte[width * height];
        boolean lit = false;
        for (int index = 0; index < alpha.length; index++) {
            alpha[index] = (byte) ((colors[index] >>> 24) & 0xFF);
            if (alpha[index] != 0) {
                lit = true;
            }
        }
        bitmap.recycle();
        if (!lit) {
            return null;
        }
        return new GlyphBitmap(
                width, height, minX, -minY, Math.max(0.0f, advance), alpha);
    }

    private static Paint paint(int pixelSize, int typefaceStyle) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(Typeface.create(AndroidGlyphSource.DEFAULT_FAMILY, typefaceStyle));
        paint.setTextSize(Math.max(1.0f, (float) pixelSize));
        return paint;
    }
}
