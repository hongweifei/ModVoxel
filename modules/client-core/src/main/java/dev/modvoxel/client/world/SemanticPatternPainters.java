package dev.modvoxel.client.world;

import static dev.modvoxel.client.world.SemanticTileCanvas.SIZE;
import static dev.modvoxel.client.world.SemanticTileMath.*;

/** 程序覆盖、砖、抛光/凿刻/柱状图案和后备瓷砖画家。 */
final class SemanticPatternPainters {
    private SemanticPatternPainters() {
    }

    static void drawCrackOverlay(SemanticTileCanvas canvas, long seed, int stage, int maxStage) {
        int lines = 2 + stage * 2;
        long crackSeed = seed ^ 0xC7ACL;
        for (int i = 0; i < lines; i++) {
            int x = (int) (hash(crackSeed, i, 0) & 15);
            int y = (int) (hash(crackSeed, i, 1) & 15);
            int dx = (hash(crackSeed, i, 2) & 1L) == 0 ? 1 : -1;
            int dy = (hash(crackSeed, i, 3) & 1L) == 0 ? 1 : -1;
            int length = 3 + stage;
            for (int step = 0; step < length; step++) {
                int px = (x + (step / 2) * dx) & 15;
                int py = (y + (step - step / 2) * dy) & 15;
                canvas.set(px, py, mix(canvas.get(px, py), 0x1E2A36, 0.72f));
            }
        }
        // 裂缝阶段使瓷砖稍微变暗，阶段 0 保持明亮。
        float tint = 1.0f - 0.07f * stage / Math.max(1, maxStage);
        for (int i = 0; i < canvas.pixels.length; i += 4) {
            canvas.pixels[i] = (byte) Math.min(255, Math.max(0, (canvas.pixels[i] & 0xFF) * tint));
            canvas.pixels[i + 1] = (byte) Math.min(255, Math.max(0, (canvas.pixels[i + 1] & 0xFF) * tint));
            canvas.pixels[i + 2] = (byte) Math.min(255, Math.max(0, (canvas.pixels[i + 2] & 0xFF) * tint));
        }
    }

    static void drawBrickPattern(SemanticTileCanvas canvas, long seed, int brick, int mortar) {
        for (int y = 0; y < SIZE; y++) {
            int row = y / 4;
            for (int x = 0; x < SIZE; x++) {
                int offset = (row & 1) * 4;
                int bx = (x + offset) % 8;
                int by = y % 4;
                int color = canvas.get(x, y);
                if (by == 0 || bx == 0) {
                    color = mortar;
                } else {
                    long brickSeed = seed ^ (row * 131L + (x + offset) / 8 * 17L);
                    float variation = (hash(brickSeed, x, y) & 0xFF) / 255.0f;
                    color = mix(brick, variation > 0.5f ? mix(brick, 0xFFFFFF, 0.18f) : shade(brick, 0.82f), 0.55f);
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawPolishedGlints(SemanticTileCanvas canvas, long seed, int base) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = canvas.get(x, y);
                color = mix(color, base, 0.55f);
                if ((x + y) % 6 == 0) {
                    color = mix(color, 0xFFFFFF, 0.28f);
                }
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                    color = shade(color, 0.86f);
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawChiseledFrame(SemanticTileCanvas canvas, long seed, int base) {
        int dark = shade(base, 0.58f);
        int light = mix(base, 0xFFFFFF, 0.32f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = canvas.get(x, y);
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                    color = dark;
                } else if (x == 1 || y == 1 || x == SIZE - 2 || y == SIZE - 2) {
                    color = light;
                } else if (x >= 4 && x <= 11 && y >= 4 && y <= 11) {
                    if (x == 4 || y == 4 || x == 11 || y == 11) {
                        color = dark;
                    } else if ((x - 7) * (x - 7) + (y - 7) * (y - 7) <= 5) {
                        color = light;
                    } else {
                        color = shade(base, 0.8f);
                    }
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawPillarFlutes(SemanticTileCanvas canvas, long seed, int base) {
        int dark = shade(base, 0.62f);
        int light = mix(base, 0xFFFFFF, 0.38f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int flute = x % 4;
                int color = flute == 0 ? dark : flute == 1 ? light : base;
                float n = noise01(seed, x, y);
                color = mix(color, (y % 8 == 0) ? dark : color, 0.25f + n * 0.15f);
                canvas.set(x, y, color);
            }
        }
    }

    static void drawPillarEnd(SemanticTileCanvas canvas, long seed, int base) {
        int dark = shade(base, 0.58f);
        int light = mix(base, 0xFFFFFF, 0.35f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = base;
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                    color = dark;
                } else if (x == 2 || y == 2 || x == SIZE - 3 || y == SIZE - 3) {
                    color = light;
                } else if (x >= 5 && x <= 10 && y >= 5 && y <= 10) {
                    color = (x == 5 || y == 5 || x == 10 || y == 10) ? dark : light;
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawSpeckleCluster(SemanticTileCanvas canvas, long seed, int color, int count) {
        for (int i = 0; i < count; i++) {
            int x = (int) (hash(seed, i, 0) & 15);
            int y = (int) (hash(seed, i, 1) & 15);
            canvas.set(x, y, color);
            if ((i & 1) == 0 && x + 1 < SIZE) {
                canvas.set(x + 1, y, shade(color, 0.9f));
            }
        }
    }

    static void drawFallback(SemanticTileCanvas canvas, long seed, String key) {
        long hash = seedOf(key);
        float hue = ((hash >>> 48) & 0xFFFF) / 65536.0f;
        int base = hsvToRgb(hue, 0.48f, 0.62f);
        int light = mix(base, 0xFFFFFF, 0.28f);
        int dark = shade(base, 0.62f);
        int pattern = (int) ((hash >>> 32) & 3L);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(hash, x, y);
                int color = mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.7f);
                switch (pattern) {
                    case 0 -> {
                        if ((x + y) % 7 == 0) {
                            color = light;
                        }
                    }
                    case 1 -> {
                        if (y % 4 == 0) {
                            color = dark;
                        }
                    }
                    case 2 -> {
                        if ((x / 2 + y / 2) % 2 == 0) {
                            color = mix(color, light, 0.25f);
                        }
                    }
                    default -> {
                        if (x % 5 == 0) {
                            color = shade(color, 0.8f);
                        }
                    }
                }
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                    color = shade(color, 0.85f);
                }
                canvas.set(x, y, color);
            }
        }
    }
}
