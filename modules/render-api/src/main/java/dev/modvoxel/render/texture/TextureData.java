package dev.modvoxel.render.texture;

import java.util.Objects;

/**
 * 不可变的 CPU 侧纹理图像。像素阵列在构造时和访问时被复制。
 */
public final class TextureData {

    public static final int MAX_DIMENSION = 16384;

    private final int width;
    private final int height;
    private final TextureFormat format;
    private final byte[] pixels;

    public TextureData(int width, int height, TextureFormat format, byte[] pixels) {
        this(width, height, format, pixels, true);
    }

    private TextureData(int width, int height, TextureFormat format, byte[] pixels, boolean copy) {
        if (width < 1 || width > MAX_DIMENSION || height < 1 || height > MAX_DIMENSION) {
            throw new IllegalArgumentException(
                    "Texture dimensions must be in [1, " + MAX_DIMENSION + "], got " + width + "x" + height);
        }
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(pixels, "pixels");
        long expected = (long) width * (long) height * (long) format.bytesPerPixel();
        if (pixels.length != expected) {
            throw new IllegalArgumentException(
                    "Texture pixel array has " + pixels.length + " bytes; expected " + expected
                            + " for " + width + "x" + height + " " + format);
        }
        this.width = width;
        this.height = height;
        this.format = format;
        this.pixels = copy ? pixels.clone() : pixels;
    }

    /**
     * 创建一个纹理视图，获取 {@code pixels} 的所有权，而不进行复制。调用者在传递数组后不得改变数组；由生成的图集和 GPU 上传路径使用。
     */
    public static TextureData owned(int width, int height, TextureFormat format, byte[] pixels) {
        return new TextureData(width, height, format, pixels, false);
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public TextureFormat format() {
        return format;
    }

    /** 返回紧密封装的像素数据的防御性副本。 */
    public byte[] pixels() {
        return pixels.clone();
    }

    /** 免分配上传路径的背景像素数组的只读视图。 */
    public byte[] pixelsUnsafe() {
        return pixels;
    }
}
