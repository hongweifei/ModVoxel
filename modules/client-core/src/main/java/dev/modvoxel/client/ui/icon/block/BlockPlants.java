package dev.modvoxel.client.ui.icon.block;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;
import static dev.modvoxel.client.ui.icon.block.BlockTextures.*;
import static dev.modvoxel.client.ui.icon.block.BlockAux.*;
import static dev.modvoxel.client.ui.icon.block.BlockPalette.*;

/** 植物、农作物、蘑菇、珊瑚和盆栽植物的轮廓。 */
public final class BlockPlants {
    private BlockPlants() {
    }

    public static int[] drawSapling(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int wood = st.wood >= 0 ? st.wood : 0x8A6A43;
        int[] leaves = st.leaves;
        fillRect(out, 7, 9, 9, 15, wood);
        line(out, 7, 9, 7, 14, lighten(wood, 0.25f));
        drawLeafCluster(out, 3, 2, 12, 10, leaves, st.seed);
        line(out, 6, 10, 8, 7, wood);
        return out;
    }

    public static int[] drawFlower(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String p = st.path;
        if (p.contains("chorus_flower")) {
            int purple = 0xB88AE8;
            fillRect(out, 3, 5, 13, 13, purple);
            fillRect(out, 5, 3, 11, 15, purple);
            line(out, 4, 6, 4, 12, lighten(purple, 0.35f));
            line(out, 12, 6, 12, 12, darken(purple, 0.3f));
            fillCircle(out, 8, 9, 3, darken(purple, 0.25f));
            set(out, 8, 9, 0xE8D6FF);
            set(out, 6, 5, 0xFFFFFF);
            return out;
        }
        if (p.contains("cactus_flower")) {
            fillRect(out, 6, 8, 10, 14, 0x3F7A32);
            fillCircle(out, 8, 6, 4, 0xF28AB0);
            fillCircle(out, 5, 7, 2, lighten(0xF28AB0, 0.25f));
            fillCircle(out, 11, 7, 2, darken(0xF28AB0, 0.15f));
            fillCircle(out, 8, 6, 2, 0xFFE066);
            set(out, 7, 5, 0xFFFFFF);
            return out;
        }
        if (p.contains("eyeblossom")) {
            boolean open = p.contains("open");
            int pale = open ? 0xE8E2F2 : 0xB8B0C8;
            line(out, 8, 8, 8, 15, 0x4E7A42);
            line(out, 8, 11, 5, 13, 0x4E7A42);
            if (open) {
                fillPoly(out, new int[] {8, 3, 12, 7, 8, 10, 4, 7}, pale);
                fillCircle(out, 8, 7, 2, 0x8A6AB8);
                fillPoly(out, new int[] {5, 7, 11, 7, 8, 12}, pale);
                set(out, 8, 6, 0xFFFFFF);
            } else {
                fillPoly(out, new int[] {6, 4, 10, 4, 11, 9, 8, 12, 5, 9}, pale);
                line(out, 8, 5, 8, 11, darken(pale, 0.3f));
                set(out, 7, 5, 0xFFFFFF);
            }
            return out;
        }
        if (p.contains("wildflower")) {
            line(out, 8, 15, 8, 8, 0x4E8B3A);
            line(out, 6, 15, 5, 10, 0x4E8B3A);
            line(out, 11, 15, 12, 9, 0x4E8B3A);
            fillCircle(out, 8, 5, 3, 0xF29BB6);
            fillCircle(out, 4, 8, 2, 0xF2D43C);
            fillCircle(out, 12, 7, 2, 0x9A6BE0);
            set(out, 8, 5, 0xFFF0A0);
            set(out, 4, 8, 0xFFFFFF);
            set(out, 12, 7, 0xFFFFFF);
            return out;
        }
        if (p.contains("wither_rose")) {
            int dark = 0x4A4450;
            line(out, 8, 8, 8, 15, 0x5A5248);
            fillPoly(out, new int[] {8, 2, 11, 5, 14, 5, 11, 8, 13, 12, 8, 10, 3, 12, 5, 8, 2, 5, 5, 5}, dark);
            set(out, 8, 6, 0xB86AE8);
            set(out, 5, 6, 0x8A4AB8);
            return out;
        }
        if (p.contains("golden_dandelion")) {
            line(out, 8, 8, 8, 15, 0x7A8A3A);
            line(out, 7, 11, 5, 13, 0x7A8A3A);
            fillCircle(out, 8, 5, 4, 0xFFD84A);
            fillCircle(out, 5, 6, 2, 0xFFF0A0);
            fillCircle(out, 11, 6, 2, 0xE8B83A);
            fillCircle(out, 8, 5, 2, 0xB8862A);
            set(out, 6, 3, 0xFFFFFF);
            set(out, 11, 4, 0xFFFFFF);
            return out;
        }
        if (p.contains("torchflower")) {
            line(out, 8, 8, 8, 15, 0x4E8B3A);
            line(out, 7, 11, 5, 13, 0x4E8B3A);
            fillPoly(out, new int[] {6, 8, 5, 3, 8, 5, 11, 3, 10, 8, 8, 6}, 0xFF8A3A);
            fillPoly(out, new int[] {7, 7, 7, 4, 8, 6, 9, 4, 9, 7}, 0xFFE066);
            set(out, 8, 3, 0xFFF4B0);
            return out;
        }
        int stem = 0x4E8B3A;
        int petal = flowerColor(st.path);
        int center = petal == 0xF2D43C ? 0x9A5A2A : 0xF2D43C;
        boolean tall = st.path.contains("sunflower") || st.path.contains("rose_bush")
                || st.path.contains("peony") || st.path.contains("lilac");
        line(out, 8, 7, 8, 15, stem);
        line(out, 7, 10, 5, 12, stem);
        line(out, 9, 11, 11, 13, stem);
        if (tall) {
            line(out, 7, 9, 7, 14, darken(stem, 0.25f));
            fillCircle(out, 8, 5, 4, petal);
            fillCircle(out, 5, 8, 3, petal);
            fillCircle(out, 11, 8, 3, petal);
        } else {
            fillCircle(out, 8, 5, 3, petal);
            fillCircle(out, 5, 6, 2, lighten(petal, 0.16f));
            fillCircle(out, 11, 6, 2, darken(petal, 0.12f));
        }
        fillRect(out, 7, 4, 10, 7, center);
        set(out, 8, 5, lighten(center, 0.4f));
        if (st.path.contains("tulip")) {
            fillRect(out, 6, 2, 8, 6, petal);
            fillRect(out, 8, 1, 10, 6, petal);
            fillRect(out, 10, 2, 12, 6, darken(petal, 0.12f));
        } else if (st.path.contains("sunflower")) {
            fillCircle(out, 8, 4, 5, petal);
            fillCircle(out, 8, 4, 2, 0x6B3F22);
        }
        return out;
    }

    public static int[] drawPlant(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String p = st.path;
        if (p.contains("sugar_cane")) {
            int cane = 0x86B84A;
            for (int x : new int[] {4, 7, 10, 12}) {
                fillRect(out, x, 2 + (x % 3), x + 2, 15, cane);
                line(out, x, 3, x, 14, lighten(cane, 0.28f));
                for (int y = 4; y < 15; y += 4) {
                    line(out, x, y, x + 1, y, darken(cane, 0.3f));
                }
            }
            return out;
        }
        if (p.contains("glow_lichen")) {
            int lichen = 0x7AD8B0;
            for (int[] patch : new int[][] {{3, 4, 4}, {9, 6, 4}, {5, 10, 3}, {11, 11, 3}, {7, 2, 2}}) {
                fillCircle(out, patch[0], patch[1], patch[2], lichen);
                set(out, patch[0] - 1, patch[1] - 1, 0xD8FFE8);
            }
            line(out, 2, 8, 13, 8, darken(lichen, 0.25f));
            return out;
        }
        if (p.contains("leaf_litter")) {
            int[] colors = {0x8A5A3A, 0xB87A3A, 0x6E8A3A, 0xC9A04A};
            for (int i = 0; i < 12; i++) {
                int x = 2 + (i * 5) % 12;
                int y = 4 + (i * 7) % 10;
                fillPoly(out, new int[] {x, y, x + 3, y + 1, x + 1, y + 3}, colors[i % colors.length]);
            }
            return out;
        }
        if (p.contains("firefly_bush")) {
            int green = 0x4E8A3A;
            fillCircle(out, 8, 9, 5, green);
            fillCircle(out, 5, 10, 3, lighten(green, 0.25f));
            fillCircle(out, 11, 10, 3, darken(green, 0.2f));
            for (int[] glow : new int[][] {{4, 5}, {8, 4}, {12, 6}, {7, 8}, {10, 11}}) {
                fillCircle(out, glow[0], glow[1], 1, 0xFFE066);
                set(out, glow[0], glow[1], 0xFFFFFF);
            }
            return out;
        }
        if (p.contains("bush") && !p.contains("dead")) {
            int green = 0x4E8A3A;
            fillCircle(out, 8, 9, 5, green);
            fillCircle(out, 5, 10, 3, lighten(green, 0.25f));
            fillCircle(out, 11, 10, 3, darken(green, 0.2f));
            line(out, 8, 14, 8, 6, darken(green, 0.35f));
            return out;
        }
        if (p.contains("dripleaf")) {
            if (p.contains("stem")) {
                fillRect(out, 7, 1, 9, 15, 0x4E8A3A);
                for (int y = 3; y < 14; y += 4) {
                    line(out, 7, y, 5, y + 1, 0x6EB84A);
                    line(out, 9, y + 2, 11, y + 3, 0x6EB84A);
                }
                return out;
            }
            boolean small = p.contains("small");
            int green = small ? 0x5EB85A : 0x3F8A42;
            int size = small ? 4 : 6;
            fillPoly(out, new int[] {8 - size, 8, 8, 4, 8 + size, 8, 8 + size - 2, 12, 8, 14, 8 - size + 2, 12}, green);
            line(out, 8, 5, 8, 13, lighten(green, 0.35f));
            line(out, 3, 8, 13, 8, darken(green, 0.25f));
            fillRect(out, 7, 12, 9, 16, darken(green, 0.3f));
            set(out, 8, 7, 0xE8FFB0);
            return out;
        }
        if (p.contains("dead_bush")) {
            int twig = 0x7A5A3A;
            line(out, 8, 14, 8, 5, twig);
            line(out, 8, 10, 4, 6, twig);
            line(out, 8, 9, 12, 5, twig);
            line(out, 8, 7, 6, 3, twig);
            line(out, 8, 8, 10, 3, twig);
            line(out, 4, 6, 2, 5, twig);
            line(out, 12, 5, 14, 4, twig);
            return out;
        }
        boolean dry = p.contains("dry_grass");
        int green = dry ? 0xC8A85A : p.contains("fern") ? 0x3F7A32 : 0x5E9C3B;
        int light = lighten(green, 0.28f);
        int dark = darken(green, 0.3f);
        boolean tall = p.contains("tall") || p.contains("large_");
        int top = tall ? 1 : 5;
        for (int x = 2; x <= 13; x += 2) {
            int height = 4 + ((x * 5 + 3) % 5) + (tall ? 3 : 0);
            line(out, 8, 15, x, Math.max(top, 15 - height), (x % 4 == 0) ? light : green);
            if (x % 4 == 2) {
                line(out, 8, 15, x, Math.max(top, 15 - height + 1), dark);
            }
        }
        if (p.contains("petals")) {
            int petal = p.contains("pink") ? 0xF29BB6 : p.contains("torch") ? 0xFFA24A : 0xE8E2D0;
            fillRect(out, 3, 12, 5, 14, petal);
            fillRect(out, 7, 11, 9, 13, petal);
            fillRect(out, 11, 12, 13, 14, petal);
        }
        return out;
    }

    public static int[] drawCropBlock(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String p = st.path;
        if (p.contains("wheat")) {
            int gold = 0xD9B23C;
            int light = 0xF2D46A;
            for (int x : new int[] {3, 6, 9, 12}) {
                line(out, x, 15, x, 3 + (x % 3), 0x8A9A3A);
                for (int y = 3 + (x % 3); y < 10; y += 2) {
                    set(out, x - 1, y, gold);
                    set(out, x + 1, y, light);
                }
            }
            return out;
        }
        if (p.contains("carrots")) {
            for (int x : new int[] {4, 8, 12}) {
                line(out, x, 15, x, 5, 0x4E9A3A);
                line(out, x - 1, 10, x - 2, 8, 0x6EB84A);
                line(out, x + 1, 10, x + 2, 8, 0x6EB84A);
                fillPoly(out, new int[] {x - 1, 12, x + 1, 12, x, 15}, 0xE88A2E);
            }
            return out;
        }
        if (p.contains("potatoes")) {
            for (int x : new int[] {4, 8, 12}) {
                line(out, x, 14, x, 6, 0x4E9A3A);
                fillCircle(out, x, 13, 2, 0xB68A4A);
                set(out, x - 1, 12, 0xD9B06A);
            }
            return out;
        }
        if (p.contains("beetroots")) {
            for (int x : new int[] {4, 8, 12}) {
                line(out, x, 12, x, 5, 0x4E9A3A);
                fillCircle(out, x, 13, 2, 0xB83A4A);
                set(out, x, 14, 0x7A2030);
            }
            return out;
        }
        if (p.contains("cocoa")) {
            fillEllipse(out, 8, 8, 4, 6, 0xB86A2E);
            line(out, 8, 3, 8, 13, 0x6E3A1A);
            set(out, 6, 6, 0xE89A5A);
            return out;
        }
        if (p.contains("nether_wart")) {
            for (int x : new int[] {4, 8, 12}) {
                line(out, x, 15, x, 6, 0x5A2A2A);
                fillCircle(out, x, 8, 2, 0xA82A32);
                fillCircle(out, x, 12, 2, 0xC93B3B);
                set(out, x - 1, 7, 0xE86A6A);
                set(out, x - 1, 11, 0xF29A8A);
            }
            return out;
        }
        if (p.contains("pitcher_crop")) {
            line(out, 8, 15, 8, 5, 0x4E8A3A);
            fillPoly(out, new int[] {8, 7, 12, 5, 13, 9, 10, 12, 8, 11}, 0x6A9A4A);
            fillPoly(out, new int[] {8, 7, 4, 5, 3, 9, 6, 12, 8, 11}, 0x5A8A3A);
            fillCircle(out, 8, 4, 2, 0xA85AB8);
            set(out, 8, 4, 0xF2D46A);
            set(out, 10, 8, 0xD8F2A0);
            return out;
        }
        if (p.contains("torchflower_crop")) {
            for (int x : new int[] {4, 8, 12}) {
                line(out, x, 15, x, 8 + (x % 3), 0x3F7A32);
                line(out, x, 11, x - 2, 9, 0x5E9A42);
                line(out, x, 12, x + 2, 10, 0x5E9A42);
                fillCircle(out, x, 7 + (x % 3), 2, 0xFF8A3A);
                set(out, x, 6 + (x % 3), 0xFFE066);
            }
            return out;
        }
        if (p.contains("melon_stem") || p.contains("pumpkin_stem")) {
            boolean pumpkin = p.contains("pumpkin");
            boolean attached = p.contains("attached");
            if (attached) {
                fillCircle(out, 8, 10, 5, pumpkin ? 0xE88A2E : 0x5E9A3A);
                line(out, 8, 15, 8, 10, 0x3F7A32);
                line(out, 6, 8, 8, 10, 0x4E8A3A);
                set(out, 6, 8, 0xFFE066);
                set(out, 10, 11, 0xC86A1A);
                return out;
            }
            line(out, 8, 15, 8, 5, 0x4E8A3A);
            line(out, 8, 8, 4, 6, 0x5E9A42);
            line(out, 8, 9, 12, 7, 0x5E9A42);
            fillCircle(out, 8, 5, 2, 0xD8E86A);
            fillCircle(out, 11, 12, 2, pumpkin ? 0xE88A2E : 0x6E9A3A);
            set(out, 10, 11, 0xFFE066);
            return out;
        }
        if (p.contains("sweet_berry_bush")) {
            fillCircle(out, 8, 9, 5, 0x3F7A32);
            fillCircle(out, 5, 11, 3, 0x4E8A3A);
            fillCircle(out, 11, 11, 3, 0x2E6A2E);
            for (int[] dot : new int[][] {{5, 8}, {9, 7}, {11, 10}, {7, 12}}) {
                fillCircle(out, dot[0], dot[1], 1, 0xC93B3B);
                set(out, dot[0], dot[1] - 1, 0xF27A7A);
            }
            return out;
        }
        // 通用农作物芽。
        for (int x : new int[] {4, 8, 12}) {
            line(out, x, 15, x, 7 + (x % 3), 0x4E8A3A);
            line(out, x, 10, x - 2, 8, 0x6EB84A);
            line(out, x, 11, x + 2, 9, 0x6EB84A);
        }
        return out;
    }

    public static int[] drawMushroom(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String p = st.path;
        if (p.contains("shelf")) {
            int cap = 0xA86A4A;
            int light = lighten(cap, 0.3f);
            int dark = darken(cap, 0.35f);
            fillRect(out, 7, 4, 9, 15, 0xD8CCB8);
            fillPoly(out, new int[] {2, 8, 8, 5, 14, 8, 14, 10, 8, 9, 2, 11}, cap);
            fillPoly(out, new int[] {3, 11, 8, 9, 13, 11, 13, 13, 8, 12, 3, 14}, dark);
            line(out, 3, 8, 8, 6, light);
            line(out, 3, 11, 8, 9, lighten(dark, 0.3f));
            set(out, 6, 7, 0xE8DFC8);
            return out;
        }
        int cap = p.contains("crimson") ? 0xA83B5A : p.contains("warped") ? 0x3A9C94
                : p.contains("brown") ? 0x9A6A4A : 0xC93B32;
        int stem = 0xE8DFC8;
        fillRect(out, 6, 8, 10, 15, stem);
        line(out, 6, 9, 6, 14, 0xFFFFFF);
        line(out, 10, 9, 10, 14, 0xB8AE98);
        fillEllipse(out, 8, 6, 7, 4, cap);
        fillRect(out, 3, 5, 13, 8, cap);
        if (p.contains("warped")) {
            fillRect(out, 3, 5, 13, 6, 0x7AD8D0);
            fillRect(out, 5, 8, 6, 10, 0x7AD8D0);
            fillRect(out, 10, 8, 11, 10, 0x7AD8D0);
        } else if (!p.contains("brown") && !p.contains("crimson")) {
            for (int[] dot : new int[][] {{5, 4}, {9, 3}, {11, 6}, {6, 7}}) {
                fillCircle(out, dot[0], dot[1], 1, 0xF2EEE2);
            }
        } else if (p.contains("crimson")) {
            fillRect(out, 5, 4, 7, 5, 0xE88AA0);
            fillRect(out, 10, 5, 12, 6, 0xE88AA0);
        }
        return out;
    }

    public static int[] drawCactus(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int green = st.base;
        int light = lighten(green, 0.25f);
        int dark = darken(green, 0.35f);
        fillRect(out, 4, 2, 12, 15, green);
        fillRect(out, 2, 6, 5, 11, green);
        fillRect(out, 11, 4, 14, 10, green);
        line(out, 4, 2, 4, 14, light);
        line(out, 12, 2, 12, 14, dark);
        for (int y = 3; y < 15; y += 3) {
            set(out, 5, y, 0xE8F2B0);
            set(out, 11, y + 1, 0xE8F2B0);
            set(out, 2, y + 4, 0xE8F2B0);
            set(out, 13, y + 2, 0xE8F2B0);
        }
        fillCircle(out, 8, 2, 2, 0xF28AB0);
        set(out, 8, 2, 0xFFE066);
        return out;
    }

    public static int[] drawBamboo(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int green = st.base;
        int light = lighten(green, 0.28f);
        int dark = darken(green, 0.35f);
        for (int x : new int[] {4, 7, 10, 12}) {
            fillRect(out, x, 2 + (x % 3), x + 2, 15, green);
            line(out, x, 3, x, 14, light);
            line(out, x + 1, 3, x + 1, 14, dark);
            for (int y = 4; y < 15; y += 4) {
                line(out, x, y, x + 1, y, darken(green, 0.5f));
            }
        }
        line(out, 8, 10, 4, 7, green);
        line(out, 11, 8, 14, 6, green);
        return out;
    }

    public static int[] drawVine(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String p = st.path;
        boolean cave = p.contains("cave");
        boolean twisting = p.contains("twisting");
        boolean weeping = p.contains("weeping");
        boolean plant = p.contains("_plant");
        int green = cave ? 0x3A9A7A : twisting ? 0x2FA89A : weeping ? 0xA83A4A : 0x3F7A32;
        int light = lighten(green, 0.32f);
        int dark = darken(green, 0.32f);
        int top = plant ? 1 : 3;
        for (int x : new int[] {2, 5, 8, 11, 14}) {
            for (int y = top; y < 15; y++) {
                if ((x + y) % 4 != 0) {
                    set(out, x, y, (y % 3 == 0) ? light : green);
                }
            }
            for (int y = top + 2 + x % 2; y < 14; y += 5) {
                int side = y % 2 == 0 ? 1 : -1;
                fillPoly(out, new int[] {x, y - 2, x + side * 3, y, x, y + 2}, (x % 2 == 0) ? green : dark);
                set(out, x, y, light);
            }
        }
        if (cave && !plant) {
            for (int[] berry : new int[][] {{4, 6}, {10, 9}, {13, 4}, {6, 12}}) {
                fillCircle(out, berry[0], berry[1], 2, 0xFF9A3A);
                set(out, berry[0] - 1, berry[1] - 1, 0xFFE0A0);
            }
        }
        if (!plant) {
            fillRect(out, 7, 12, 9, 15, dark);
            set(out, 8, 14, light);
        }
        return out;
    }

    public static int[] drawLilyPad(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int green = 0x4E8A3A;
        fillEllipse(out, 8, 9, 6, 5, green);
        fillPoly(out, new int[] {8, 9, 14, 7, 15, 10}, 0);
        fillRect(out, 7, 8, 10, 10, green);
        line(out, 3, 8, 12, 5, lighten(green, 0.3f));
        line(out, 4, 12, 12, 12, darken(green, 0.3f));
        fillCircle(out, 9, 6, 2, 0xF2B8D0);
        set(out, 9, 6, 0xFFE066);
        return out;
    }

    public static int[] drawSeagrass(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean tall = st.path.contains("tall");
        int green = tall ? 0x2E8A7A : 0x3A9A8A;
        for (int x : new int[] {2, 5, 8, 11, 14}) {
            int top = tall ? 1 + (x % 2) : 4 + (x % 3);
            line(out, x, 15, x + (x % 3 - 1), top, (x % 2 == 0) ? green : lighten(green, 0.25f));
            if (tall) {
                line(out, x + 1, 14, x + 1, top + 2, darken(green, 0.25f));
            }
        }
        if (tall) {
            set(out, 8, 2, 0xE8F2A0);
            set(out, 7, 3, 0x8AD8B0);
        }
        return out;
    }

    public static int[] drawKelp(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean plant = st.path.contains("plant");
        int green = plant ? 0x3A7A4A : 0x4A8A3A;
        int top = plant ? 1 : 4;
        for (int y = top; y < 15; y++) {
            int x = 7 + (int) Math.round(Math.sin(y * (plant ? 0.7 : 0.9)) * 2.0);
            fillRect(out, x, y, x + 2, y + 2, (y % 3 == 0) ? lighten(green, 0.25f) : green);
            if (y % 4 == 0) {
                line(out, x, y, x - 2, y - 2, green);
                line(out, x + 2, y, x + 4, y - 2, green);
            }
        }
        if (plant) {
            fillRect(out, 6, 1, 9, 3, lighten(green, 0.3f));
            set(out, 7, 2, 0xE8F2C8);
        } else {
            fillRect(out, 6, 13, 10, 15, darken(green, 0.3f));
        }
        return out;
    }


    public static int[] drawRoots(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean nether = st.path.contains("nether_sprouts");
        boolean hanging = st.path.contains("hanging");
        boolean muddy = st.path.contains("muddy");
        int root = st.path.contains("crimson") || nether ? 0xA83A3A
                : st.path.contains("warped") ? 0x3A9A8A
                : hanging ? 0xB88A6A : muddy ? 0x5A3A2A : 0x7A5538;
        int light = lighten(root, 0.25f);
        for (int x : new int[] {3, 6, 9, 12}) {
            line(out, x, 1, x + (x % 3 - 1), 15, (x % 2 == 0) ? root : light);
            line(out, x + 1, 2, x + (x % 3), 13, darken(root, 0.3f));
        }
        if (st.path.contains("crimson") || nether) {
            set(out, 8, 4, 0xE86A6A);
            set(out, 7, 9, 0xE86A6A);
            if (nether) {
                fillCircle(out, 5, 3, 2, 0xD84A4A);
                fillCircle(out, 11, 5, 2, 0xE86A6A);
            }
        } else if (st.path.contains("warped")) {
            set(out, 8, 3, 0x8AE8D8);
            set(out, 10, 8, 0x8AE8D8);
        } else if (muddy) {
            fillRect(out, 2, 1, 14, 4, 0x4A7A32);
            set(out, 5, 2, 0x7AAA4A);
            set(out, 10, 2, 0x6A9A3A);
        } else if (hanging) {
            set(out, 4, 14, 0xE8C8A8);
            set(out, 11, 14, 0xE8C8A8);
            line(out, 8, 11, 8, 15, lighten(root, 0.35f));
        }
        return out;
    }


    public static int[] drawPotted(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        String plant = st.path.startsWith("potted_") ? st.path.substring(7) : st.path;
        int pot = 0xB86A4A;
        fillPoly(out, new int[] {4, 10, 12, 10, 10, 15, 6, 15}, pot);
        fillRect(out, 3, 9, 13, 11, lighten(pot, 0.25f));
        line(out, 5, 11, 6, 14, lighten(pot, 0.35f));
        int leaf = 0x4E9A3A;
        if (plant.contains("dead")) {
            int twig = 0x8A6A4A;
            line(out, 8, 10, 8, 4, twig);
            line(out, 8, 7, 5, 4, twig);
            line(out, 8, 6, 11, 3, twig);
            return out;
        }
        if (plant.contains("cactus")) {
            int green = 0x4E9A3A;
            fillRect(out, 6, 4, 10, 10, green);
            line(out, 6, 5, 6, 9, lighten(green, 0.3f));
            set(out, 8, 3, 0xF28AB0);
            return out;
        }
        if (plant.contains("bamboo")) {
            for (int x : new int[] {5, 8, 11}) {
                fillRect(out, x, 2 + (x % 3), x + 2, 10, 0x8AB84A);
                line(out, x, 4, x + 1, 4, 0x5A7A32);
            }
            return out;
        }
        if (plant.contains("mushroom") || plant.contains("fungus")) {
            int cap = plant.contains("crimson") ? 0xA83B5A : plant.contains("warped") ? 0x3A9C94
                    : plant.contains("brown") ? 0x9A6A4A : 0xC93B32;
            fillRect(out, 7, 7, 9, 10, 0xE8DFC8);
            fillEllipse(out, 8, 6, 5, 3, cap);
            fillRect(out, 4, 4, 12, 7, cap);
            if (plant.contains("warped")) {
                fillRect(out, 4, 5, 12, 6, 0x7AD8D0);
            } else if (plant.contains("red")) {
                set(out, 6, 5, 0xF2EEE2);
                set(out, 10, 4, 0xF2EEE2);
            }
            return out;
        }
        if (plant.contains("roots") || plant.contains("sprouts")) {
            int root = plant.contains("crimson") ? 0xA83A3A : plant.contains("warped") ? 0x3A9A8A : 0x8A6248;
            for (int x : new int[] {5, 7, 9, 11}) {
                line(out, x, 9, x + (x % 3 - 1), 3, root);
            }
            return out;
        }
        if (plant.contains("cactus_flower")) {
            leaf = 0x4E9A3A;
            fillRect(out, 7, 5, 9, 10, leaf);
            fillCircle(out, 8, 4, 3, 0xF28AB0);
            set(out, 8, 4, 0xFFE066);
            return out;
        }
        if (plant.contains("flowering") && plant.contains("azalea")) {
            fillCircle(out, 8, 6, 4, 0x4E8A3A);
            fillCircle(out, 5, 8, 2, 0x6EB84A);
            fillCircle(out, 11, 8, 2, 0x3A6A2E);
            fillCircle(out, 5, 4, 1, 0xF29BB6);
            fillCircle(out, 9, 3, 1, 0xF29BB6);
            fillCircle(out, 11, 6, 1, 0xF29BB6);
            return out;
        }
        if (plant.contains("tulip")) {
            int petal = flowerColor(plant);
            line(out, 8, 10, 8, 5, leaf);
            fillPoly(out, new int[] {5, 5, 6, 2, 8, 4, 10, 2, 11, 5, 10, 8, 6, 8}, petal);
            line(out, 8, 4, 8, 7, darken(petal, 0.25f));
            return out;
        }
        if (plant.contains("lily_of_the_valley")) {
            line(out, 8, 10, 8, 3, leaf);
            line(out, 8, 7, 5, 5, leaf);
            line(out, 8, 6, 11, 4, leaf);
            fillCircle(out, 5, 5, 2, 0xF2EEE2);
            fillCircle(out, 11, 4, 2, 0xF2EEE2);
            fillCircle(out, 8, 3, 2, 0xF2EEE2);
            set(out, 8, 3, 0xE8D86A);
            return out;
        }
        if (plant.contains("poppy")) {
            int petal = flowerColor(plant);
            line(out, 8, 10, 8, 5, leaf);
            fillCircle(out, 8, 4, 3, petal);
            fillCircle(out, 5, 6, 2, lighten(petal, 0.2f));
            fillCircle(out, 11, 6, 2, darken(petal, 0.2f));
            set(out, 8, 4, 0x2A1E14);
            return out;
        }
        if (plant.contains("sapling")) {
            int trunk = woodColorFor(plant);
            if (trunk < 0) trunk = 0x8A6A43;
            int[] leaves = leafPalette(plant);
            fillRect(out, 7, 8, 9, 12, trunk);
            fillCircle(out, 8, 5, 4, leaves[0]);
            fillCircle(out, 5, 7, 2, leaves[2]);
            fillCircle(out, 11, 7, 2, leaves[1]);
            set(out, 6, 4, lighten(leaves[2], 0.3f));
            return out;
        }
        if (plant.contains("fern")) {
            for (int i = 0; i < 5; i++) {
                int tx = 3 + i * 3;
                line(out, 8, 10, tx, 3 + (i % 2), i % 2 == 0 ? leaf : lighten(leaf, 0.25f));
            }
            return out;
        }
        if (plant.contains("azalea")) {
            fillCircle(out, 8, 6, 4, leaf);
            fillCircle(out, 5, 8, 2, lighten(leaf, 0.25f));
            fillCircle(out, 11, 8, 2, darken(leaf, 0.2f));
            return out;
        }
        if (plant.contains("flower") || plant.contains("dandelion") || plant.contains("poppy")
                || plant.contains("tulip") || plant.contains("orchid") || plant.contains("bluet")
                || plant.contains("daisy") || plant.contains("cornflower") || plant.contains("rose")
                || plant.contains("allium") || plant.contains("lily") || plant.contains("eyeblossom")
                || plant.contains("wildflower") || plant.contains("torchflower")) {
            int petal = plant.contains("wither") ? 0x4A4450 : flowerColor(plant);
            line(out, 8, 10, 8, 5, leaf);
            line(out, 8, 8, 6, 6, leaf);
            line(out, 8, 8, 10, 6, leaf);
            fillCircle(out, 8, 4, 3, petal);
            set(out, 8, 4, petal == 0xF2D43C ? 0x9A5A2A : 0xF2D43C);
            return out;
        }
        if (plant.contains("fern") || plant.contains("bush") || plant.contains("sapling")
                || plant.contains("azalea")) {
            fillCircle(out, 8, 6, 4, leaf);
            fillCircle(out, 5, 8, 2, lighten(leaf, 0.25f));
            fillCircle(out, 11, 8, 2, darken(leaf, 0.2f));
            set(out, 6, 4, lighten(leaf, 0.4f));
            return out;
        }
        fillRect(out, 7, 5, 9, 10, 0x6A4A2A);
        fillCircle(out, 8, 4, 4, leaf);
        fillCircle(out, 6, 3, 2, lighten(leaf, 0.25f));
        return out;
    }


    public static int[] drawCoral(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int color = coralColor(st.path);
        int dark = darken(color, 0.32f);
        int light = lighten(color, 0.3f);
        fillRect(out, 7, 10, 10, 15, dark);
        line(out, 8, 10, 5, 5, color);
        line(out, 9, 10, 11, 4, color);
        line(out, 8, 9, 8, 3, color);
        line(out, 5, 5, 3, 3, light);
        line(out, 5, 5, 6, 2, light);
        line(out, 11, 4, 13, 2, light);
        line(out, 11, 4, 10, 2, light);
        fillCircle(out, 8, 3, 2, light);
        fillCircle(out, 3, 3, 1, color);
        fillCircle(out, 13, 2, 1, color);
        set(out, 8, 3, 0xFFFFFF);
        return out;
    }

    public static int[] drawFan(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int color = coralColor(st.path);
        int dark = darken(color, 0.35f);
        for (int rib = 0; rib < 5; rib++) {
            int angle = 35 + rib * 27;
            double radians = Math.toRadians(angle);
            int tx = 8 + (int) Math.round(Math.cos(radians) * 8);
            int ty = 14 - (int) Math.round(Math.sin(radians) * 11);
            line(out, 8, 14, tx, ty, (rib % 2 == 0) ? color : lighten(color, 0.2f));
            line(out, 8, 13, tx, ty + 1, dark);
        }
        fillCircle(out, 8, 13, 2, dark);
        set(out, 8, 5, 0xFFFFFF);
        return out;
    }


}
