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
    /** 24 位 RGB 分量掩码；用于从打包 ARGB 中提取颜色。 */
    public static final int RGB_MASK = (1 << 24) - 1;
    /** 不透明像素的 Alpha 通道位。 */
    public static final int OPAQUE_ALPHA = 0xFF << 24;

    public static int toolMaterial(String path, int[] raw) {
        return IconPaletteData.get().toolMaterial(path, raw);
    }

    public static int colorForName(String path) {
        return IconPaletteData.get().colorForName(path);
    }

    public static int flowerColor(String path) {
        return IconPaletteData.get().flowerColor(path);
    }

    public static int woodColorFor(String path) {
        return IconPaletteData.get().woodColorFor(path);
    }

    public static boolean isLogPath(String path) {
        return IconPaletteData.get().isLogPath(path);
    }

    public static boolean isLeavesPath(String path) {
        return IconPaletteData.get().isLeavesPath(path);
    }

    public static int[] leafPalette(String path) {
        return IconPaletteData.get().leafPalette(path).clone();
    }

    public static int copperColor(String path) {
        return IconPaletteData.get().copperColor(path);
    }

    public static int oreColor(String path) {
        return IconPaletteData.get().oreColor(path);
    }

    public static boolean isMineralBlock(String path) {
        return IconPaletteData.get().isMineralBlock(path);
    }

    public static boolean isWoolPath(String path) {
        return IconPaletteData.get().isWoolPath(path);
    }

    public static int discColor(String path) {
        return IconPaletteData.get().discColor(path);
    }

    public static int eggColor(String path) {
        return IconPaletteData.get().eggColor(path);
    }

    public static int woodLogDefault() {
        return IconPaletteData.get().woodLogDefault();
    }

    public static int woodPlanksDefault() {
        return IconPaletteData.get().woodPlanksDefault();
    }

    public static int grassTint(String key) {
        return IconPaletteData.get().grassTint(key);
    }

    public static int[] bookshelfBooks() {
        return IconPaletteData.get().bookshelfBooks();
    }

    public static int dustColor(String path, int[] raw) {
        return IconPaletteData.get().dustColor(path, raw);
    }

    public static int bucketContentColor(String path) {
        return IconPaletteData.get().bucketContentColor(path);
    }

    public static int bucketEmptyColor() {
        return IconPaletteData.get().bucketEmptyColor();
    }

    public static int bottleLiquidColor(String path) {
        return IconPaletteData.get().bottleLiquidColor(path);
    }

    public static int ingotMaterialOverride(String path) {
        return IconPaletteData.get().ingotOverrideColor(path);
    }

    public static int rawOreColor(String path) {
        return IconPaletteData.get().rawOreColor(path);
    }

    public static int sample(int[] tex, float u, float v) {
        int tx = Math.max(0, Math.min(15, (int) (u * 16.0f)));
        int ty = Math.max(0, Math.min(15, (int) (v * 16.0f)));
        int color = tex[ty * SIZE + tx];
        return (color >>> 24) == 0 ? IconPaletteData.color("shared.sampleFallback") : color & RGB_MASK;
    }

    public static int shaded(int rgb, float factor) {
        int r = Math.min(255, Math.max(0, Math.round(((rgb >>> 16) & 0xFF) * factor)));
        int g = Math.min(255, Math.max(0, Math.round(((rgb >>> 8) & 0xFF) * factor)));
        int b = Math.min(255, Math.max(0, Math.round((rgb & 0xFF) * factor)));
        return OPAQUE_ALPHA | (r << 16) | (g << 8) | b;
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
                    tile[y * SIZE + x] = OPAQUE_ALPHA | (r << 16) | (g << 8) | b;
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
                int source = tex[y * SIZE + x] & RGB_MASK;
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
        out[index] = shaded(out[index] & RGB_MASK, factor);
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
            out[y * SIZE + x] = rgb == 0 ? 0 : (OPAQUE_ALPHA | (rgb & RGB_MASK));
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
        int color = OPAQUE_ALPHA | (rgb & RGB_MASK);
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
                    out[y0 * SIZE + x0] = OPAQUE_ALPHA | darken(c & RGB_MASK, 0.35f);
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
                    out[y0 * SIZE + x0] = OPAQUE_ALPHA | lighten(c & RGB_MASK, 0.3f);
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
                    out[y * SIZE + x] = OPAQUE_ALPHA | darken(color & RGB_MASK, amount);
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
        return mix(rgb & RGB_MASK, IconPaletteData.color("shared.white"), amount);
    }

    public static int darken(int rgb, float amount) {
        return mix(rgb & RGB_MASK, IconPaletteData.color("shared.black"), amount);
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
