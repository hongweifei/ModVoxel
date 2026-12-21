package dev.modvoxel.client.text;

import java.util.Objects;

/**
 * 固定像素大小的一个字素簇的光栅化字形覆盖位图。
 *
 * <p>{@code alpha} 是一个紧密封装的行优先 8 位覆盖掩码（{@code width * height} 字节，{@code 255} 完全覆盖）。{@code bearingX} 是从笔位置到位图左边缘的水平偏移，{@code bearingY} 是从基线到位图上边缘的距离。{@code advance}
 * 是以像素为单位的笔前进，并且可能是小数。空字形 （空格）的宽度/高度为零，并且数组为空。</p>
 */
public record GlyphBitmap(
        int width,
        int height,
        int bearingX,
        int bearingY,
        float advance,
        byte[] alpha) {

    public GlyphBitmap {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("Glyph dimensions must not be negative");
        }
        Objects.requireNonNull(alpha, "alpha");
        if (alpha.length != width * height) {
            throw new IllegalArgumentException(
                    "Glyph alpha length " + alpha.length + " does not match " + width + "x" + height);
        }
        if (!Float.isFinite(advance) || advance < 0.0f) {
            throw new IllegalArgumentException("Glyph advance must be finite and non-negative");
        }
        alpha = alpha.length == 0 ? new byte[0] : alpha.clone();
    }

    @Override
    public byte[] alpha() {
        return alpha.length == 0 ? new byte[0] : alpha.clone();
    }
}
