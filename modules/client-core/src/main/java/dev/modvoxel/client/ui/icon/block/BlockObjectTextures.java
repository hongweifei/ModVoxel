package dev.modvoxel.client.ui.icon.block;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;
import static dev.modvoxel.client.ui.icon.block.BlockTextures.*;

/** 方块特定的面部图案（熔炉、工作台、信标、浮雕……）。 */
public final class BlockObjectTextures {
    private BlockObjectTextures() {
    }

    public static void drawPumpkin(int[] tex, int base, boolean top, boolean carved, boolean lit) {
        int dark = darken(base, 0.32f);
        int light = lighten(base, 0.28f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x % 4 == 0) ? dark : (x % 4 == 1 ? light : base);
                if (top) {
                    if (x == 7 || x == 8) color = 0x6E8A3A;
                } else if (carved && y >= 4 && y <= 11) {
                    boolean eye = (y == 4 || y == 5) && ((x >= 4 && x <= 5) || (x >= 10 && x <= 11));
                    boolean nose = (y == 7) && (x == 7 || x == 8);
                    boolean mouth = y >= 9 && y <= 11 && x >= 4 && x <= 11;
                    if (eye || nose || mouth) {
                        color = lit ? 0xFFE066 : 0x2A1A0E;
                    }
                }
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
    }

    public static void drawMelon(int[] tex, int base, boolean top) {
        int dark = darken(base, 0.35f);
        int light = lighten(base, 0.25f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x % 4 == 0) ? dark : (x % 4 == 1 ? light : base);
                if (top && (x == 7 || x == 8) && y < 5) color = 0x6E8A3A;
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
    }

    public static void drawCactusTex(int[] tex, int base, boolean top) {
        int dark = darken(base, 0.35f);
        int light = lighten(base, 0.25f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x % 4 == 0) ? dark : (x % 4 == 1 ? light : base);
                if (!top && (x + y * 3) % 7 == 0) color = 0xE8F2B0;
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
    }

    public static void drawBookshelf(int[] tex, int base, int wood) {
        drawPlanks(tex, wood, 0L, false);
        int[] books = {0xA83A3A, 0x3A6AA8, 0x3A8A4A, 0xD8B04A, 0x7A4A9A, 0xC86A3A};
        for (int shelf = 0; shelf < 2; shelf++) {
            int y0 = shelf == 0 ? 2 : 9;
            fillRect(tex, 1, y0, 15, y0 + 1, darken(wood, 0.5f));
            for (int x = 2; x < 14; x++) {
                if ((x + shelf * 3) % 2 == 0) {
                    int color = books[(x + shelf * 2) % books.length];
                    fillRect(tex, x, y0 + 1, x + 1, y0 + 6, color);
                    set(tex, x, y0 + 2, lighten(color, 0.3f));
                }
            }
            fillRect(tex, 1, y0 + 6, 15, y0 + 7, darken(wood, 0.55f));
        }
    }

    public static void drawCraftingTop(int[] tex, int wood) {
        drawPlanks(tex, wood, 0L, false);
        int dark = darken(wood, 0.55f);
        for (int i = 2; i <= 13; i += 4) {
            fillRect(tex, i, 2, i + 1, 14, dark);
            fillRect(tex, 2, i, 14, i + 1, dark);
        }
        strokeRect(tex, 2, 2, 14, 14, dark);
    }

    public static void drawCraftingSide(int[] tex, BlockStyle st) {
        int wood = st.wood >= 0 ? st.wood : 0x9C7A4B;
        drawPlanks(tex, wood, st.seed, false);
        int dark = darken(wood, 0.5f);
        fillRect(tex, 2, 2, 6, 3, dark);
        fillRect(tex, 3, 3, 4, 7, 0x8A8E96);
        fillRect(tex, 10, 3, 11, 8, 0xB8BEC6);
        fillRect(tex, 9, 8, 13, 9, dark);
        line(tex, 4, 10, 11, 10, dark);
    }

    public static int[] furnaceFront(BlockStyle st, int[] side) {
        int[] tex = side.clone();
        int dark = 0x1A1C20;
        fillRect(tex, 3, 5, 13, 14, dark);
        fillRect(tex, 4, 4, 12, 6, darken(st.base, 0.35f));
        fillRect(tex, 5, 11, 11, 14, st.path.contains("smoker") ? 0xC86A2A : 0xF27A2E);
        fillRect(tex, 7, 9, 9, 14, 0xFFE066);
        if (st.path.contains("blast_furnace")) {
            fillRect(tex, 3, 2, 13, 3, darken(st.base, 0.5f));
            fillRect(tex, 3, 14, 13, 15, darken(st.base, 0.5f));
        }
        if (st.path.contains("smoker")) {
            fillRect(tex, 4, 2, 12, 4, 0x4A4E56);
        }
        return tex;
    }

    public static void drawSculk(int[] tex, int base, BlockStyle st, boolean top) {
        int dark = darken(base, 0.35f);
        int light = lighten(base, 0.35f);
        int glow = 0x4AD6D0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(st.seed, x, y);
                int color = n > 0.7f ? light : n < 0.3f ? dark : base;
                if ((x * 3 + y * 5) % 11 == 0) color = glow;
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
        if (st.path.contains("sensor")) {
            fillCircle(tex, 8, 8, 3, 0x1A5A5E);
            fillCircle(tex, 8, 8, 1, glow);
            if (st.path.contains("calibrated")) {
                fillRect(tex, 3, 1, 5, 3, 0x6A8A8A);
                fillRect(tex, 11, 1, 13, 3, 0x6A8A8A);
            }
        } else if (st.path.contains("shrieker")) {
            fillRect(tex, 5, 6, 11, 11, 0x1A3E42);
            fillRect(tex, 6, 7, 10, 10, glow);
        } else if (st.path.contains("catalyst")) {
            fillCircle(tex, 8, 8, 3, glow);
            fillCircle(tex, 8, 8, 1, 0xFFFFFF);
        } else if (top) {
            for (int i = 0; i < 4; i++) {
                fillRect(tex, 3 + i * 3, 3, 5 + i * 3, 12, dark);
            }
        }
    }

    public static void drawTarget(int[] tex, int base, boolean top) {
        int red = 0xC93B3B;
        int white = 0xF2EEE2;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float d = (float) Math.sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f));
                int color = d > 6.2f ? 0x9A7A4A : d > 4.6f ? white : d > 3.0f ? red : d > 1.4f ? white : red;
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
    }

    public static void drawSpawner(int[] tex, int base, long seed, boolean trial) {
        int dark = trial ? 0x1E2E36 : 0x1A1E24;
        int metal = trial ? 0x5A8A9A : 0x4A5058;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                tex[y * SIZE + x] = 0xFF000000 | ((x % 4 == 0 || y % 4 == 0) ? metal : dark);
            }
        }
        set(tex, 6, 6, trial ? 0xF2B84A : 0x6AE8A0);
        set(tex, 10, 9, trial ? 0x4AD6C8 : 0xF2B84A);
        set(tex, 7, 11, 0x6AE8A0);
    }

    public static void drawBeacon(int[] tex, int base, boolean top) {
        int glass = 0x8AE8F0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) ? 0x4A9AA8 : glass;
                if (x - y == 0 || x - y == 1) color = 0xFFFFFF;
                if (y >= 13) color = 0x2A2438;
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
        fillCircle(tex, 8, 7, 2, 0xFFFFFF);
    }

    public static void drawDaylight(int[] tex, int base, boolean top) {
        int panel = 0x4A8AB8;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = base;
                if (top && x >= 2 && x <= 13 && y >= 2 && y <= 13) {
                    color = (x == 2 || y == 2 || x == 13 || y == 13) ? 0xE8C24A : panel;
                }
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
    }

    public static void drawBeehive(int[] tex, int base, boolean top) {
        int dark = darken(base, 0.35f);
        int light = lighten(base, 0.28f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (y % 4 == 0) ? dark : (y % 4 == 1 ? light : base);
                if (!top && x >= 6 && x <= 9 && y >= 6 && y <= 11) color = 0x2A1E14;
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
    }

    public static void drawBarrel(int[] tex, int base, boolean top) {
        int wood = stWoodOr(base);
        drawPlanks(tex, wood, 0L, false);
        int band = 0x5A5E66;
        fillRect(tex, 0, 3, 16, 5, band);
        fillRect(tex, 0, 11, 16, 13, band);
        if (top) {
            fillRect(tex, 0, 0, 16, 2, darken(wood, 0.3f));
            fillRect(tex, 0, 14, 16, 16, darken(wood, 0.3f));
        }
    }

    public static int stWoodOr(int base) {
        return base == 0 ? 0x8A6A43 : base;
    }

    public static void drawComposter(int[] tex, int base) {
        int wood = base;
        int dark = darken(wood, 0.4f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x % 4 == 0) ? dark : wood;
                if (y == 0 || y == 15) color = dark;
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
        fillRect(tex, 3, 4, 13, 8, 0x3A2E22);
    }

    public static void drawJukebox(int[] tex, int base, boolean top, boolean jukebox) {
        drawPlanks(tex, jukebox ? base : 0x8A5A3A, jukebox ? 0L : 17L, false);
        if (jukebox && top) {
            fillCircle(tex, 8, 8, 4, 0x24262E);
            fillCircle(tex, 8, 8, 2, 0xE8C24A);
            set(tex, 8, 8, 0x1A1A1E);
        } else if (jukebox) {
            fillRect(tex, 3, 4, 13, 12, 0x3A2A1A);
            fillCircle(tex, 8, 8, 3, 0x24262E);
            fillCircle(tex, 8, 8, 1, 0xE8C24A);
        } else {
            fillRect(tex, 2, 5, 14, 11, 0x5A3A2A);
            fillRect(tex, 4, 6, 7, 8, 0xE8C24A);
            fillRect(tex, 9, 6, 12, 8, 0x9AD8E8);
            fillRect(tex, 5, 9, 11, 10, 0x3A2418);
            set(tex, 3, 6, 0xF2F2F2);
        }
    }

    public static void drawPiston(int[] tex, int base, boolean top) {
        int wood = stWoodOr(base);
        drawPlanks(tex, wood, 0L, false);
        int metal = 0xB8BEC6;
        if (top) {
            fillRect(tex, 3, 3, 13, 13, metal);
            strokeRect(tex, 3, 3, 13, 13, darken(metal, 0.4f));
        } else {
            fillRect(tex, 0, 2, 16, 4, darken(wood, 0.4f));
            fillRect(tex, 0, 12, 16, 14, darken(wood, 0.4f));
            fillRect(tex, 5, 5, 11, 11, 0x4A4E56);
        }
    }

    public static void drawObserver(int[] tex, int base, boolean top) {
        int stone = 0x5A5E66;
        drawStoneNoise(tex, stone, 0L);
        if (!top) {
            fillRect(tex, 3, 4, 13, 11, 0x2A2E34);
            fillRect(tex, 6, 6, 10, 9, 0xC93B3B);
            set(tex, 7, 7, 0xFF8A7A);
        } else {
            fillRect(tex, 4, 4, 12, 12, 0x4A4E56);
            line(tex, 5, 10, 10, 5, 0xD8DCE2);
        }
    }

    public static void drawDispenser(int[] tex, int base, boolean top) {
        drawStoneNoise(tex, base, 0L);
        if (!top) {
            fillRect(tex, 4, 4, 12, 12, 0x2A2E34);
            fillCircle(tex, 8, 8, 3, 0x1A1C20);
            fillCircle(tex, 8, 8, 1, 0x8A9098);
        }
    }

    public static void drawEnchanting(int[] tex, int base, boolean top) {
        int obsidian = 0x221C2E;
        drawStoneNoise(tex, obsidian, 0L);
        if (top) {
            fillRect(tex, 2, 2, 14, 14, 0xA83A4A);
            fillRect(tex, 4, 4, 12, 12, 0x7A2A3A);
            fillPoly(tex, new int[] {6, 8, 8, 5, 10, 8, 8, 11}, 0xF2EEE2);
        } else {
            fillRect(tex, 4, 4, 12, 12, 0x7A4A2E);
        }
    }

    public static void drawPortalFrame(int[] tex, int base, boolean top) {
        drawStoneNoise(tex, 0xE2E0A8, 0L);
        if (top) {
            fillCircle(tex, 8, 8, 4, 0x3A6A4A);
            fillCircle(tex, 8, 8, 2, 0x6AD8A0);
            set(tex, 8, 8, 0x1A2E24);
        } else {
            fillRect(tex, 4, 5, 12, 11, 0x3A6A4A);
        }
    }

    public static void drawRespawnAnchor(int[] tex, int base, boolean top) {
        int obsidian = 0x2A2038;
        drawStoneNoise(tex, obsidian, 0L);
        if (top) {
            fillCircle(tex, 8, 8, 3, 0x4AD6A0);
            fillCircle(tex, 8, 8, 1, 0xE8FFFF);
        } else {
            fillRect(tex, 5, 5, 11, 11, 0x4A3A5A);
            set(tex, 7, 7, 0x6AE8C0);
            set(tex, 9, 9, 0x6AE8C0);
        }
    }

    public static void drawSeaLantern(int[] tex, int base) {
        int light = 0xE8FBF8;
        int mid = 0x9ADBD3;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = ((x + y) % 5 == 0) ? light : mid;
                if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) color = 0x5AA8A0;
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
    }

    public static void drawGlowstone(int[] tex, int base, long seed) {
        int light = 0xFFF0A0;
        int dark = 0xB8862A;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                tex[y * SIZE + x] = 0xFF000000 | (n > 0.65f ? light : n < 0.35f ? dark : base);
            }
        }
    }

    public static void drawHay(int[] tex, int base, boolean top) {
        int dark = 0xA86A2A;
        int light = 0xF2D46A;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = (x % 4 == 0) ? dark : (x % 4 == 1 ? light : base);
                if (!top && (y == 2 || y == 13)) color = 0xA85A2A;
                tex[y * SIZE + x] = 0xFF000000 | color;
            }
        }
    }

    public static void drawSponge(int[] tex, int base, long seed) {
        int dark = 0x9A9A3A;
        int light = 0xE8E08A;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                tex[y * SIZE + x] = 0xFF000000 | (n > 0.68f ? light : n < 0.3f ? dark : base);
            }
        }
    }

    public static void drawStoneNoise(int[] tex, int base, long seed) {
        int light = lighten(base, 0.22f);
        int dark = darken(base, 0.3f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float n = noise(seed, x, y);
                tex[y * SIZE + x] = 0xFF000000 | (n > 0.64f ? light : n < 0.34f ? dark : base);
            }
        }
    }


}
