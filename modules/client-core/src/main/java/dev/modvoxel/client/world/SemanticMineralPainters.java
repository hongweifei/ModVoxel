package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;

import static dev.modvoxel.client.world.SemanticPatternPainters.drawSpeckleCluster;
import static dev.modvoxel.client.world.SemanticTerrainPainters.*;
import static dev.modvoxel.client.world.SemanticTileCanvas.SIZE;
import static dev.modvoxel.client.world.SemanticTileMath.*;
import static dev.modvoxel.client.world.SemanticTilePalette.*;

/** 程序矿物瓷砖画家：冰、雪、方解石、灵魂页岩、矿石、晶体、硫磺和金属。 */
final class SemanticMineralPainters {
    private SemanticMineralPainters() {
    }

    static void drawIce(SemanticTileCanvas canvas, long seed, int base, int light, int dark) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(base, n > 0.5f ? light : dark, 0.35f + Math.abs(n - 0.5f) * 0.35f);
                if (((x + y + (int) (seed & 3)) % 10) == 0) {
                    color = mix(color, light, 0.55f);
                }
                canvas.set(x, y, color);
            }
        }
        for (int i = 0; i < 3; i++) {
            int sx = (int) (hash(seed ^ 0x1C3L, i, 0) & 15);
            int sy = (int) (hash(seed ^ 0x1C3L, i, 1) & 15);
            for (int step = 0; step < 5; step++) {
                int x = (sx + step) & 15;
                int y = (sy + (step >> 1)) & 15;
                canvas.set(x, y, light);
            }
        }
    }

    static void drawPackedIce(SemanticTileCanvas canvas, long seed, int base, int light, int dark) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int diagonal = (x + y) % 8;
                float n = noise01(seed, x, y);
                int color = diagonal < 3 ? mix(base, light, 0.45f) : mix(base, dark, 0.35f + n * 0.2f);
                if (x % 5 == 0 || y % 5 == 0) {
                    color = mix(color, light, 0.35f);
                }
                canvas.set(x, y, color);
            }
        }
        drawSpeckleCluster(canvas, seed ^ 0xFACE5L, light, 6);
    }

    static void drawFrostedIce(SemanticTileCanvas canvas, long seed) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(0xC5E6F4, n > 0.5f ? 0xE9F7FD : 0x9CC9DC, Math.abs(n - 0.5f) * 0.6f);
                if ((x + y) % 7 == 0) {
                    color = mix(color, 0xFFFFFF, 0.5f);
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawIcicleTile(SemanticTileCanvas canvas, long seed) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(0xA6D9F0, n > 0.5f ? 0xE6F8FF : 0x6FA9C8, Math.abs(n - 0.5f) * 0.7f);
                if (x % 4 == 0 || y % 5 == 0) {
                    color = mix(color, 0xFFFFFF, 0.35f);
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawSnow(SemanticTileCanvas canvas, long seed, int base, int shadeColor, int light) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(base, n > 0.5f ? light : shadeColor, Math.abs(n - 0.5f) * 0.5f);
                if ((x + y * 2) % 13 == 0) {
                    color = mix(color, 0xBCD6E8, 0.45f);
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawCalcite(SemanticTileCanvas canvas, long seed) {
        int base = 0xE6E0D0;
        int light = 0xF7F4EA;
        int dark = 0xC8C0AE;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.55f);
                if ((x * 2 + y) % 11 == 0) {
                    color = mix(color, 0xB7AE9A, 0.5f);
                }
                canvas.set(x, y, color);
            }
        }
        for (int i = 0; i < 2; i++) {
            int startX = (int) (hash(seed ^ 0xCA1C, i, 0) & 15);
            int startY = (int) (hash(seed ^ 0xCA1C, i, 1) & 15);
            for (int step = 0; step < 6; step++) {
                int x = (startX + step) & 15;
                int y = (startY + step / 2) & 15;
                canvas.set(x, y, mix(canvas.get(x, y), 0xA89F8C, 0.6f));
            }
        }
    }

    static void drawSoulshale(SemanticTileCanvas canvas, long seed) {
        int base = 0x3D3448;
        int light = 0x5C4F6E;
        int dark = 0x241E2D;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(base, n > 0.52f ? light : dark, Math.abs(n - 0.5f) * 0.8f);
                if (y % 5 == 0) {
                    color = shade(color, 0.72f);
                }
                canvas.set(x, y, color);
            }
        }
        drawSpeckleCluster(canvas, seed ^ 0x50F15L, 0x8872A6, 5);
    }

    static void drawOre(SemanticTileCanvas canvas, long seed, ResourceLocation id, Block block) {
        Family baseFamily = oreBase(id);
        SemanticTileCanvas baseCanvas = new SemanticTileCanvas();
        if (baseFamily == Family.DEEPSLATE) {
            drawDeepslate(baseCanvas, seed);
        } else if (baseFamily == Family.PACKED_ICE) {
            drawPackedIce(baseCanvas, seed, 0x7FC8E8, 0xB8E8F7, 0x4E9CC4);
        } else if (baseFamily == Family.ICE) {
            drawIce(baseCanvas, seed, 0x9AD4EE, 0xC8ECFA, 0x6FAED0);
        } else if (baseFamily == Family.SOULSHALE) {
            drawSoulshale(baseCanvas, seed);
        } else if (baseFamily == Family.SANDSTONE) {
            drawSandstone(baseCanvas, seed);
        } else {
            drawStone(baseCanvas, seed, 0x8A8F96, 0xB2B8BE, 0x5F646B);
        }
        System.arraycopy(baseCanvas.pixels, 0, canvas.pixels, 0, canvas.pixels.length);
        int fleck = oreFleckColor(id);
        int fleckLight = mix(fleck, 0xFFFFFF, 0.45f);
        int fleckDark = shade(fleck, 0.62f);
        long fleckSeed = seed ^ 0x0FE5L;
        int clusters = 5;
        for (int i = 0; i < clusters; i++) {
            int cx = 2 + (int) (hash(fleckSeed, i, 0) % 12);
            int cy = 2 + (int) (hash(fleckSeed, i, 1) % 12);
            canvas.set(cx, cy, fleckLight);
            canvas.set(cx + 1, cy, fleck);
            canvas.set(cx, cy + 1, fleck);
            canvas.set(cx + 1, cy + 1, fleckDark);
            if ((i & 1) == 0) {
                canvas.set(cx - 1, cy, fleckDark);
                canvas.set(cx + 2, cy + 1, fleck);
            }
        }
    }

    static void drawCrystal(SemanticTileCanvas canvas, long seed, int base, int light, int dark) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(base, dark, 0.25f + n * 0.25f);
                int facet = Math.floorMod(x * 2 + y * 3 + (int) (seed & 7), 9);
                if (facet < 2) {
                    color = light;
                } else if (facet == 2) {
                    color = mix(base, light, 0.4f);
                }
                canvas.set(x, y, color);
            }
        }
        // 明亮的星星亮点。
        canvas.set(7, 7, 0xFFFFFF);
        canvas.set(8, 7, light);
        canvas.set(7, 8, light);
        canvas.set(8, 8, base);
    }

    static void drawSulfur(SemanticTileCanvas canvas, long seed) {
        int base = 0xE6D32E;
        int light = 0xF7EE7A;
        int dark = 0xA8931A;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.9f);
                if ((x * 3 + y * 2) % 11 == 0) {
                    color = dark;
                }
                canvas.set(x, y, color);
            }
        }
        drawSpeckleCluster(canvas, seed ^ 0x5A1F0L, 0xFFF6A8, 6);
    }

    static void drawMetalBlock(SemanticTileCanvas canvas, long seed, int base) {
        int light = mix(base, 0xFFFFFF, 0.55f);
        int dark = shade(base, 0.58f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float band = (float) Math.sin((x + y * 0.5) * 1.1) * 0.5f + 0.5f;
                int color = mix(base, band > 0.5f ? light : dark, Math.abs(band - 0.5f) * 0.65f);
                if (x == 1 || x == SIZE - 2 || y == 1 || y == SIZE - 2) {
                    color = mix(color, light, 0.35f);
                }
                if ((x == 2 || x == SIZE - 3) && (y == 2 || y == SIZE - 3)) {
                    color = light;
                }
                canvas.set(x, y, color);
            }
        }
    }

}
