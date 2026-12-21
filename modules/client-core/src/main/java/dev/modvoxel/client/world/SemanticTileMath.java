package dev.modvoxel.client.world;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static dev.modvoxel.client.scene.ScalarMath.clamp01;

/** 程序瓷砖画家共享的确定性哈希、噪声和颜色助手。 */
final class SemanticTileMath {
    private SemanticTileMath() {
    }

    static long seedOf(String key) {
        long hash = 0xCBF29CE484222325L;
        for (int index = 0; index < key.length(); index++) {
            hash ^= key.charAt(index);
            hash *= 0x100000001B3L;
        }
        return mix64(hash);
    }

    static Set<String> tokens(String path) {
        return Arrays.stream(path.split("[^a-z0-9]+"))
                .filter(token -> !token.isEmpty())
                .collect(Collectors.toSet());
    }

    static long hash(long seed, int x, int y) {
        long mixed = mix64(seed ^ ((long) x * 0x9E3779B97F4A7C15L) ^ ((long) y * 0xC2B2AE3D27D4EB4FL));
        return mixed >>> 8;
    }

    static float noise01(long seed, int x, int y) {
        return (hash(seed, x, y) & 0xFFFF) / 65535.0f;
    }

    static long mix64(long value) {
        long z = value;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    static int hashColor(long seed) {
        float hue = ((seed >>> 48) & 0xFFFF) / 65536.0f;
        float sat = 0.34f + ((seed >>> 24) & 0xFF) / 255.0f * 0.34f;
        float value = 0.34f + ((seed >>> 40) & 0xFF) / 255.0f * 0.28f;
        return hsvToRgb(hue, sat, value);
    }

    static int hsvToRgb(float h, float s, float v) {
        float hh = (h - (float) Math.floor(h)) * 6.0f;
        int i = (int) Math.floor(hh);
        float f = hh - i;
        float p = v * (1.0f - s);
        float q = v * (1.0f - f * s);
        float t = v * (1.0f - (1.0f - f) * s);
        float r;
        float g;
        float b;
        switch (i) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return rgb(r, g, b);
    }

    static int rgb(float r, float g, float b) {
        int ri = Math.round(clamp01(r) * 255.0f);
        int gi = Math.round(clamp01(g) * 255.0f);
        int bi = Math.round(clamp01(b) * 255.0f);
        return (ri << 16) | (gi << 8) | bi;
    }


    static int mix(int first, int second, float t) {
        float amount = clamp01(t);
        int r = Math.round(((first >>> 16) & 0xFF) * (1.0f - amount) + ((second >>> 16) & 0xFF) * amount);
        int g = Math.round(((first >>> 8) & 0xFF) * (1.0f - amount) + ((second >>> 8) & 0xFF) * amount);
        int b = Math.round((first & 0xFF) * (1.0f - amount) + (second & 0xFF) * amount);
        return (r << 16) | (g << 8) | b;
    }

    static int shade(int color, float factor) {
        int r = Math.min(255, Math.max(0, Math.round(((color >>> 16) & 0xFF) * factor)));
        int g = Math.min(255, Math.max(0, Math.round(((color >>> 8) & 0xFF) * factor)));
        int b = Math.min(255, Math.max(0, Math.round((color & 0xFF) * factor)));
        return (r << 16) | (g << 8) | b;
    }

}
