package dev.modvoxel.client.ui.icon.block;

import dev.modvoxel.client.ui.icon.IconPaletteData;

import static dev.modvoxel.client.ui.icon.IconPixelOps.*;
import static dev.modvoxel.client.ui.icon.block.BlockTextures.*;
import static dev.modvoxel.client.ui.icon.block.BlockObjectTextures.*;
import static dev.modvoxel.client.ui.icon.block.BlockAux.*;

/** 结构方块轮廓：立方体、平板、楼梯、墙壁、栅栏、门、窗格和玻璃。 */
public final class BlockShapes {
    private BlockShapes() {
    }

    public static int[] drawCube(BlockStyle st) {
        int[] top = topTexture(st);
        int[] side = sideTexture(st);
        int[] left = side.clone();
        int[] right = side;
        if (st.path.contains("furnace") || st.path.contains("smoker")) {
            left = furnaceFront(st, side);
        }
        return renderCube(top, left, right);
    }

    public static int[] renderCube(int[] topTex, int[] leftTex, int[] rightTex) {
        int[] out = new int[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float px = x + 0.5f;
                float py = y + 0.5f;
                float dx = px - 8.0f;
                float dy = py - 4.0f;
                if (Math.abs(dx) / 7.0f + Math.abs(dy) / 4.0f <= 1.02f) {
                    float u = ((px - 1.0f) / 7.0f - (py - 4.0f) / 4.0f) * 0.5f;
                    float v = ((px - 1.0f) / 7.0f + (py - 4.0f) / 4.0f) * 0.5f;
                    out[y * SIZE + x] = shaded(sample(topTex, u, v), 1.14f);
                    continue;
                }
                if (x <= 8) {
                    float u = (px - 1.0f) / 7.0f;
                    float v = (py - 4.0f - 4.0f * u) / 8.0f;
                    if (u >= -0.02f && u <= 1.02f && v >= -0.02f && v <= 1.02f) {
                        out[y * SIZE + x] = shaded(sample(leftTex, u, v), 0.86f);
                        continue;
                    }
                }
                if (x >= 8) {
                    float u = (px - 8.0f) / 7.0f;
                    float v = (py - 8.0f + 4.0f * u) / 8.0f;
                    if (u >= -0.02f && u <= 1.02f && v >= -0.02f && v <= 1.02f) {
                        out[y * SIZE + x] = shaded(sample(rightTex, u, v), 0.64f);
                    }
                }
            }
        }
        darkenLine(out, 1, 4, 8, 8);
        darkenLine(out, 8, 8, 15, 4);
        darkenLine(out, 8, 8, 8, 15);
        lightenLine(out, 2, 4, 8, 1);
        lightenLine(out, 8, 1, 14, 4);
        return out;
    }

    public static int[] drawSlab(BlockStyle st) {
        int[] top = topTexture(st);
        int[] side = sideTexture(st);
        int[] out = new int[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float px = x + 0.5f;
                float py = y + 0.5f;
                float dx = px - 8.0f;
                float dy = py - 8.0f;
                if (Math.abs(dx) / 7.0f + Math.abs(dy) / 4.0f <= 1.02f) {
                    float u = ((px - 1.0f) / 7.0f - (py - 8.0f) / 4.0f) * 0.5f;
                    float v = ((px - 1.0f) / 7.0f + (py - 8.0f) / 4.0f) * 0.5f;
                    out[y * SIZE + x] = shaded(sample(top, u, v), 1.14f);
                    continue;
                }
                if (x <= 8) {
                    float u = (px - 1.0f) / 7.0f;
                    float v = (py - 8.0f - 4.0f * u) / 4.0f;
                    if (u >= -0.02f && u <= 1.02f && v >= -0.02f && v <= 1.02f) {
                        out[y * SIZE + x] = shaded(sample(side, u, v), 0.86f);
                        continue;
                    }
                }
                if (x >= 8) {
                    float u = (px - 8.0f) / 7.0f;
                    float v = (py - 12.0f + 4.0f * u) / 4.0f;
                    if (u >= -0.02f && u <= 1.02f && v >= -0.02f && v <= 1.02f) {
                        out[y * SIZE + x] = shaded(sample(side, u, v), 0.64f);
                    }
                }
            }
        }
        darkenLine(out, 1, 8, 8, 12);
        darkenLine(out, 8, 12, 15, 8);
        darkenLine(out, 8, 12, 8, 15);
        return out;
    }

    public static int[] drawStairs(BlockStyle st) {
        int[] top = topTexture(st);
        int[] side = sideTexture(st);
        int[] out = drawSlab(st);
        // 上部台阶方块位于底板左后半部分上方。
        renderSubCube(out, top, side, side, 6.0f, 4.0f, 6.0f, 4.0f);
        darkenLine(out, 0, 4, 6, 8);
        darkenLine(out, 6, 8, 12, 4);
        darkenLine(out, 6, 8, 6, 12);
        return out;
    }

    public static void renderSubCube(int[] out, int[] topTex, int[] leftTex, int[] rightTex,
            float cx, float cy, float halfW, float halfH) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float px = x + 0.5f;
                float py = y + 0.5f;
                float dx = px - cx;
                float dy = py - cy;
                if (Math.abs(dx) / halfW + Math.abs(dy) / halfH <= 1.02f) {
                    float u = ((px - (cx - halfW)) / (2.0f * halfW) - (py - cy) / (2.0f * halfH)) * 0.5f;
                    float v = ((px - (cx - halfW)) / (2.0f * halfW) + (py - cy) / (2.0f * halfH)) * 0.5f;
                    out[y * SIZE + x] = shaded(sample(topTex, u, v), 1.18f);
                    continue;
                }
                if (x <= (int) cx) {
                    float u = (px - (cx - halfW)) / (2.0f * halfW);
                    float v = (py - cy - halfH * u) / (2.0f * halfH);
                    if (u >= -0.02f && u <= 1.02f && v >= -0.02f && v <= 1.02f) {
                        out[y * SIZE + x] = shaded(sample(leftTex, u, v), 0.88f);
                        continue;
                    }
                }
                if (x >= (int) cx) {
                    float u = (px - cx) / (2.0f * halfW);
                    float v = (py - (cy + halfH) + halfH * u) / (2.0f * halfH);
                    if (u >= -0.02f && u <= 1.02f && v >= -0.02f && v <= 1.02f) {
                        out[y * SIZE + x] = shaded(sample(rightTex, u, v), 0.66f);
                    }
                }
            }
        }
    }

    public static int[] drawFence(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int wood = st.wood >= 0 ? st.wood : st.base;
        int light = lighten(wood, 0.28f);
        int dark = darken(wood, 0.38f);
        fillRect(out, 2, 4, 4, 14, wood);
        fillRect(out, 11, 4, 13, 14, wood);
        fillRect(out, 1, 6, 14, 8, wood);
        fillRect(out, 1, 10, 14, 12, wood);
        for (int y = 4; y <= 14; y++) {
            set(out, 2, y, light);
            set(out, 11, y, light);
            set(out, 4, y, dark);
            set(out, 13, y, dark);
        }
        for (int x = 1; x <= 14; x++) {
            set(out, x, 6, light);
            set(out, x, 10, light);
            set(out, x, 8, dark);
            set(out, x, 12, dark);
        }
        set(out, 2, 3, light);
        set(out, 3, 3, wood);
        set(out, 11, 3, light);
        set(out, 12, 3, wood);
        return out;
    }

    public static int[] drawFenceGate(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int wood = st.wood >= 0 ? st.wood : st.base;
        int light = lighten(wood, 0.3f);
        int dark = darken(wood, 0.4f);
        fillRect(out, 2, 2, 4, 15, wood);
        fillRect(out, 11, 2, 13, 15, wood);
        fillRect(out, 4, 5, 11, 7, wood);
        fillRect(out, 4, 10, 11, 12, wood);
        fillRect(out, 7, 4, 9, 13, dark);
        line(out, 4, 5, 11, 12, light);
        line(out, 11, 5, 4, 12, light);
        set(out, 2, 2, light);
        set(out, 11, 2, light);
        return out;
    }

    public static int[] drawWall(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int[] tex = sideTexture(st);
        fillTextureRect(out, tex, 1, 11, 14, 14, st.seed, 0.86f);
        fillTextureRect(out, tex, 2, 5, 5, 14, st.seed, 0.96f);
        fillTextureRect(out, tex, 10, 5, 13, 14, st.seed, 0.88f);
        fillTextureRect(out, tex, 5, 8, 10, 14, st.seed, 0.92f);
        fillTextureRect(out, tex, 2, 4, 5, 6, st.seed, 1.14f);
        fillTextureRect(out, tex, 10, 4, 13, 6, st.seed, 1.08f);
        fillTextureRect(out, tex, 5, 7, 10, 9, st.seed, 1.16f);
        for (int y = 5; y <= 14; y++) {
            shadePixel(out, 2, y, 1.16f);
            shadePixel(out, 4, y, 0.78f);
            shadePixel(out, 5, y, 0.82f);
            shadePixel(out, 10, y, 1.12f);
            shadePixel(out, 12, y, 0.76f);
            shadePixel(out, 13, y, 0.80f);
        }
        for (int x = 5; x <= 10; x++) {
            shadePixel(out, x, 7, 1.14f);
            shadePixel(out, x, 8, 0.78f);
            shadePixel(out, x, 13, 0.78f);
        }
        for (int x = 1; x <= 14; x++) {
            shadePixel(out, x, 13, 0.74f);
        }
        return out;
    }

    public static int[] drawDoor(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int wood = st.wood >= 0 ? st.wood : st.base;
        int light = lighten(wood, 0.28f);
        int dark = darken(wood, 0.42f);
        fillRect(out, 3, 1, 12, 15, wood);
        fillRect(out, 4, 2, 11, 4, light);
        fillRect(out, 4, 5, 11, 10, dark);
        fillRect(out, 5, 6, 10, 9, wood);
        fillRect(out, 5, 11, 10, 14, dark);
        fillRect(out, 6, 12, 9, 13, wood);
        line(out, 3, 1, 3, 14, light);
        line(out, 12, 1, 12, 14, dark);
        set(out, 10, 8, IconPaletteData.color("shared.gold"));
        set(out, 10, 9, IconPaletteData.color("block.BlockShapes.drawDoor.doorHandleGold"));
        if (st.path.contains("iron") || st.path.contains("copper")) {
            for (int y = 2; y < 14; y += 3) {
                line(out, 4, y, 11, y, dark);
            }
        }
        return out;
    }

    public static int[] drawTrapdoor(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int wood = st.wood >= 0 ? st.wood : st.base;
        int light = lighten(wood, 0.28f);
        int dark = darken(wood, 0.42f);
        fillRect(out, 1, 3, 14, 12, wood);
        strokeRect(out, 1, 3, 14, 12, dark);
        for (int i = 4; i <= 11; i += 3) {
            fillRect(out, i, 4, i + 1, 11, dark);
            fillRect(out, 4, i, 11, i + 1, dark);
        }
        line(out, 2, 4, 13, 4, light);
        fillRect(out, 12, 7, 14, 9, IconPaletteData.color("block.BlockShapes.drawTrapdoor.trapdoorHandleGold"));
        return out;
    }

    public static int[] drawPane(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = st.colored ? st.base : IconPaletteData.color("shared.drawpaneBaseColored");
        int frame = lighten(base, 0.4f);
        int dark = darken(base, 0.42f);
        fillRect(out, 2, 2, 13, 14, base);
        fillRect(out, 3, 3, 12, 13, lighten(base, 0.18f));
        strokeRect(out, 2, 2, 13, 14, dark);
        line(out, 4, 12, 11, 3, IconPaletteData.color("shared.white"));
        line(out, 5, 12, 11, 4, lighten(base, 0.55f));
        line(out, 8, 13, 12, 8, IconPaletteData.color("shared.white"));
        fillRect(out, 7, 1, 9, 15, dark);
        fillRect(out, 1, 7, 15, 9, dark);
        return out;
    }

    public static int[] drawBars(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        int base = st.base;
        int light = lighten(base, 0.35f);
        int dark = darken(base, 0.45f);
        for (int x : new int[] {3, 7, 11}) {
            fillRect(out, x, 1, x + 2, 15, base);
            line(out, x, 2, x, 14, light);
            line(out, x + 1, 2, x + 1, 14, dark);
        }
        fillRect(out, 1, 3, 15, 5, base);
        fillRect(out, 1, 11, 15, 13, base);
        line(out, 2, 3, 14, 3, light);
        line(out, 2, 11, 14, 11, light);
        line(out, 2, 5, 14, 5, dark);
        line(out, 2, 13, 14, 13, dark);
        return out;
    }


    public static int[] drawGlass(BlockStyle st) {
        int[] out = new int[SIZE * SIZE];
        boolean tinted = st.path.contains("tinted");
        int base = tinted ? IconPaletteData.color("shared.drawglassBaseTinted") : st.colored ? st.base : IconPaletteData.color("block.BlockShapes.drawGlass.baseColored");
        int light = lighten(base, 0.42f);
        int dark = darken(base, 0.38f);
        fillPoly(out, new int[] {8, 2, 14, 5, 8, 8, 2, 5}, light);
        fillPoly(out, new int[] {2, 5, 8, 8, 8, 14, 2, 11}, base);
        fillPoly(out, new int[] {8, 8, 14, 5, 14, 11, 8, 14}, dark);
        line(out, 8, 2, 14, 5, lighten(base, 0.55f));
        line(out, 14, 5, 14, 11, darken(base, 0.2f));
        line(out, 8, 14, 14, 11, darken(base, 0.2f));
        line(out, 2, 5, 8, 8, lighten(base, 0.55f));
        line(out, 2, 5, 2, 11, darken(base, 0.2f));
        line(out, 2, 11, 8, 14, darken(base, 0.2f));
        line(out, 8, 2, 8, 8, IconPaletteData.color("shared.white"));
        line(out, 8, 8, 8, 14, darken(base, 0.25f));
        line(out, 4, 8, 6, 12, tinted ? IconPaletteData.color("block.BlockShapes.drawGlass.tinted") : IconPaletteData.color("shared.white"));
        line(out, 10, 7, 12, 10, tinted ? IconPaletteData.color("block.BlockShapes.drawGlass.tinted2") : lighten(base, 0.7f));
        set(out, 6, 5, tinted ? IconPaletteData.color("block.BlockShapes.drawGlass.tinted3") : IconPaletteData.color("shared.white"));
        set(out, 4, 7, tinted ? IconPaletteData.color("shared.drawglassBaseTinted") : IconPaletteData.color("shared.white"));
        return out;
    }


}
