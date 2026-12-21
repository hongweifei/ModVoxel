package dev.modvoxel.render.texture;

/**
 * 渲染器理解的 CPU 纹理像素格式契约。
 */
public enum TextureFormat {
    R8(1),
    RG8(2),
    RGBA8(4),
    BGRA8(4);

    private final int bytesPerPixel;

    TextureFormat(int bytesPerPixel) {
        this.bytesPerPixel = bytesPerPixel;
    }

    public int bytesPerPixel() {
        return bytesPerPixel;
    }
}
