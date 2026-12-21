package dev.modvoxel.client.text;

/**
 * Unicode 文本的视觉样式。{@code pixelSize} 是帧缓冲区像素中的字体大小；{@code scale} 乘以它，然后舍入为整数栅格大小（使用 {@code 1.0} 实现像素精确字形，使用 {@code 2.0} 实现 UI 缩放）。绘图时，{@code rgb}
 * 为 {@code 0xRRGGBB}，{@code alpha} 被钳位到 {@code [0, 1]}。
 */
public record TextStyle(
        int pixelSize,
        int rgb,
        float alpha,
        boolean bold,
        boolean italic,
        boolean shadow,
        float scale,
        float lineGap) {

    public static final int DEFAULT_RGB = 0xF4F6FA;
    public static final int SHADOW_RGB = 0x101318;

    public TextStyle {
        if (pixelSize < 1 || pixelSize > 512) {
            throw new IllegalArgumentException("Text pixel size must be in [1, 512], got " + pixelSize);
        }
        if (!Float.isFinite(alpha) || alpha < 0.0f || alpha > 1.0f) {
            throw new IllegalArgumentException("Text alpha must be finite and in [0, 1]");
        }
        if (!Float.isFinite(scale) || scale <= 0.0f) {
            throw new IllegalArgumentException("Text scale must be finite and positive");
        }
        if (!Float.isFinite(lineGap)) {
            throw new IllegalArgumentException("Text line gap must be finite");
        }
        rgb &= 0xFFFFFF;
    }

    public static TextStyle of(int pixelSize, int rgb) {
        return new TextStyle(pixelSize, rgb, 1.0f, false, false, false, 1.0f, 0.0f);
    }

    public static TextStyle of(int pixelSize, int rgb, float alpha) {
        return new TextStyle(pixelSize, rgb, alpha, false, false, false, 1.0f, 0.0f);
    }

    /** 应用 {@link #scale} 后的光栅像素大小，至少为 1。 */
    public int rasterPixelSize() {
        return Math.max(1, Math.round(pixelSize * scale));
    }

    /** 从光栅大小导出的阴影偏移（以像素为单位）。 */
    public float shadowOffset() {
        return Math.max(1.0f, Math.round(rasterPixelSize() * 0.09f));
    }

    public TextStyle withColor(int newRgb) {
        return new TextStyle(pixelSize, newRgb, alpha, bold, italic, shadow, scale, lineGap);
    }

    public TextStyle withColor(int newRgb, float newAlpha) {
        return new TextStyle(pixelSize, newRgb, newAlpha, bold, italic, shadow, scale, lineGap);
    }

    public TextStyle withAlpha(float newAlpha) {
        return new TextStyle(pixelSize, rgb, newAlpha, bold, italic, shadow, scale, lineGap);
    }

    public TextStyle withBold(boolean newBold) {
        return new TextStyle(pixelSize, rgb, alpha, newBold, italic, shadow, scale, lineGap);
    }

    public TextStyle withItalic(boolean newItalic) {
        return new TextStyle(pixelSize, rgb, alpha, bold, newItalic, shadow, scale, lineGap);
    }

    public TextStyle withShadow(boolean newShadow) {
        return new TextStyle(pixelSize, rgb, alpha, bold, italic, newShadow, scale, lineGap);
    }

    public TextStyle withScale(float newScale) {
        return new TextStyle(pixelSize, rgb, alpha, bold, italic, shadow, newScale, lineGap);
    }

    public TextStyle withPixelSize(int newPixelSize) {
        return new TextStyle(newPixelSize, rgb, alpha, bold, italic, shadow, scale, lineGap);
    }
}
