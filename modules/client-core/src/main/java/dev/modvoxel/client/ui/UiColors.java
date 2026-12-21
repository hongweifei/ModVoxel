package dev.modvoxel.client.ui;

/**
 * 主题系统共享的纯 24 位颜色数学、界面和测试：sRGB 亮度、WCAG 对比度、确定性通道混合和 Alpha 过度合成。
 */
public final class UiColors {

    private UiColors() {
    }

    /** WCAG 包装 {@code 0xRRGGBB} 颜色的相对亮度。 */
    public static double luminance(int rgb) {
        double r = linear((rgb >>> 16) & 0xFF);
        double g = linear((rgb >>> 8) & 0xFF);
        double b = linear(rgb & 0xFF);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    /** 两种不透明颜色之间的 WCAG 对比度为 {@code [1, 21]}。 */
    public static double contrastRatio(int first, int second) {
        double a = luminance(first);
        double b = luminance(second);
        double lighter = Math.max(a, b);
        double darker = Math.min(a, b);
        return (lighter + 0.05) / (darker + 0.05);
    }

    /** 两种颜色的线性混合；{@code t == 0} 返回 {@code first}。 */
    public static int mix(int first, int second, float t) {
        float clamped = Math.max(0.0f, Math.min(1.0f, t));
        int r = Math.round(((first >>> 16) & 0xFF) * (1.0f - clamped) + ((second >>> 16) & 0xFF) * clamped);
        int g = Math.round(((first >>> 8) & 0xFF) * (1.0f - clamped) + ((second >>> 8) & 0xFF) * clamped);
        int b = Math.round((first & 0xFF) * (1.0f - clamped) + (second & 0xFF) * clamped);
        return (r << 16) | (g << 8) | b;
    }

    /** 将每个 RGB 通道乘以 {@code factor}（钳位）。 */
    public static int scale(int rgb, float factor) {
        int r = clampChannel(((rgb >>> 16) & 0xFF) * factor);
        int g = clampChannel(((rgb >>> 8) & 0xFF) * factor);
        int b = clampChannel((rgb & 0xFF) * factor);
        return (r << 16) | (g << 8) | b;
    }

    /** 将 {@code source} 与 {@code alpha} 复合到不透明的 {@code background} 上。 */
    public static int composite(int source, float alpha, int background) {
        return mix(background, source, Math.max(0.0f, Math.min(1.0f, alpha)));
    }

    private static int clampChannel(float value) {
        return Math.max(0, Math.min(255, Math.round(value)));
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
