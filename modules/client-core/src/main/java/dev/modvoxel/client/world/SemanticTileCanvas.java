package dev.modvoxel.client.world;

/** 用于程序瓷砖绘制的最小确定性 16x16 RGBA 像素画布。 */
final class SemanticTileCanvas {
    static final int SIZE = 16;

    final byte[] pixels = new byte[SIZE * SIZE * 4];

    void set(int x, int y, int rgb) {
        set(x, y, rgb, 255);
    }

    void set(int x, int y, int rgb, int alpha) {
        if (x < 0 || y < 0 || x >= SIZE || y >= SIZE) {
            return;
        }
        int offset = (y * SIZE + x) * 4;
        pixels[offset] = (byte) ((rgb >>> 16) & 0xFF);
        pixels[offset + 1] = (byte) ((rgb >>> 8) & 0xFF);
        pixels[offset + 2] = (byte) (rgb & 0xFF);
        pixels[offset + 3] = (byte) (alpha & 0xFF);
    }

    int get(int x, int y) {
        int offset = (y * SIZE + x) * 4;
        return ((pixels[offset] & 0xFF) << 16)
                | ((pixels[offset + 1] & 0xFF) << 8)
                | (pixels[offset + 2] & 0xFF);
    }

    void fill(int red, int green, int blue, int alpha) {
        int rgb = ((red & 0xFF) << 16) | ((green & 0xFF) << 8) | (blue & 0xFF);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                set(x, y, rgb, alpha);
            }
        }
    }
}
