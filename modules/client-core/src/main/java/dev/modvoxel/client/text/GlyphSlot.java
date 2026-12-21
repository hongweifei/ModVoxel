package dev.modvoxel.client.text;

/**
 * {@link GlyphAtlas} 页面内一个光栅化字形的位置。
 *
 * <p>{@code page < 0} 标记没有位图（空白）的字形：它仍然带有 {@code advance}。对于真实的字形{@code u0/v0/u1/v1}，使用左上角原点（V 向下增长）标准化图集坐标，匹配文本着色器和 {@code TextureData} 行顺序。{@code bearingX} 是相对于笔的，{@code bearingY}
 * 是从基线向上测量的。</p>
 */
public record GlyphSlot(
        int page,
        int x,
        int y,
        int width,
        int height,
        float u0,
        float v0,
        float u1,
        float v1,
        int bearingX,
        int bearingY,
        float advance) {

    public boolean hasBitmap() {
        return page >= 0 && width > 0 && height > 0;
    }
}
