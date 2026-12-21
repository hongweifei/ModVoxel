package dev.modvoxel.client.scene;

/** 由场景、世界和粒子代码共享的小标量助手。 */
public final class ScalarMath {

    private ScalarMath() {
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float clamp01(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }

    public static float lerp(float first, float second, float t) {
        return first + (second - first) * t;
    }

    public static float smoothstep(float edge0, float edge1, float value) {
        float t = clamp01((value - edge0) / (edge1 - edge0));
        return t * t * (3.0f - 2.0f * t);
    }
}
