package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;

import java.util.Locale;

import static dev.modvoxel.client.world.SemanticTileCanvas.SIZE;
import static dev.modvoxel.client.world.SemanticTileMath.*;
import static dev.modvoxel.client.world.SemanticTilePalette.*;

/** 适用于作物、花卉、植物、树苗、蘑菇和灯笼的程序瓷砖画家。 */
final class SemanticFloraPainters {
    private SemanticFloraPainters() {
    }

    static void drawCrop(SemanticTileCanvas canvas, long seed, int stage) {
        canvas.fill(0, 0, 0, 0);
        float progress = Math.max(0.0f, Math.min(1.0f, stage / 3.0f));
        int height = 4 + Math.round(progress * 10);
        int[] stalkX = {2, 6, 10, 14};
        for (int index = 0; index < stalkX.length; index++) {
            int x = stalkX[index];
            int stalkHeight = height - (index & 1) * 2;
            for (int step = 0; step < stalkHeight; step++) {
                int y = SIZE - 1 - step;
                int color = (step + index) % 3 == 0 ? 0x3F7429 : (step % 2 == 0 ? 0x5E9C3B : 0x8BC85A);
                canvas.set(x, y, color);
                if (step > stalkHeight / 2 && ((step + index) & 1) == 0) {
                    int leafX = x + ((index & 1) == 0 ? -1 : 1);
                    if (leafX >= 0 && leafX < SIZE) {
                        canvas.set(leafX, y, 0x6FA84B);
                    }
                }
            }
            if (stage >= 2 && stalkHeight >= 5) {
                int grain = stage >= 3 ? 0xE0C35A : 0xC9B45A;
                canvas.set(x, SIZE - stalkHeight, grain);
                if (x > 0) {
                    canvas.set(x - 1, SIZE - stalkHeight + 1, grain);
                }
            }
        }
    }

    static void drawFlower(SemanticTileCanvas canvas, long seed, ResourceLocation id) {
        canvas.fill(0, 0, 0, 0);
        String path = id.path().toLowerCase(Locale.ROOT);
        int petal = flowerColor(path);
        int petalLight = mix(petal, 0xFFFFFF, 0.42f);
        int petalDark = shade(petal, 0.62f);
        for (int y = 7; y < SIZE; y++) {
            canvas.set(7, y, 0x4E8D3A);
            canvas.set(8, y, 0x3F7429);
        }
        int[][] leaves = {{5, 10}, {6, 10}, {9, 11}, {10, 11}, {5, 12}, {10, 12}};
        for (int[] leaf : leaves) {
            canvas.set(leaf[0], leaf[1], 0x6FA84B);
        }
        int[][] petals = {
                {7, 2}, {8, 2}, {6, 3}, {9, 3}, {5, 4}, {10, 4},
                {6, 5}, {7, 5}, {8, 5}, {9, 5}, {6, 4}, {9, 4},
                {7, 3}, {8, 3}, {7, 6}, {8, 6}
        };
        for (int i = 0; i < petals.length; i++) {
            int color = i % 3 == 0 ? petalLight : (i % 3 == 1 ? petal : petalDark);
            canvas.set(petals[i][0], petals[i][1], color);
        }
        canvas.set(7, 4, 0xF2D24A);
        canvas.set(8, 4, 0xD9B63A);
        if (path.contains("tall") || path.contains("rose") || path.contains("peony")
                || path.contains("lilac") || path.contains("sunflower")) {
            canvas.set(7, 1, petalLight);
            canvas.set(8, 1, petal);
            canvas.set(6, 2, petal);
            canvas.set(9, 2, petalDark);
        } else if ((seed & 3L) == 0L) {
            canvas.set(6, 2, petalLight);
        }
    }

    static int flowerColor(String path) {
        if (path.contains("poppy") || path.contains("rose") || path.contains("tulip") && path.contains("red")) {
            return 0xC9362E;
        }
        if (path.contains("dandelion") || path.contains("sunflower") || path.contains("yellow")) {
            return 0xF2D24A;
        }
        if (path.contains("cornflower") || path.contains("orchid") || path.contains("blue")) {
            return 0x4A78D8;
        }
        if (path.contains("allium") || path.contains("lilac") || path.contains("purple")) {
            return 0x9A6BE0;
        }
        if (path.contains("pink") || path.contains("peony") || path.contains("cherry")) {
            return 0xE58AA8;
        }
        if (path.contains("white") || path.contains("lily") || path.contains("daisy")) {
            return 0xEEF0EC;
        }
        if (path.contains("orange")) {
            return 0xE8862E;
        }
        Integer dye = dyeColorOrNull(path);
        return dye == null ? 0xD98A4A : dye;
    }

    static void drawPlant(SemanticTileCanvas canvas, long seed, ResourceLocation id) {
        canvas.fill(0, 0, 0, 0);
        String path = id.path().toLowerCase(Locale.ROOT);
        if (path.contains("lily_pad")) {
            int base = 0x3F8A4A;
            int light = 0x6FB85E;
            int dark = 0x2A5E33;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    float dx = (x - 7.5f) / 7.2f;
                    float dy = (y - 7.5f) / 7.2f;
                    if (dx * dx + dy * dy <= 1.0f && !(x > 10 && Math.abs(y - 7) <= 1)) {
                        int color = mix(base, noise01(seed, x, y) > 0.5f ? light : dark, 0.35f);
                        canvas.set(x, y, color);
                    }
                }
            }
            return;
        }
        if (path.contains("seagrass") || path.contains("kelp")) {
            int[] columns = {3, 6, 9, 12};
            for (int index = 0; index < columns.length; index++) {
                int x = columns[index];
                int height = 5 + (int) (hash(seed, index, 2) % 8);
                for (int step = 0; step < height; step++) {
                    int y = SIZE - 1 - step;
                    int color = (step + index) % 3 == 0 ? 0x2E6E5A : (step % 2 == 0 ? 0x3C8C6E : 0x6AB58A);
                    canvas.set(x, y, color);
                    if (path.contains("kelp") && step % 4 == 1) {
                        if (x > 0) {
                            canvas.set(x - 1, y, 0x5FA77A);
                        }
                        if (x + 1 < SIZE) {
                            canvas.set(x + 1, y, 0x2E6E5A);
                        }
                    }
                }
            }
            return;
        }
        int base = 0x4E8D3A;
        int light = 0x82C15A;
        int dark = 0x2F5F26;
        for (int index = 0; index < 9; index++) {
            int x = 1 + (int) (hash(seed, index, 0) % 14);
            int height = 4 + (int) (hash(seed, index, 1) % 10);
            int lean = (index & 1) == 0 ? 1 : -1;
            for (int step = 0; step < height; step++) {
                int px = Math.max(0, Math.min(SIZE - 1, x + (step / 4) * lean));
                int y = SIZE - 1 - step;
                int color = (step + index) % 4 == 0 ? light : (step % 2 == 0 ? base : dark);
                canvas.set(px, y, color);
                if (step > 2 && step % 3 == 0) {
                    int lx = Math.max(0, Math.min(SIZE - 1, px + lean));
                    canvas.set(lx, y, mix(base, light, 0.5f));
                }
            }
        }
    }

    static void drawSapling(SemanticTileCanvas canvas, long seed, ResourceLocation id) {
        canvas.fill(0, 0, 0, 0);
        int[] leaves = leafPalette(id);
        for (int y = 9; y < SIZE; y++) {
            canvas.set(7, y, 0x6E4B2E);
            canvas.set(8, y, 0x543620);
        }
        for (int y = 2; y < 11; y++) {
            int half = 4 - Math.abs(y - 6);
            for (int x = 7 - half; x <= 8 + half; x++) {
                if (((x * 3 + y * 5 + (int) (seed & 7)) & 7) == 0) {
                    continue;
                }
                canvas.set(x, y, (x + y) % 2 == 0 ? leaves[0] : (y < 5 ? leaves[2] : leaves[1]));
            }
        }
    }

    static void drawMushroom(SemanticTileCanvas canvas, long seed, ResourceLocation id) {
        canvas.fill(0, 0, 0, 0);
        String path = id.path().toLowerCase(Locale.ROOT);
        int cap = path.contains("blue") || path.contains("warped") ? 0x3A8C84
                : path.contains("red") || path.contains("crimson") ? 0xB8453E
                : path.contains("brown") ? 0x9A6B45 : 0x8C6D62;
        int capLight = mix(cap, 0xFFFFFF, 0.35f);
        int stem = 0xD8CBB5;
        for (int y = 9; y < SIZE; y++) {
            canvas.set(7, y, stem);
            canvas.set(8, y, shade(stem, 0.82f));
        }
        for (int y = 4; y <= 9; y++) {
            int half = Math.min(5, 2 + (y - 4));
            for (int x = 7 - half; x <= 8 + half; x++) {
                int color = (x + y) % 3 == 0 ? capLight : cap;
                if ((y == 4 || y == 5) && Math.abs(x - 7) > 2 && (x & 1) == 0) {
                    color = 0xF2E8D8;
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawCactus(SemanticTileCanvas canvas, long seed, ResourceLocation id) {
        int base = 0x4F8B3B;
        int light = 0x73B254;
        int dark = 0x2F5C28;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int rib = x % 4;
                int color = rib == 0 ? dark : rib == 2 ? light : base;
                float n = noise01(seed, x, y);
                color = mix(color, n > 0.5f ? light : dark, 0.2f + Math.abs(n - 0.5f) * 0.2f);
                if (x % 3 == 1 && y % 5 == (x & 1)) {
                    color = 0xE6E0B8;
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawBamboo(SemanticTileCanvas canvas, long seed) {
        int base = 0x7CA83E;
        int light = 0xA7CC58;
        int dark = 0x517429;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = mix(base, x < 8 ? light : dark, 0.25f);
                if (x % 5 == 2) {
                    color = light;
                }
                if (y % 5 == 0) {
                    color = dark;
                }
                if ((x == 3 || x == 12) && y % 7 == 3) {
                    color = 0xD8E08A;
                }
                canvas.set(x, y, color);
            }
        }
    }

    static void drawLantern(SemanticTileCanvas canvas, long seed) {
        canvas.fill(0, 0, 0, 0);
        for (int y = 1; y < SIZE - 1; y++) {
            for (int x = 2; x < SIZE - 2; x++) {
                boolean frame = x <= 3 || x >= SIZE - 4 || y <= 2 || y >= SIZE - 3;
                if (frame) {
                    canvas.set(x, y, (x + y) % 2 == 0 ? 0x4A4F58 : 0x2E3238);
                } else {
                    int glow = y < 7 ? 0xFFE28A : 0xF4B44A;
                    if (x == 6 && y == 6) {
                        glow = 0xFFF6C8;
                    }
                    canvas.set(x, y, glow);
                }
            }
        }
        canvas.set(7, 0, 0x4A4F58);
        canvas.set(8, 0, 0x2E3238);
        canvas.set(7, SIZE - 1, 0x2E3238);
        canvas.set(8, SIZE - 1, 0x2E3238);
    }

    static void drawBars(SemanticTileCanvas canvas, long seed) {
        canvas.fill(0, 0, 0, 0);
        int base = 0x5B5F66;
        int light = 0x8E949E;
        int dark = 0x33373D;
        for (int x : new int[] {2, 7, 12}) {
            for (int y = 0; y < SIZE; y++) {
                canvas.set(x, y, light);
                canvas.set(x - 1, y, base);
                canvas.set(x + 1, y, dark);
            }
        }
        for (int x = 0; x < SIZE; x++) {
            canvas.set(x, 2, light);
            canvas.set(x, 3, base);
            canvas.set(x, 12, base);
            canvas.set(x, 13, dark);
        }
    }
}
