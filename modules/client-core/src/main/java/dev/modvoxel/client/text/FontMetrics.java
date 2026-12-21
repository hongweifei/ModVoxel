package dev.modvoxel.client.text;

/**
 * 光栅像素大小的垂直字体度量（以像素为单位）。{@code ascent} 是从基线到行框顶部的距离，{@code descent} 低于基线，{@code leading} 是建议的额外行间距。
 */
public record FontMetrics(float ascent, float descent, float leading) {

    public FontMetrics {
        if (!Float.isFinite(ascent) || !Float.isFinite(descent) || !Float.isFinite(leading)
                || ascent < 0.0f || descent < 0.0f || leading < 0.0f) {
            throw new IllegalArgumentException("Font metrics must be finite and non-negative");
        }
    }

    /** 一个行框的高度，包括行距。 */
    public float lineHeight() {
        return ascent + descent + leading;
    }
}
