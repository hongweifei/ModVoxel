package dev.modvoxel.client.text;

import java.util.Objects;

/**
 * 确定性、无分配 {@link GlyphSource} 用于 client-core
 * 测试。它将每个非空白簇光栅化为一个小矩形，其前进取决于基本代码点，这使得拉丁/上/下、CJK、韩文和组合簇布局可在没有 AWT、Android 或 GL 的情况下观察到。此类有意仅供测试，不用作生产后备。
 */
public class FakeGlyphSource implements GlyphSource {

    public static final FontMetrics METRICS = new FontMetrics(7, 2, 0);

    private final String id;

    public FakeGlyphSource(String id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    public static FakeGlyphSource defaultSource() {
        return new FakeGlyphSource("fake");
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public boolean covers(int codePoint) {
        return Character.isValidCodePoint(codePoint) && codePoint != '\u0000';
    }

    @Override
    public FontMetrics metrics(int pixelSize, boolean bold, boolean italic) {
        return METRICS;
    }

    @Override
    public GlyphBitmap rasterize(String cluster, int pixelSize, boolean bold, boolean italic) {
        Objects.requireNonNull(cluster, "cluster");
        if (cluster.isBlank()) {
            return new GlyphBitmap(0, 0, 0, 0, 6.0f, new byte[0]);
        }
        int base = cluster.codePointAt(0);
        int width = 5;
        int height = 7;
        float advance = 6.0f + (base % 3);
        byte[] alpha = new byte[width * height];
        // 偶数/奇数基本代码点的独特确定性覆盖，全部无空格。
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                alpha[row * width + column] = (byte) (200 + ((base + row * 7 + column) % 25));
            }
        }
        return new GlyphBitmap(width, height, 0, pixelSize - height, advance, alpha);
    }
}
