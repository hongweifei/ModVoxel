package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;

import java.util.Locale;

import static dev.modvoxel.client.world.SemanticMineralPainters.drawMetalBlock;
import static dev.modvoxel.client.world.SemanticWoodPainters.drawPlanks;
import static dev.modvoxel.client.world.SemanticTileCanvas.SIZE;
import static dev.modvoxel.client.world.SemanticTileMath.*;
import static dev.modvoxel.client.world.SemanticTilePalette.*;

/** 用于彩色方块、玻璃、火把、木制装置和工作站的程序瓷砖画家。 */
final class SemanticObjectPainters {
    private SemanticObjectPainters() {
    }

    static void drawColorBlock(SemanticTileCanvas canvas, long seed, ResourceLocation id) {
        String path = id.path().toLowerCase(Locale.ROOT);
        int base = dyeColor(path);
        int light = mix(base, 0xFFFFFF, 0.36f);
        int dark = shade(base, 0.64f);
        boolean glass = path.contains("glass") || path.contains("pane");
        boolean concrete = path.contains("concrete");
        boolean terracotta = path.contains("terracotta");
        boolean wool = path.contains("wool") || path.contains("carpet");
        boolean candle = path.contains("candle");
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                if (glass) {
                    int alpha = (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) ? 228
                            : (x == 1 || y == 1 || x == SIZE - 2 || y == SIZE - 2) ? 138 : 54;
                    int color = alpha > 200 ? mix(light, 0xFFFFFF, 0.45f)
                            : alpha > 100 ? mix(base, light, 0.45f) : mix(base, 0xFFFFFF, 0.2f);
                    canvas.set(x, y, color, alpha);
                    continue;
                }
                int color;
                if (terracotta) {
                    color = mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.55f);
                    if ((x * 3 + y * 5) % 13 == 0) {
                        color = mix(color, shade(base, 0.75f), 0.5f);
                    }
                } else if (concrete) {
                    color = mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.25f);
                } else if (wool) {
                    color = mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.35f);
                    if ((x + y * 2) % 4 == 0) {
                        color = shade(color, 0.88f);
                    }
                    if (((x + 1) + y * 3) % 6 == 0) {
                        color = mix(color, light, 0.22f);
                    }
                } else if (candle) {
                    color = mix(base, y < 4 ? light : dark, 0.25f);
                    if (x % 3 == 0) {
                        color = shade(color, 0.86f);
                    }
                } else {
                    color = mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.45f);
                    if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                        color = shade(color, 0.84f);
                    }
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawBed(SemanticTileCanvas canvas, long seed, ResourceLocation id) {
        int fabric = dyeColor(id.path().toLowerCase(Locale.ROOT));
        int light = mix(fabric, 0xFFFFFF, 0.42f);
        int dark = shade(fabric, 0.6f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int color = mix(fabric, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.35f);
                if (y < 5) {
                    color = mix(0xF4F0E6, 0xE2DCCF, n * 0.6f);
                } else if (y % 4 == 0) {
                    color = shade(color, 0.8f);
                }
                if (x == 0 || x == SIZE - 1 || y == SIZE - 1) {
                    color = 0x4A3624;
                } else if (y == 5) {
                    color = shade(color, 0.7f);
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawBanner(SemanticTileCanvas canvas, long seed, ResourceLocation id) {
        int fabric = dyeColor(id.path().toLowerCase(Locale.ROOT));
        int light = mix(fabric, 0xFFFFFF, 0.38f);
        int dark = shade(fabric, 0.58f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = mix(fabric, (x + y) % 3 == 0 ? light : dark, 0.22f);
                if (x == 0 || x == SIZE - 1 || y == 0) {
                    color = dark;
                }
                int dx = Math.abs(x - 7);
                int dy = Math.abs(y - 8);
                if (dx + dy <= 4) {
                    color = (dx + dy <= 1) ? 0xF8F4E8 : light;
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawCopper(SemanticTileCanvas canvas, long seed, ResourceLocation id) {
        String path = id.path().toLowerCase(Locale.ROOT);
        int base = copperColor(id);
        drawMetalBlock(canvas, seed, base);
        int patina = path.contains("oxidized") || path.contains("oxidised") ? 0x6FC2A6
                : path.contains("weathered") || path.contains("exposed") ? 0x79B596 : 0;
        if (patina != 0) {
            for (int i = 0; i < 10; i++) {
                int x = (int) (hash(seed ^ 0xC0FFEE, i, 0) & 15);
                int y = (int) (hash(seed ^ 0xC0FFEE, i, 1) & 15);
                canvas.set(x, y, mix(canvas.get(x, y), patina, 0.55f));
                if ((i & 1) == 0 && y + 1 < SIZE) {
                    canvas.set(x, y + 1, mix(canvas.get(x, y + 1), patina, 0.35f));
                }
            }
        }
        if (path.contains("waxed")) {
            for (int i = 0; i < SIZE; i++) {
                canvas.set(i, 2, mix(canvas.get(i, 2), 0xFFFFFF, 0.32f));
            }
        }
    }

    static void drawBasalt(SemanticTileCanvas canvas, long seed) {
        int base = 0x4B4B52;
        int light = 0x6B6B74;
        int dark = 0x2D2D33;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise01(seed, x, y);
                int column = (x + (y / 5)) % 4;
                int color = mix(base, column == 0 ? light : dark, 0.35f + Math.abs(n - 0.5f) * 0.4f);
                if (x % 4 == 1) {
                    color = shade(color, 0.74f);
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawGlass(SemanticTileCanvas canvas, long seed) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int alpha = 52;
                int color = 0xB8E4F2;
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                    alpha = 232;
                    color = 0xEAF8FD;
                } else if (x == 1 || y == 1 || x == SIZE - 2 || y == SIZE - 2) {
                    alpha = 140;
                    color = 0x8FC9DD;
                }
                canvas.set(x, y, color, alpha);
            }
        }
        for (int i = 0; i < 5; i++) {
            canvas.set(3 + i, 9 - i, 0xFFFFFF, 190);
            if (3 + i + 1 < SIZE) {
                canvas.set(4 + i, 9 - i, 0xFFFFFF, 140);
            }
        }
        for (int i = 0; i < 3; i++) {
            canvas.set(11 - i, 13 - i, 0xFFFFFF, 120);
        }
    }

    static void drawTorch(SemanticTileCanvas canvas, long seed) {
        canvas.fill(0, 0, 0, 0);
        for (int y = 6; y < SIZE; y++) {
            canvas.set(7, y, 0x7A5330);
            canvas.set(8, y, 0x9A6B3E);
            if (y > 9) {
                canvas.set(7, y, 0x5E3B20);
            }
        }
        int[][] flame = {
                {7, 1, 0xFFD75A}, {8, 1, 0xFFB347}, {7, 2, 0xFFE67A}, {8, 2, 0xFFC24A},
                {6, 2, 0xFF9A2E}, {9, 2, 0xFF9A2E}, {7, 3, 0xFFF1A8}, {8, 3, 0xFFE36A},
                {6, 3, 0xFFB347}, {9, 3, 0xFFD75A}, {7, 4, 0xFFB347}, {8, 4, 0xFF8F2A},
                {7, 5, 0xFF7A1E}, {8, 5, 0xE85E18}
        };
        for (int[] pixel : flame) {
            canvas.set(pixel[0], pixel[1], pixel[2], 255);
        }
        // 头部周围柔和的深色轮廓。
        canvas.set(6, 1, 0x3A2412, 180);
        canvas.set(9, 1, 0x3A2412, 180);
        canvas.set(6, 5, 0x3A2412, 180);
        canvas.set(9, 5, 0x3A2412, 180);
    }

    static void drawJukebox(SemanticTileCanvas canvas, long seed) {
        drawPlanks(canvas, seed ^ 0x100L, 0x6B4A2F);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                    canvas.set(x, y, shade(canvas.get(x, y), 0.6f));
                }
            }
        }
        for (int y = 4; y <= 11; y++) {
            for (int x = 4; x <= 11; x++) {
                int dx = x - 7;
                int dy = y - 7;
                int dist = dx * dx + dy * dy;
                int color;
                if (dist <= 2) {
                    color = 0x1C1712;
                } else if (dist <= 8) {
                    color = (dx + dy) < 0 ? 0xC23B5A : 0xE0B64A;
                } else if (dist <= 16) {
                    color = 0x2F2A24;
                } else {
                    color = 0x6B9ECF;
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawChest(SemanticTileCanvas canvas, long seed, int wood) {
        drawPlanks(canvas, seed ^ 0xC4E5L, wood);
        for (int y = 0; y < SIZE; y++) {
            canvas.set(0, y, 0x4A4F58);
            canvas.set(SIZE - 1, y, 0x4A4F58);
        }
        for (int x = 0; x < SIZE; x++) {
            canvas.set(x, 3, 0x4A4F58);
            canvas.set(x, 4, 0x7A8088);
            canvas.set(x, 12, 0x3D4148);
        }
        for (int y = 5; y <= 10; y++) {
            canvas.set(7, y, 0xD9C06A);
            canvas.set(8, y, 0xF0DC8C);
        }
    }

    static void drawBarrel(SemanticTileCanvas canvas, long seed) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int stave = x / 3;
                float n = noise01(seed ^ stave, x, y);
                int base = (stave & 1) == 0 ? 0x7A5530 : 0x8A6239;
                int color = mix(base, n > 0.5f ? 0xB08555 : 0x4F3520, Math.abs(n - 0.5f) * 0.5f);
                if (x % 3 == 0) {
                    color = shade(color, 0.65f);
                }
                if (y == 2 || y == 3 || y == 12 || y == 13) {
                    color = mix(color, 0x4F545B, 0.7f);
                }
                canvas.set(x, y, color);
            }
        }
    }

}
