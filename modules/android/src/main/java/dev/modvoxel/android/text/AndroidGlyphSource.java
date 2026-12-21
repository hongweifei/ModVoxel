package dev.modvoxel.android.text;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;

import dev.modvoxel.client.text.FontMetrics;
import dev.modvoxel.client.text.GlyphBitmap;
import dev.modvoxel.client.text.GlyphSource;
import dev.modvoxel.client.ui.lang.UiFontCatalog;

import java.util.List;
import java.util.Objects;

/**
 * Android {@link GlyphSource} 由平台 Typeface/Minikin 字体引擎支持。
 *
 * <p>它使用资源声明的默认逻辑字族（当前为 {@code sans-serif}）与正常/粗体/斜体样式位来进行度量和光栅化。单个逻辑系列就足够了，因为 Minikin
 * 在光栅时间解析了平台字体后备链：拉丁文、CJK、韩文、组合标记和（系统有可用的字形）表情符号都被覆盖，而无需捆绑字体文件。{@code Paint.hasGlyph} 报告每个代码点的覆盖范围，光栅化是白色 {@code Canvas.drawText}，其 8
 * 位覆盖范围存储为共享 {@link GlyphBitmap} Alpha 通道。</p>
 *
 * <p>光栅化基元是可注入的，因此选择/样式映射和字形-图集集成可以在 JVM 上进行单元测试，而无需实时 Android 图形管线。</p>
 */
public final class AndroidGlyphSource implements GlyphSource {

    /** 平台逻辑字族优先级，来自 {@code modvoxel:ui/fonts/android-families.txt}。 */
    public static final List<String> DEFAULT_FAMILIES = UiFontCatalog.androidFamilies();
    /** {@link PaintGlyphRasterizer} 使用的首选逻辑系统面。 */
    public static final String DEFAULT_FAMILY = DEFAULT_FAMILIES.get(0);
    /** 逻辑字体链的稳定图集键标识符。 */
    public static final String DEFAULT_ID = "android:" + DEFAULT_FAMILY;

    /**
     * 平台光栅化/度量原语。实现不需要捆绑字体文件，并且可以使用 Minikin 的内置后备。
     */
    public interface Rasterizer {
        boolean covers(int codePoint, int typefaceStyle);
        FontMetrics metrics(int pixelSize, int typefaceStyle);
        GlyphBitmap rasterize(String cluster, int pixelSize, int typefaceStyle);
    }

    private final Rasterizer rasterizer;
    private final String id;

    /** 使用 Android {@code sans-serif} Paint 光栅器创建源。 */
    public AndroidGlyphSource() {
        this(new PaintGlyphRasterizer());
    }

    /** 具有显式光栅化基元的测试/扩展构造函数。 */
    AndroidGlyphSource(Rasterizer rasterizer) {
        this(rasterizer, DEFAULT_ID);
    }

    AndroidGlyphSource(Rasterizer rasterizer, String id) {
        this.rasterizer = Objects.requireNonNull(rasterizer, "rasterizer");
        this.id = Objects.requireNonNull(id, "id");
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public boolean covers(int codePoint) {
        return rasterizer.covers(codePoint, style(false, false));
    }

    @Override
    public FontMetrics metrics(int pixelSize, boolean bold, boolean italic) {
        return rasterizer.metrics(Math.max(1, pixelSize), style(bold, italic));
    }

    @Override
    public GlyphBitmap rasterize(String cluster, int pixelSize, boolean bold, boolean italic) {
        Objects.requireNonNull(cluster, "cluster");
        return rasterizer.rasterize(cluster, Math.max(1, pixelSize), style(bold, italic));
    }

    /** Android 字体样式位用于请求的视觉样式。 */
    public static int style(boolean bold, boolean italic) {
        return (bold ? Typeface.BOLD : Typeface.NORMAL)
                | (italic ? Typeface.ITALIC : Typeface.NORMAL);
    }
}
