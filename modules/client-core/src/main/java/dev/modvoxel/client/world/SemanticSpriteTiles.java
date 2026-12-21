package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;

import java.util.Locale;
import java.util.Set;

import static dev.modvoxel.client.world.SemanticTileCanvas.SIZE;
import static dev.modvoxel.client.world.SemanticTileMath.*;
import static dev.modvoxel.client.world.SemanticTilePalette.*;

/** 程序裂缝叠加，实体和物品瓷砖精灵。 */
final class SemanticSpriteTiles {
    private SemanticSpriteTiles() {
    }

    static byte[] crackOverlay(int stage) {
        SemanticTileCanvas canvas = new SemanticTileCanvas();
        canvas.fill(0, 0, 0, 0);
        long seed = 0xC7A6C0DEL ^ (stage * 0x9E3779B97F4A7C15L);
        int branches = 2 + stage * 2;
        int dark = 0x14181D;
        for (int branch = 0; branch < branches; branch++) {
            int x = 1 + (int) (hash(seed, branch, 0) % 14);
            int y = 1 + (int) (hash(seed, branch, 1) % 14);
            int dx = (hash(seed, branch, 2) & 1L) == 0 ? 1 : -1;
            int dy = (hash(seed, branch, 3) & 1L) == 0 ? 1 : -1;
            int length = 3 + stage;
            int alpha = Math.min(235, 150 + stage * 24);
            for (int step = 0; step < length; step++) {
                int px = Math.max(0, Math.min(SIZE - 1, x + (step / 2) * dx));
                int py = Math.max(0, Math.min(SIZE - 1, y + (step - step / 2) * dy));
                canvas.set(px, py, dark, alpha);
                if ((step & 1) == 0) {
                    int sideX = Math.max(0, Math.min(SIZE - 1, px + dy));
                    int sideY = Math.max(0, Math.min(SIZE - 1, py - dx));
                    canvas.set(sideX, sideY, dark, Math.max(90, alpha - 70));
                }
            }
        }
        return canvas.pixels;
    }

    static byte[] entity(ResourceLocation typeId) {
        long seed = seedOf("entity/" + typeId);
        String path = typeId.path().toLowerCase(Locale.ROOT);
        Set<String> tokens = tokens(path);
        SemanticTileCanvas canvas = new SemanticTileCanvas();
        if (tokens.contains("frostbite") || path.contains("frost")) {
            // 冰蓝色的人形皮肤，带有较深的盔甲带和白色的冰亮点。
            int ice = 0x7FC4E8;
            int light = 0xC4EEFF;
            int dark = 0x3F7FAE;
            int white = 0xF2FBFF;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    float n = noise01(seed, x, y);
                    int color = mix(ice, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.55f);
                    if (y == 3 || y == 4 || y == 10 || y == 11) {
                        color = mix(color, dark, 0.65f);
                    }
                    if (y >= 5 && y <= 8 && x >= 5 && x <= 10) {
                        color = x == 5 || x == 10 ? white : (y == 6 ? 0x1E3A52 : color);
                    }
                    canvas.set(x, y, color);
                }
            }
            // 冰水晶皇冠/尖刺。
            canvas.set(3, 1, white);
            canvas.set(4, 1, light);
            canvas.set(11, 1, white);
            canvas.set(12, 1, light);
            canvas.set(7, 0, white);
            canvas.set(8, 0, light);
        } else if (tokens.contains("ball") || tokens.contains("projectile") || tokens.contains("arrow")
                || path.contains("ice_ball") || path.contains("snowball")) {
            int pale = 0xB8F0FF;
            int light = 0xF2FEFF;
            int mid = 0x86D8EE;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    float dx = (x - 7.5f) / 7.5f;
                    float dy = (y - 7.5f) / 7.5f;
                    float dist = dx * dx + dy * dy;
                    if (dist > 1.0f) {
                        canvas.set(x, y, mid);
                    } else if (dist > 0.72f) {
                        canvas.set(x, y, mix(mid, pale, 0.5f));
                    } else if (x < 7 && y < 7) {
                        canvas.set(x, y, light);
                    } else {
                        canvas.set(x, y, pale);
                    }
                }
            }
        } else if (tokens.contains("cube") || path.contains("drift")) {
            int base = 0x8FA6B8;
            int light = 0xC9D8E4;
            int dark = 0x5E758A;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    float n = noise01(seed, x, y);
                    int color = mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.6f);
                    if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                        color = dark;
                    }
                    if ((x == 4 || x == 11) && (y == 5 || y == 10)) {
                        color = 0x26323C;
                    }
                    if (y == 8 && x >= 6 && x <= 9) {
                        color = 0x3A4A57;
                    }
                    canvas.set(x, y, color);
                }
            }
        } else {
            long hash = seedOf("entity/" + typeId);
            float hue = ((hash >>> 48) & 0xFFFF) / 65536.0f;
            int base = hsvToRgb(hue, 0.55f, 0.75f);
            int light = mix(base, 0xFFFFFF, 0.35f);
            int dark = shade(base, 0.58f);
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    float n = noise01(hash, x, y);
                    int color = mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.65f);
                    if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) {
                        color = dark;
                    }
                    if (y % 5 == 0) {
                        color = mix(color, light, 0.3f);
                    }
                    canvas.set(x, y, color);
                }
            }
        }
        return canvas.pixels;
    }

    static byte[] item(ResourceLocation itemId, ResourceLocation placeableBlock, byte[] blockTile) {
        if (blockTile != null) {
            return blockTile.clone();
        }
        long seed = seedOf("item/" + itemId);
        String path = itemId.path().toLowerCase(Locale.ROOT);
        Set<String> tokens = tokens(path);
        SemanticTileCanvas canvas = new SemanticTileCanvas();
        canvas.fill(0, 0, 0, 0);
        if (tokens.contains("pickaxe") || tokens.contains("axe") || tokens.contains("shovel")
                || tokens.contains("hoe") || tokens.contains("sword") || tokens.contains("tool")) {
            int handle = 0x7A5530;
            int handleLight = 0xA97C4B;
            for (int step = 0; step < 11; step++) {
                int x = 3 + step;
                int y = 12 - step;
                if (x < SIZE && y >= 0) {
                    canvas.set(x, y, (step & 1) == 0 ? handle : handleLight);
                    if (y + 1 < SIZE) {
                        canvas.set(x, y + 1, shade(handle, 0.8f));
                    }
                }
            }
            int head = tokens.contains("pickaxe") || tokens.contains("sword") ? 0xB9C0C8 : 0x8F969E;
            int headLight = 0xE4E9EE;
            if (tokens.contains("pickaxe")) {
                for (int x = 5; x <= 12; x++) {
                    canvas.set(x, 3, head);
                    canvas.set(x, 4, x % 2 == 0 ? headLight : head);
                }
                canvas.set(4, 4, head);
                canvas.set(13, 4, head);
            } else if (tokens.contains("sword")) {
                for (int i = 0; i < 8; i++) {
                    canvas.set(7 + i, 7 - i, headLight);
                    canvas.set(8 + i, 7 - i, head);
                }
                canvas.set(6, 8, head);
                canvas.set(9, 5, head);
            } else if (tokens.contains("axe")) {
                for (int y = 2; y <= 7; y++) {
                    for (int x = 9; x <= 13; x++) {
                        if ((x == 9 && (y == 2 || y == 7))) {
                            continue;
                        }
                        canvas.set(x, y, (x + y) % 2 == 0 ? headLight : head);
                    }
                }
            } else {
                for (int x = 8; x <= 13; x++) {
                    canvas.set(x, 3, headLight);
                    canvas.set(x, 4, head);
                }
            }
        } else if (tokens.contains("disc") || tokens.contains("record")) {
            int disc = 0x23252B;
            int rim = 0x4A4E58;
            int label = hsvToRgb(((hash(seed, 1, 2) & 0xFFFF) / 65536.0f), 0.6f, 0.85f);
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    float dx = (x - 7.5f) / 6.8f;
                    float dy = (y - 7.5f) / 6.8f;
                    float dist = dx * dx + dy * dy;
                    if (dist <= 1.0f) {
                        int color = dist > 0.82f ? rim : disc;
                        if (dist < 0.36f) {
                            color = label;
                        } else if (dist < 0.45f) {
                            color = 0xE8E8F0;
                        }
                        canvas.set(x, y, color);
                    }
                }
            }
        } else if (tokens.contains("egg") || tokens.contains("spawn")) {
            int base = hsvToRgb(((hash(seed, 1, 1) & 0xFFFF) / 65536.0f), 0.55f, 0.8f);
            int spot = shade(base, 0.55f);
            int light = mix(base, 0xFFFFFF, 0.35f);
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    float dx = (x - 7.5f) / 5.4f;
                    float dy = (y - 7.5f) / 6.8f;
                    float dist = dx * dx + dy * dy;
                    if (dist <= 1.0f) {
                        int color = x < 6 ? light : base;
                        if (((x * 3 + y * 5 + (int) (seed & 7)) % 9) == 0) {
                            color = spot;
                        }
                        canvas.set(x, y, color);
                    }
                }
            }
        } else if (tokens.contains("ball") || tokens.contains("pearl")) {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    float dx = (x - 7.5f) / 6.0f;
                    float dy = (y - 7.5f) / 6.0f;
                    float dist = dx * dx + dy * dy;
                    if (dist <= 1.0f) {
                        canvas.set(x, y, x < 7 && y < 7 ? 0xF2FEFF : (dist > 0.7f ? 0x86D8EE : 0xB8F0FF));
                    }
                }
            }
        } else if (tokens.contains("flesh") || tokens.contains("meat") || tokens.contains("rotten")) {
            int base = 0x9A4A45;
            int light = 0xC77468;
            int dark = 0x5F2A2A;
            for (int y = 3; y < 13; y++) {
                for (int x = 3; x < 13; x++) {
                    float n = noise01(seed, x, y);
                    if (n > 0.18f) {
                        canvas.set(x, y, mix(base, n > 0.5f ? light : dark, Math.abs(n - 0.5f) * 0.9f));
                    }
                }
            }
        } else if (tokens.contains("stick") || tokens.contains("rod") || tokens.contains("bone")) {
            int wood = tokens.contains("bone") ? 0xE6E0D0 : 0x8A6239;
            for (int step = 0; step < 12; step++) {
                int x = 3 + step;
                int y = 12 - step;
                canvas.set(x, y, (step & 1) == 0 ? wood : shade(wood, 0.75f));
                canvas.set(x, y + 1, shade(wood, 0.65f));
            }
        } else if (tokens.contains("ingot") || tokens.contains("nugget")) {
            int metal = metalColor(itemId, seed);
            int light = mix(metal, 0xFFFFFF, 0.45f);
            int dark = shade(metal, 0.55f);
            for (int y = 6; y <= 11; y++) {
                for (int x = 4; x <= 12; x++) {
                    if ((x == 4 || x == 12) && (y == 6 || y == 11)) {
                        continue;
                    }
                    int color = (y == 7) ? light : (y >= 10 ? dark : metal);
                    canvas.set(x, y, color);
                }
            }
        } else {
            // 通用原始物品图标：具有确定性颜色的多面钻石。
            float hue = ((seed >>> 48) & 0xFFFF) / 65536.0f;
            int base = hsvToRgb(hue, 0.55f, 0.8f);
            int light = mix(base, 0xFFFFFF, 0.4f);
            int dark = shade(base, 0.55f);
            for (int y = 2; y < 14; y++) {
                int half = 6 - Math.abs(y - 7);
                for (int x = 8 - half; x <= 7 + half; x++) {
                    int color = x < 8 ? light : (y > 8 ? dark : base);
                    if (x == 8 - half || x == 7 + half) {
                        color = dark;
                    }
                    canvas.set(x, y, color);
                }
            }
        }
        return canvas.pixels;
    }

    // ------------------------------------------------------------------ 颜色和噪声实用程序

}
