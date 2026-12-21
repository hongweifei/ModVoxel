package dev.modvoxel.desktop.render;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 将捕获的 RGBA/BGRA 帧缓冲区字节写入 PNG 文件。 */
public final class Screenshot {

    private Screenshot() {
    }

    /**
     * @param width 像素宽度
     * @param height 像素高度
     * @param pixels 紧密排列的 4 字节像素
     * @param flipY true 当源行从底部开始时（OpenGL 约定）
     * @param bgra true 当源通道顺序为蓝-绿-红-alpha 时
     */
    public static void write(
            Path file, int width, int height, byte[] pixels, boolean flipY, boolean bgra) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Screenshot dimensions must be positive");
        }
        if (pixels.length != width * height * 4) {
            throw new IllegalArgumentException(
                    "Screenshot pixel buffer has " + pixels.length + " bytes; expected " + width * height * 4);
        }
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] argb = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        for (int y = 0; y < height; y++) {
            int sourceRow = flipY ? height - 1 - y : y;
            int sourceBase = sourceRow * width * 4;
            int targetBase = y * width;
            for (int x = 0; x < width; x++) {
                int offset = sourceBase + x * 4;
                int c0 = pixels[offset] & 0xFF;
                int c1 = pixels[offset + 1] & 0xFF;
                int c2 = pixels[offset + 2] & 0xFF;
                int alpha = pixels[offset + 3] & 0xFF;
                int r = bgra ? c2 : c0;
                int g = c1;
                int b = bgra ? c0 : c2;
                argb[targetBase + x] = (alpha << 24) | (r << 16) | (g << 8) | b;
            }
        }
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (!ImageIO.write(image, "png", file.toFile())) {
                throw new IllegalStateException("No PNG writer available for screenshot " + file);
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Failed to write screenshot " + file, failure);
        }
    }
}
