package dev.modvoxel.desktop.text;

import dev.modvoxel.client.text.FontMetrics;
import dev.modvoxel.client.text.GlyphBitmap;
import dev.modvoxel.client.text.GlyphSource;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 桌面 {@link GlyphSource} 由通过 AWT 安装的系统字体支持。它从不传送或复制字体文件：使用 {@link GraphicsEnvironment} 发现系列，根据 CJK/拉丁后备优先级列表进行过滤，并根据需要光栅化为内存中的覆盖位图。
 *
 * <p>光栅化对整个字素簇使用 {@link Font#createGlyphVector}，因此组合标记、变体选择器和代理对保持一个形状单元。每个簇都会选择链中可以显示完整簇的第一个系列（回落到基本代码点的表面），这使得拉丁文、中文、日文、韩文和符号可以正常工作，而无需捆绑字体。</p>
 */
public final class AwtGlyphSource implements GlyphSource {

    /** 首选 Windows 系列，按后备顺序排列。在运行时检查可用性。 */
    public static final List<String> DEFAULT_FAMILIES = List.of(
            "Microsoft YaHei UI", "Microsoft YaHei",
            "Noto Sans SC", "SimSun", "DengXian",
            "Microsoft JhengHei", "Yu Gothic", "Malgun Gothic",
            "Segoe UI", "Arial", "Dialog", "SansSerif");

    static {
        // 字体枚举/光栅化到 BufferedImage 可以工作无头并避免创建
        // 第二个 AWT 显示/事件在 GLFW 旁边循环。仅当启动器未选择时才默认。
        if (System.getProperty("java.awt.headless") == null) {
            System.setProperty("java.awt.headless", "true");
        }
    }

    private static final FontRenderContext FRC =
            new FontRenderContext(null, true, true);
    private static final Object METRICS_LOCK = new Object();

    private final List<String> families;
    private final String id;
    private final Map<FontKey, Font> fonts = new HashMap<>();
    private final Map<FontKey, FontMetrics> metrics = new HashMap<>();
    private final BufferedImage metricsImage = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);

    private record FontKey(String family, int pixelSize, int style) {
    }

    /** 使用内置回退顺序创建源，仅保留已安装的系列。 */
    public static AwtGlyphSource createDefault() {
        return new AwtGlyphSource(DEFAULT_FAMILIES);
    }

    /**
     * 从显式系列优先级列表创建源。失踪家庭被跳过；诸如 {@code Dialog}/{@code SansSerif} 之类的逻辑族始终被接受作为最终的后备。
     */
    public AwtGlyphSource(List<String> preferredFamilies) {
        Objects.requireNonNull(preferredFamilies, "preferredFamilies");
        Set<String> installed = new HashSet<>();
        for (String family : GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames(Locale.ROOT)) {
            installed.add(family.toLowerCase(Locale.ROOT));
        }
        List<String> resolved = new ArrayList<>();
        for (String family : preferredFamilies) {
            if (family == null || family.isBlank()) {
                continue;
            }
            boolean logical = family.equals(Font.DIALOG) || family.equals(Font.SANS_SERIF)
                    || family.equals(Font.SERIF) || family.equals(Font.MONOSPACED);
            if (logical || installed.contains(family.toLowerCase(Locale.ROOT))) {
                resolved.add(family);
            }
        }
        if (resolved.isEmpty()) {
            resolved.add(Font.SANS_SERIF);
        }
        this.families = List.copyOf(resolved);
        this.id = "awt:" + this.families.get(0);
    }

    @Override
    public String id() {
        return id;
    }

    public List<String> families() {
        return families;
    }

    @Override
    public boolean covers(int codePoint) {
        if (!Character.isValidCodePoint(codePoint)) {
            return false;
        }
        for (String family : families) {
            if (font(family, 16, Font.PLAIN).canDisplay(codePoint)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public FontMetrics metrics(int pixelSize, boolean bold, boolean italic) {
        int size = Math.max(1, pixelSize);
        FontKey key = new FontKey(families.get(0), size, awtStyle(bold, italic));
        synchronized (METRICS_LOCK) {
            FontMetrics cached = metrics.get(key);
            if (cached != null) {
                return cached;
            }
            Font font = font(key.family(), size, key.style());
            java.awt.FontMetrics fm = metricsImage.createGraphics().getFontMetrics(font);
            FontMetrics result = new FontMetrics(fm.getAscent(), fm.getDescent(), fm.getLeading());
            metrics.put(key, result);
            return result;
        }
    }

    @Override
    public GlyphBitmap rasterize(String cluster, int pixelSize, boolean bold, boolean italic) {
        Objects.requireNonNull(cluster, "cluster");
        if (cluster.isEmpty()) {
            return new GlyphBitmap(0, 0, 0, 0, 0.0f, new byte[0]);
        }
        int size = Math.max(1, pixelSize);
        int style = awtStyle(bold, italic);
        Font chosen = null;
        for (String family : families) {
            Font candidate = font(family, size, style);
            if (candidate.canDisplayUpTo(cluster) < 0) {
                chosen = candidate;
                break;
            }
        }
        if (chosen == null) {
            int base = cluster.codePointAt(0);
            for (String family : families) {
                Font candidate = font(family, size, style);
                if (candidate.canDisplay(base)) {
                    chosen = candidate;
                    break;
                }
            }
        }
        if (chosen == null) {
            return null;
        }
        return rasterizeCluster(chosen, cluster);
    }

    private GlyphBitmap rasterizeCluster(Font font, String cluster) {
        GlyphVector vector = font.createGlyphVector(FRC, cluster);
        Rectangle2D bounds = vector.getVisualBounds();
        float advance = (float) vector.getGlyphPosition(vector.getNumGlyphs()).getX();
        if (cluster.isBlank() || bounds.getWidth() <= 0.0 || bounds.getHeight() <= 0.0) {
            return new GlyphBitmap(0, 0, 0, 0, Math.max(0.0f, advance), new byte[0]);
        }
        int pad = 1;
        int minX = (int) Math.floor(bounds.getMinX()) - pad;
        int minY = (int) Math.floor(bounds.getMinY()) - pad;
        int width = (int) Math.ceil(bounds.getMaxX()) - minX + pad;
        int height = (int) Math.ceil(bounds.getMaxY()) - minY + pad;
        width = Math.max(1, width);
        height = Math.max(1, height);

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                    RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            graphics.setColor(Color.WHITE);
            graphics.translate(-minX, -minY);
            graphics.fill(vector.getOutline());
        } finally {
            graphics.dispose();
        }

        byte[] alpha = new byte[width * height];
        int lit = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int value = (image.getRGB(x, y) >>> 24) & 0xFF;
                alpha[y * width + x] = (byte) value;
                if (value != 0) {
                    lit++;
                }
            }
        }
        if (lit == 0 && !cluster.isBlank()) {
            return null;
        }
        // 方位角是从基线开始测量的：Java2D 的 y 轴向下，因此 -minY 向上。
        return new GlyphBitmap(width, height, minX, -minY, Math.max(0.0f, advance), alpha);
    }

    private Font font(String family, int pixelSize, int style) {
        FontKey key = new FontKey(family, pixelSize, style);
        synchronized (fonts) {
            Font cached = fonts.get(key);
            if (cached != null) {
                return cached;
            }
            Font font = new Font(family, style, 1).deriveFont((float) pixelSize);
            fonts.put(key, font);
            return font;
        }
    }

    private static int awtStyle(boolean bold, boolean italic) {
        return (bold ? Font.BOLD : Font.PLAIN) | (italic ? Font.ITALIC : Font.PLAIN);
    }
}
