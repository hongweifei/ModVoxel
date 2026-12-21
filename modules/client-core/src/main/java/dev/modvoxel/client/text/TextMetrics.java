package dev.modvoxel.client.text;

/**
 * 在其光栅像素大小下测量一个 {@link TextStyle} 的垂直度量。所有值均以帧缓冲区像素为单位。
 */
public record TextMetrics(float ascent, float descent, float leading, float lineHeight) {

    public static TextMetrics of(TextMetrics base, float lineGap) {
        float lineHeight = Math.max(1.0f, base.ascent + base.descent + base.leading);
        return new TextMetrics(base.ascent, base.descent, base.leading, lineHeight + Math.max(0.0f, lineGap));
    }
}
