package dev.modvoxel.client.ui.icon;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** 程序图标的共享像素、调色板和图集图元。 */
public final class IconPixelOps {

    public static final Map<ProceduralAtlas, Map<ResourceLocation, int[]>> TILE_CACHE = new WeakHashMap<>();

    private IconPixelOps() {
    }

    public static void clearTileCache() {
        synchronized (TILE_CACHE) {
            TILE_CACHE.clear();
        }
    }

    public static final int SIZE = 16;

    public static int toolMaterial(String path, int[] raw) {
        if (path.contains("wooden") || path.contains("wood")) return 0x9C7A4B;
        if (path.contains("stone")) return 0x8A8F96;
        if (path.contains("iron")) return 0xD7DCE2;
        if (path.contains("golden") || path.contains("gold")) return 0xF2C94C;
        if (path.contains("diamond")) return 0x4FE3E0;
        if (path.contains("copper")) return 0xD07A4A;
        if (path.contains("netherite")) return 0x4A3F4F;
        if (path.contains("chainmail") || path.contains("chain")) return 0xA9B0B8;
        if (path.contains("leather")) return 0xA56A3E;
        if (path.contains("emerald")) return 0x35C46A;
        if (path.contains("lapis_")) return 0x2C4FA8;
        if (path.contains("redstone")) return 0xC93B3B;
        if (path.contains("quartz")) return 0xECE7DD;
        if (path.contains("amethyst")) return 0x9A6BE0;
        if (raw != null) return average(raw, 0xC8CED6);
        return 0xC8CED6;
    }

    public static int colorForName(String path) {
        if (path.contains("light_blue")) return 0x4FB4E8;
        if (path.contains("light_gray") || path.contains("silver")) return 0xA9B0B8;
        if (path.contains("white")) return 0xE9ECEF;
        if (path.contains("orange")) return 0xF08A24;
        if (path.contains("magenta")) return 0xC74BD6;
        if (path.contains("yellow")) return 0xF2D43C;
        if (path.contains("lime")) return 0x7CCB3E;
        if (path.contains("pink")) return 0xF29BB6;
        if (path.contains("gray") || path.contains("grey")) return 0x6E737B;
        if (path.contains("cyan")) return 0x2FB9C9;
        if (path.contains("purple")) return 0x8B4BC9;
        if (path.contains("blue")) return 0x3A5BD0;
        if (path.contains("brown")) return 0x8B5A32;
        if (path.contains("green")) return 0x4C9A3F;
        if (path.contains("red")) return 0xC93B3B;
        if (path.contains("black")) return 0x2A2A2E;
        return -1;
    }

    public static int flowerColor(String path) {
        if (path.contains("wither_rose")) return 0x4A4450;
        if (path.contains("cactus_flower")) return 0xF28AB0;
        if (path.contains("chorus_flower")) return 0xB88AE8;
        if (path.contains("closed_eyeblossom")) return 0xB8B0C8;
        if (path.contains("open_eyeblossom")) return 0xE8E2F2;
        if (path.contains("wildflower")) return 0xF29BB6;
        if (path.contains("golden_dandelion")) return 0xFFD84A;
        if (path.contains("torchflower")) return 0xFF8A3A;
        if (path.contains("poppy") || path.contains("rose") || path.contains("tulip") && !path.contains("white")
                && !path.contains("orange") && !path.contains("pink")) return 0xD83B3B;
        if (path.contains("dandelion") || path.contains("sunflower") || path.contains("torchflower")) return 0xF2D43C;
        if (path.contains("azure")) return 0xE8F2FF;
        if (path.contains("blue_orchid")) return 0x5AB8E8;
        if (path.contains("cornflower")) return 0x3A6AD8;
        if (path.contains("orchid")) return 0x4A8AE8;
        if (path.contains("blue")) return 0x4A8AE8;
        if (path.contains("allium") || path.contains("lilac") || path.contains("purple")) return 0xA86AE8;
        if (path.contains("peony") || path.contains("pink") || path.contains("petals")) return 0xF29BB6;
        if (path.contains("tulip") && path.contains("orange")) return 0xF29A3A;
        if (path.contains("tulip") && path.contains("white")) return 0xF2EEE2;
        if (path.contains("tulip") && path.contains("pink")) return 0xF29BB6;
        if (path.contains("lily")) return 0xF2EEE2;
        if (path.contains("spore")) return 0xF28AB8;
        return 0xF2C94C;
    }

    public static int woodColorFor(String path) {
        if (path.contains("dark_oak")) return 0x4A3320;
        if (path.contains("spruce")) return 0x6B4F32;
        if (path.contains("birch")) return 0xD7C9A3;
        if (path.contains("jungle")) return 0x9A7A4A;
        if (path.contains("acacia")) return 0xB56A3A;
        if (path.contains("mangrove")) return 0x7A463A;
        if (path.contains("cherry")) return 0xC98A8E;
        if (path.contains("pale_oak")) return 0xB8B0A0;
        if (path.contains("poplar")) return 0x9CA85A;
        if (path.contains("crimson")) return 0x7A3B55;
        if (path.contains("warped")) return 0x3A8C84;
        if (path.contains("bamboo")) return 0xB6C46A;
        if (path.contains("timber")) return 0x8A6A40;
        if (path.contains("oak")) return 0x9C7A4B;
        return -1;
    }

    public static boolean isLogPath(String path) {
        return path.contains("log") || path.contains("wood") || path.contains("hyphae")
                || path.contains("stem") && !path.contains("system");
    }

    public static boolean isLeavesPath(String path) {
        return path.contains("leaves") || path.contains("leaf") || path.contains("foliage");
    }

    public static int[] leafPalette(String path) {
        if (path.contains("cherry")) return new int[] {0xD98FA4, 0xA95D76, 0xF3BDC9};
        if (path.contains("pale_oak")) return new int[] {0x8C9A80, 0x5E6C56, 0xB8C2A6};
        if (path.contains("birch")) return new int[] {0x6B9C49, 0x477233, 0x9AC868};
        if (path.contains("spruce")) return new int[] {0x3F6B45, 0x274A31, 0x5C8C5E};
        if (path.contains("acacia")) return new int[] {0x6E8F3D, 0x4A662A, 0x98B45A};
        if (path.contains("crimson")) return new int[] {0x8A3B5A, 0x5F2239, 0xB85C7E};
        if (path.contains("warped")) return new int[] {0x3C8C84, 0x28605B, 0x62B8AD};
        if (path.contains("poplar")) return new int[] {0x7BA34A, 0x567A32, 0xA8C86A};
        if (path.contains("dark_oak")) return new int[] {0x3A5F2E, 0x24401F, 0x5A8A42};
        if (path.contains("jungle")) return new int[] {0x4C8F35, 0x326A24, 0x78B852};
        return new int[] {0x4C8A3A, 0x326A28, 0x78B852};
    }

    public static int copperColor(String path) {
        int base;
        if (path.contains("oxidized") || path.contains("oxidised")) base = 0x4E9C82;
        else if (path.contains("weathered")) base = 0x6E9C7E;
        else if (path.contains("exposed")) base = 0xA9704F;
        else base = 0xC57A45;
        return path.contains("waxed") ? mix(base, 0xFFF0D0, 0.16f) : base;
    }

    public static int oreColor(String path) {
        if (path.contains("diamond")) return 0x4FE3E0;
        if (path.contains("emerald")) return 0x35C46A;
        if (path.contains("gold")) return 0xF2C94C;
        if (path.contains("iron")) return 0xD8C8B0;
        if (path.contains("copper")) return 0xD07A4A;
        if (path.contains("redstone")) return 0xC93B3B;
        if (path.contains("lapis_")) return 0x2C4FA8;
        if (path.contains("coal")) return 0x242428;
        if (path.contains("quartz")) return 0xECE7DD;
        if (path.contains("amethyst")) return 0x9A6BE0;
        if (path.contains("sulfur")) return 0xE6D32E;
        if (path.contains("netherite")) return 0x4A3F4F;
        return 0xC8B8A0;
    }

    public static boolean isMineralBlock(String path) {
        return path.contains("diamond_block") || path.contains("emerald_block") || path.contains("gold_block")
                || path.contains("iron_block") || path.contains("lapis_block") || path.contains("redstone_block")
                || path.contains("coal_block") || path.contains("netherite_block") || path.contains("quartz_block")
                || path.contains("amethyst_block") || path.contains("sulfur_block") || path.contains("steel_block")
                || path.contains("copper_block") && !path.contains("grate") && !path.contains("bulb");
    }

    public static boolean isWoolPath(String path) {
        return path.contains("wool") || path.contains("carpet");
    }

    public static int discColor(String path) {
        int hue = Math.floorMod(path.hashCode() * 0x9E3779B9, 360);
        return hsl(hue / 360.0f, 0.68f, 0.56f);
    }

    public static int eggColor(String path) {
        if (path.equals("blue_egg")) return 0x5AA8D8;
        if (path.equals("brown_egg")) return 0x9A6A3A;
        if (path.equals("egg")) return 0xF2EEE2;
        if (path.contains("dragon")) return 0x3A2A4A;
        if (path.contains("turtle")) return 0x4E9A6A;
        if (path.contains("sniffer")) return 0xD86A4A;
        if (path.contains("frost")) return 0x8AD8E8;
        if (path.contains("drift")) return 0xB8C8D8;
        if (path.contains("sulfur")) return 0xE6D32E;
        if (path.contains("copper")) return 0xD07A4A;
        if (path.contains("iron")) return 0xC8CED6;
        if (path.contains("diamond")) return 0x4FE3E0;
        if (path.contains("spawn")) {
            int hue = Math.floorMod(path.hashCode() * 0x85EBCA6B, 360);
            return hsl(hue / 360.0f, 0.62f, 0.56f);
        }
        return 0xD8C8A0;
    }

    public static int sample(int[] tex, float u, float v) {
        int tx = Math.max(0, Math.min(15, (int) (u * 16.0f)));
        int ty = Math.max(0, Math.min(15, (int) (v * 16.0f)));
        int color = tex[ty * SIZE + tx];
        return (color >>> 24) == 0 ? 0xC8C8C8 : color & 0xFFFFFF;
    }

    public static int shaded(int rgb, float factor) {
        int r = Math.min(255, Math.max(0, Math.round(((rgb >>> 16) & 0xFF) * factor)));
        int g = Math.min(255, Math.max(0, Math.round(((rgb >>> 8) & 0xFF) * factor)));
        int b = Math.min(255, Math.max(0, Math.round((rgb & 0xFF) * factor)));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int[] tile(ProceduralAtlas atlas, ResourceLocation spriteId) {
        if (atlas == null || spriteId == null) {
            return null;
        }
        Map<ResourceLocation, int[]> perAtlas;
        synchronized (TILE_CACHE) {
            perAtlas = TILE_CACHE.computeIfAbsent(atlas, ignored -> new ConcurrentHashMap<>());
        }
        int[] cached = perAtlas.get(spriteId);
        if (cached != null) {
            return cached;
        }
        AtlasSprite sprite = atlas.findSprite(spriteId).orElse(null);
        if (sprite == null) {
            return null;
        }
        byte[] data = atlas.textureData().pixelsUnsafe();
        int atlasW = atlas.width();
        int atlasH = atlas.height();
        int sx0 = Math.round(sprite.u0() * atlasW);
        int sy0 = Math.round(sprite.v0() * atlasH);
        int sw = Math.max(1, Math.round((sprite.u1() - sprite.u0()) * atlasW));
        int sh = Math.max(1, Math.round((sprite.v1() - sprite.v0()) * atlasH));
        int[] tile = new int[SIZE * SIZE];
        int opaque = 0;
        for (int y = 0; y < SIZE; y++) {
            int py = sy0 + Math.min(sh - 1, y * sh / SIZE);
            for (int x = 0; x < SIZE; x++) {
                int px = sx0 + Math.min(sw - 1, x * sw / SIZE);
                int index = (py * atlasW + px) * 4;
                int a = data[index + 3] & 0xFF;
                if (a > 0) {
                    opaque++;
                    int r = data[index] & 0xFF;
                    int g = data[index + 1] & 0xFF;
                    int b = data[index + 2] & 0xFF;
                    tile[y * SIZE + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
                }
            }
        }
        if (opaque == 0) {
            return null;
        }
        perAtlas.put(spriteId, tile);
        return tile;
    }

    public static void fillTextureRect(int[] out, int[] tex, int x0, int y0, int x1, int y1,
            long seed, float factor) {
        int minX = Math.max(0, x0);
        int maxX = Math.min(SIZE, x1);
        int minY = Math.max(0, y0);
        int maxY = Math.min(SIZE, y1);
        for (int y = minY; y < maxY; y++) {
            for (int x = minX; x < maxX; x++) {
                int source = tex[y * SIZE + x] & 0xFFFFFF;
                float variation = (noise(seed, x, y) - 0.5f) * 0.14f;
                out[y * SIZE + x] = shaded(source, factor + variation);
            }
        }
    }

    public static void shadePixel(int[] out, int x, int y, float factor) {
        if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) {
            return;
        }
        int index = y * SIZE + x;
        if ((out[index] >>> 24) == 0) {
            return;
        }
        out[index] = shaded(out[index] & 0xFFFFFF, factor);
    }

    public static void drawCracks(int[] out, long seed) {
        for (int crack = 0; crack < 6; crack++) {
            int x = 3 + (int) ((seed >>> (crack * 5 + 1)) & 7);
            int y = 2 + (int) ((seed >>> (crack * 5 + 4)) & 5);
            for (int step = 0; step < 10; step++) {
                shadePixel(out, x, y, 0.34f);
                shadePixel(out, x + 1, y, 0.52f);
                shadePixel(out, x, y + 1, 0.58f);
                boolean horizontal = ((seed >>> ((step + crack) & 15)) & 1L) == 0L;
                boolean forward = ((seed >>> ((step * 2 + crack) & 15)) & 1L) == 0L;
                if (horizontal) {
                    x += forward ? 1 : -1;
                } else {
                    y += forward ? 1 : -1;
                }
                if (x < 1 || x > 14 || y < 1 || y > 14) {
                    break;
                }
            }
        }
    }

    public static void set(int[] out, int x, int y, int rgb) {
        if (x >= 0 && x < SIZE && y >= 0 && y < SIZE) {
            out[y * SIZE + x] = rgb == 0 ? 0 : (0xFF000000 | (rgb & 0xFFFFFF));
        }
    }

    public static void fillRect(int[] out, int x0, int y0, int x1, int y1, int rgb) {
        int minX = Math.max(0, Math.min(x0, x1));
        int maxX = Math.min(SIZE, Math.max(x0, x1));
        int minY = Math.max(0, Math.min(y0, y1));
        int maxY = Math.min(SIZE, Math.max(y0, y1));
        if (rgb == 0) {
            for (int y = minY; y < maxY; y++) {
                for (int x = minX; x < maxX; x++) {
                    out[y * SIZE + x] = 0;
                }
            }
            return;
        }
        int color = 0xFF000000 | (rgb & 0xFFFFFF);
        for (int y = minY; y < maxY; y++) {
            for (int x = minX; x < maxX; x++) {
                out[y * SIZE + x] = color;
            }
        }
    }

    public static void line(int[] out, int x0, int y0, int x1, int y1, int rgb) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int error = dx + dy;
        while (true) {
            set(out, x0, y0, rgb);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * error;
            if (e2 >= dy) { error += dy; x0 += sx; }
            if (e2 <= dx) { error += dx; y0 += sy; }
        }
    }

    public static void fillCircle(int[] out, int cx, int cy, int radius, int rgb) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = x - cx + 0.5f;
                float dy = y - cy + 0.5f;
                if (dx * dx + dy * dy <= radius * radius) {
                    set(out, x, y, rgb);
                }
            }
        }
    }

    public static void fillEllipse(int[] out, int cx, int cy, int rx, int ry, int rgb) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = (x - cx + 0.5f) / rx;
                float dy = (y - cy + 0.5f) / ry;
                if (dx * dx + dy * dy <= 1.0f) {
                    set(out, x, y, rgb);
                }
            }
        }
    }

    public static void fillPoly(int[] out, int[] coords, int rgb) {
        int n = coords.length / 2;
        int minY = SIZE;
        int maxY = -1;
        for (int i = 0; i < n; i++) {
            minY = Math.min(minY, coords[i * 2 + 1]);
            maxY = Math.max(maxY, coords[i * 2 + 1]);
        }
        for (int y = Math.max(0, minY); y <= Math.min(SIZE - 1, maxY); y++) {
            float scanY = y + 0.5f;
            int[] cross = new int[8];
            int count = 0;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float x0 = coords[i * 2];
                float y0 = coords[i * 2 + 1];
                float x1 = coords[j * 2];
                float y1 = coords[j * 2 + 1];
                if ((y0 <= scanY && y1 > scanY) || (y1 <= scanY && y0 > scanY)) {
                    if (count < cross.length) {
                        cross[count++] = (int) Math.floor(x0 + (scanY - y0) / (y1 - y0) * (x1 - x0));
                    }
                }
            }
            Arrays.sort(cross, 0, count);
            for (int k = 0; k + 1 < count; k += 2) {
                int x0 = Math.max(0, cross[k]);
                int x1 = Math.min(SIZE - 1, cross[k + 1]);
                for (int x = x0; x <= x1; x++) {
                    set(out, x, y, rgb);
                }
            }
        }
    }

    public static void darkenLine(int[] out, int x0, int y0, int x1, int y1) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int error = dx + dy;
        while (true) {
            if (x0 >= 0 && x0 < SIZE && y0 >= 0 && y0 < SIZE) {
                int c = out[y0 * SIZE + x0];
                if ((c >>> 24) != 0) {
                    out[y0 * SIZE + x0] = 0xFF000000 | darken(c & 0xFFFFFF, 0.35f);
                }
            }
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * error;
            if (e2 >= dy) { error += dy; x0 += sx; }
            if (e2 <= dx) { error += dx; y0 += sy; }
        }
    }

    public static void lightenLine(int[] out, int x0, int y0, int x1, int y1) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int error = dx + dy;
        while (true) {
            if (x0 >= 0 && x0 < SIZE && y0 >= 0 && y0 < SIZE) {
                int c = out[y0 * SIZE + x0];
                if ((c >>> 24) != 0) {
                    out[y0 * SIZE + x0] = 0xFF000000 | lighten(c & 0xFFFFFF, 0.3f);
                }
            }
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * error;
            if (e2 >= dy) { error += dy; x0 += sx; }
            if (e2 <= dx) { error += dx; y0 += sy; }
        }
    }

    public static void outline(int[] out, float amount) {
        int[] copy = out.clone();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = copy[y * SIZE + x];
                if ((color >>> 24) == 0) {
                    continue;
                }
                if (transparent(copy, x - 1, y) || transparent(copy, x + 1, y)
                        || transparent(copy, x, y - 1) || transparent(copy, x, y + 1)) {
                    out[y * SIZE + x] = 0xFF000000 | darken(color & 0xFFFFFF, amount);
                }
            }
        }
    }

    public static boolean transparent(int[] pixels, int x, int y) {
        if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) {
            return true;
        }
        return (pixels[y * SIZE + x] >>> 24) == 0;
    }

    public static int average(int[] pixels, int fallback) {
        long r = 0, g = 0, b = 0, n = 0;
        for (int color : pixels) {
            if ((color >>> 24) == 0) continue;
            r += (color >>> 16) & 0xFF;
            g += (color >>> 8) & 0xFF;
            b += color & 0xFF;
            n++;
        }
        if (n == 0) return fallback;
        return (int) ((r / n) << 16 | (g / n) << 8 | (b / n));
    }

    public static float alphaCoverage(int[] pixels) {
        int count = 0;
        for (int color : pixels) {
            if ((color >>> 24) != 0) count++;
        }
        return count / (float) (SIZE * SIZE);
    }

    public static int variance(int[] pixels) {
        int min = 255 * 3;
        int max = 0;
        int count = 0;
        for (int color : pixels) {
            if ((color >>> 24) == 0) continue;
            int sum = ((color >>> 16) & 0xFF) + ((color >>> 8) & 0xFF) + (color & 0xFF);
            min = Math.min(min, sum);
            max = Math.max(max, sum);
            count++;
        }
        return count == 0 ? 0 : max - min;
    }

    public static Set<String> tokens(String path) {
        if (path == null || path.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> result = new HashSet<>();
        for (String part : path.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (!part.isEmpty()) result.add(part);
        }
        return result;
    }

    public static long hash64(String key) {
        long hash = 0xCBF29CE484222325L;
        for (int i = 0; i < key.length(); i++) {
            hash ^= key.charAt(i);
            hash *= 0x100000001B3L;
        }
        return hash;
    }

    public static float noise(long seed, int x, int y) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 30;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h & 0xFFFF) / 65535.0f;
    }

    public static int hashColor(String text) {
        int hash = text.hashCode();
        int hue = Math.floorMod(hash * 0x9E3779B9, 360);
        return hsl((hue / 360.0f), 0.42f, 0.56f);
    }

    public static int hsl(float h, float s, float l) {
        float c = (1.0f - Math.abs(2.0f * l - 1.0f)) * s;
        float hp = h * 6.0f;
        float x = c * (1.0f - Math.abs(hp % 2.0f - 1.0f));
        float r, g, b;
        if (hp < 1) { r = c; g = x; b = 0; }
        else if (hp < 2) { r = x; g = c; b = 0; }
        else if (hp < 3) { r = 0; g = c; b = x; }
        else if (hp < 4) { r = 0; g = x; b = c; }
        else if (hp < 5) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }
        float m = l - c * 0.5f;
        return (Math.round((r + m) * 255f) << 16) | (Math.round((g + m) * 255f) << 8) | Math.round((b + m) * 255f);
    }

    public static int mix(int a, int b, float t) {
        float f = Math.max(0.0f, Math.min(1.0f, t));
        int ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        return (Math.round(ar + (br - ar) * f) << 16)
                | (Math.round(ag + (bg - ag) * f) << 8)
                | Math.round(ab + (bb - ab) * f);
    }

    public static int lighten(int rgb, float amount) {
        return mix(rgb & 0xFFFFFF, 0xFFFFFF, amount);
    }

    public static int darken(int rgb, float amount) {
        return mix(rgb & 0xFFFFFF, 0x000000, amount);
    }

    public static void strokeRect(int[] out, int x0, int y0, int x1, int y1, int rgb) {
        for (int x = x0; x < x1; x++) {
            set(out, x, y0, rgb);
            set(out, x, y1 - 1, rgb);
        }
        for (int y = y0; y < y1; y++) {
            set(out, x0, y, rgb);
            set(out, x1 - 1, y, rgb);
        }
    }

}
