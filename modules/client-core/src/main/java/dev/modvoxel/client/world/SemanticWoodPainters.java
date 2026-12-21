package dev.modvoxel.client.world;

import static dev.modvoxel.client.world.SemanticTileCanvas.SIZE;
import static dev.modvoxel.client.world.SemanticTileMath.*;

/** 程序木瓷砖画家：圆木环、树皮、木板和树叶。 */
final class SemanticWoodPainters {
    private SemanticWoodPainters() {
    }

    static void drawLogRings(SemanticTileCanvas canvas, long seed, int wood) {
        int bark = shade(wood, 0.72f);
        int ringDark = shade(wood, 0.78f);
        int ringLight = mix(wood, 0xE3C08E, 0.55f);
        int center = shade(wood, 0.55f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = x - 7.5f;
                float dy = y - 7.5f;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                int color;
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                    color = bark;
                } else {
                    int ring = (int) (dist / 1.7f + (noise01(seed, x, y) - 0.5f) * 0.4f);
                    color = (ring & 1) == 0 ? ringLight : ringDark;
                    if (dist < 1.2f) {
                        color = center;
                    }
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawBark(SemanticTileCanvas canvas, long seed, int wood) {
        int dark = shade(wood, 0.62f);
        int light = mix(wood, 0xE0B27A, 0.35f);
        int[] stripe = new int[SIZE];
        for (int x = 0; x < SIZE; x++) {
            stripe[x] = (int) (hash(seed, x, 0) & 1);
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int column = x + (int) (hash(seed ^ 0x77L, y / 4, 0) & 1);
                int base = stripe[column & 15] == 0 ? wood : shade(wood, 0.86f);
                int color = mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.65f);
                if (x % 4 == 1) {
                    color = shade(color, 0.82f);
                }
                if ((x == 3 && y == 5) || (x == 11 && y == 12)) {
                    color = shade(color, 0.65f);
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawPlanks(SemanticTileCanvas canvas, long seed, int wood) {
        int dark = shade(wood, 0.58f);
        int light = mix(wood, 0xF0CF9C, 0.42f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(wood, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.45f);
                int board = y / 4;
                int joint = (x + board * 5) % 16;
                if (y % 4 == 0) {
                    color = shade(color, 0.66f);
                } else if (y % 4 == 1) {
                    color = shade(color, 0.9f);
                }
                if (joint == 0) {
                    color = shade(color, 0.7f);
                }
                if ((x + board * 7) % 11 == 3 && (y % 4) == 2) {
                    color = shade(color, 0.82f);
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawLeaves(SemanticTileCanvas canvas, long seed, int base, int dark, int light) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(base, n > 0.52f ? light : dark, Math.abs(n - 0.5f) * 0.95f);
                if (((x * 3 + y * 5 + (int) (seed & 7)) % 11) == 0) {
                    color = shade(color, 0.58f);
                }
                int alpha = ((x + y * 3 + (int) (seed & 3)) % 13 == 0 && n < 0.5f) ? 0 : 255;
                canvas.set(x, y, color, alpha);
            }
        }
        for (int i = 0; i < 8; i++) {
            int x = (int) (hash(seed ^ 0x1EAF5L, i, 0) & 15);
            int y = (int) (hash(seed ^ 0x1EAF5L, i, 1) & 15);
            canvas.set(x, y, mix(light, 0xCDEB8A, 0.45f));
        }
    }

}
