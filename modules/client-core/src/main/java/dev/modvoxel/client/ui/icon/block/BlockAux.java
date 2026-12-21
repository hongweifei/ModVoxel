package dev.modvoxel.client.ui.icon.block;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;

/** 由方块形状画家共享的小型像素形状助手。 */
public final class BlockAux {
    private BlockAux() {
    }

    public static void drawLeafCluster(int[] out, int x0, int y0, int x1, int y1, int[] palette, long seed) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                float dx = (x - (x0 + x1) * 0.5f) / ((x1 - x0) * 0.55f);
                float dy = (y - (y0 + y1) * 0.5f) / ((y1 - y0) * 0.55f);
                if (dx * dx + dy * dy <= 1.0f) {
                    float n = noise(seed, x, y);
                    set(out, x, y, n > 0.66f ? palette[2] : n < 0.3f ? palette[1] : palette[0]);
                }
            }
        }
    }

    public static void fillRoundRect(int[] out, int x0, int y0, int x1, int y1, int rgb) {
        fillRect(out, x0 + 1, y0, x1 - 1, y1, rgb);
        fillRect(out, x0, y0 + 1, x1, y1 - 1, rgb);
    }

    public static void strokeCircle(int[] out, int cx, int cy, int radius, int rgb) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float d = (float) Math.sqrt((x - cx + 0.5f) * (x - cx + 0.5f) + (y - cy + 0.5f) * (y - cy + 0.5f));
                if (d >= radius - 0.7f && d <= radius + 0.3f) {
                    set(out, x, y, rgb);
                }
            }
        }
    }

}
