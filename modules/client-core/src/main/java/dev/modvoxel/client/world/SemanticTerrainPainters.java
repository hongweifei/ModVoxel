package dev.modvoxel.client.world;

import static dev.modvoxel.client.world.SemanticPatternPainters.*;
import static dev.modvoxel.client.world.SemanticTileCanvas.SIZE;
import static dev.modvoxel.client.world.SemanticTileMath.*;

/** 程序地形瓷砖画家：石头、土壤、草、沙子、砾石和粘土。 */
final class SemanticTerrainPainters {
    private SemanticTerrainPainters() {
    }

    static void drawStone(SemanticTileCanvas canvas, long seed, int base, int light, int dark) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float noise = noise01(seed, x, y);
                int color = mix(base, noise > 0.55f ? light : dark, Math.abs(noise - 0.5f) * 0.75f);
                canvas.set(x, y, color);
            }
        }
        // 软裂纹/簇。
        long crackSeed = seed ^ 0x51A7L;
        for (int i = 0; i < 4; i++) {
            int x = (int) (hash(crackSeed, i, 0) & 15);
            int y = (int) (hash(crackSeed, i, 1) & 15);
            int length = 4 + (int) (hash(crackSeed, i, 2) & 3);
            for (int step = 0; step < length; step++) {
                int px = (x + step) & 15;
                int py = (y + (step >> 1)) & 15;
                canvas.set(px, py, shade(canvas.get(px, py), 0.82f));
            }
        }
        if ((seed & 3L) == 0L) {
            drawSpeckleCluster(canvas, seed ^ 0x9E37L, light, 5);
        }
    }

    static void drawDeepslate(SemanticTileCanvas canvas, long seed) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float band = ((y % 4) == 0) ? 0.78f : 1.0f;
                float noise = noise01(seed, x, y);
                int color = mix(0x44484F, noise > 0.6f ? 0x5B6068 : 0x34373D, 0.6f);
                canvas.set(x, y, shade(color, band));
            }
        }
        for (int i = 0; i < 3; i++) {
            int x = (int) (hash(seed ^ 0xDEE9L, i, 0) & 15);
            int y = (int) (hash(seed ^ 0xDEE9L, i, 1) & 15);
            for (int k = 0; k < 4; k++) {
                canvas.set((x + k) & 15, y, shade(canvas.get((x + k) & 15, y), 0.75f));
            }
        }
    }

    static void drawCobble(SemanticTileCanvas canvas, long seed) {
        int base = 0x7F858C;
        for (int cellY = 0; cellY < 4; cellY++) {
            for (int cellX = 0; cellX < 4; cellX++) {
                long cellSeed = seed ^ (cellX * 31L + cellY * 7919L);
                int gray = 0x66 + (int) (hash(cellSeed, 3, 7) & 0x3FL);
                int shade = (gray << 16) | ((gray + 4) << 8) | (gray + 8);
                int x0 = cellX * 4;
                int y0 = cellY * 4;
                int ox = (int) (hash(cellSeed, 1, 2) % 2);
                int oy = (int) (hash(cellSeed, 4, 5) % 2);
                for (int dy = 0; dy < 4; dy++) {
                    for (int dx = 0; dx < 4; dx++) {
                        int x = (x0 + dx + ox) & 15;
                        int y = (y0 + dy + oy) & 15;
                        float noise = noise01(cellSeed, dx, dy);
                        int color = mix(shade, mix(shade, 0xA9AFB5, 0.5f), noise * 0.5f);
                        if (dx == 0 || dy == 0) {
                            color = shade(color, 0.62f);
                        }
                        canvas.set(x, y, color);
                    }
                }
            }
        }
    }

    static void drawDirt(SemanticTileCanvas canvas, long seed) {
        int dirt = 0x7B5639;
        int light = 0x9C7250;
        int dark = 0x543823;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(dirt, n > 0.55f ? light : dark, Math.abs(n - 0.5f) * 0.9f);
                canvas.set(x, y, color);
            }
        }
        drawSpeckleCluster(canvas, seed ^ 0xD1A7L, 0x9C9588, 6);
        drawSpeckleCluster(canvas, seed ^ 0x4411L, 0x5A4030, 5);
    }

    static void drawGrassTop(SemanticTileCanvas canvas, long seed) {
        int grass = 0x5E9C3B;
        int light = 0x8BC85A;
        int dark = 0x3F7429;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(grass, n > 0.55f ? light : dark, Math.abs(n - 0.5f) * 0.8f);
                canvas.set(x, y, color);
            }
        }
        for (int i = 0; i < 14; i++) {
            int x = (int) (hash(seed ^ 0xA11L, i, 0) & 15);
            int y = (int) (hash(seed ^ 0xA11L, i, 1) & 15);
            canvas.set(x, y, ((i & 1) == 0) ? light : dark);
            if (y + 1 < SIZE) {
                canvas.set(x, y + 1, dark);
            }
        }
    }

    static void drawGrassSide(SemanticTileCanvas canvas, long seed) {
        drawDirt(canvas, seed ^ 0x5151L);
        long fringeSeed = seed ^ 0xF217L;
        for (int x = 0; x < SIZE; x++) {
            int depth = 3 + (int) (hash(fringeSeed, x, 0) & 1);
            for (int y = 0; y <= depth; y++) {
                float n = noise01(seed, x, y);
                int green = mix(0x5E9C3B, n > 0.5f ? 0x8BC85A : 0x3F7429, 0.4f);
                if (y == depth) {
                    green = shade(green, 0.72f);
                }
                canvas.set(x, y, green);
            }
        }
    }

    static void drawSand(SemanticTileCanvas canvas, long seed) {
        int sand = 0xD9C98A;
        int light = 0xF0E3AC;
        int dark = 0xB7A66A;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(sand, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.6f);
                if (((x + y + (int) (seed & 3)) % 5) == 0) {
                    color = mix(color, light, 0.35f);
                }
                canvas.set(x, y, color);
            }
        }
        drawSpeckleCluster(canvas, seed ^ 0x5A4DL, 0xF6EBC0, 4);
    }

    static void drawSandstone(SemanticTileCanvas canvas, long seed) {
        drawSand(canvas, seed);
        for (int y = 0; y < SIZE; y++) {
            if (y % 5 == 2 || y % 5 == 3) {
                for (int x = 0; x < SIZE; x++) {
                    canvas.set(x, y, shade(canvas.get(x, y), 0.88f));
                }
            }
        }
        drawBrickPattern(canvas, seed ^ 0x5A7L, 0xCDBB7C, 0xA8945B);
    }

    static void drawGravel(SemanticTileCanvas canvas, long seed) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int base = mix(0x777B7E, n > 0.5f ? 0xA3A7AA : 0x55595D, 0.55f);
                if (((x / 2 + y / 2 + (int) (seed & 7)) % 5) == 0) {
                    base = shade(base, 0.78f);
                }
                canvas.set(x, y, base);
            }
        }
    }

    static void drawClay(SemanticTileCanvas canvas, long seed) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(0x9CA4B0, n > 0.5f ? 0xBFC6D0 : 0x7F8794, Math.abs(n - 0.5f) * 0.5f);
                if ((x + y) % 9 == 0) {
                    color = shade(color, 0.9f);
                }
                canvas.set(x, y, color);
            }
        }
    }

}
