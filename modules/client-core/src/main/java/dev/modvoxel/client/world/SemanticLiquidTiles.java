package dev.modvoxel.client.world;

import java.util.Locale;

import static dev.modvoxel.client.scene.ScalarMath.clamp01;
import static dev.modvoxel.client.world.SemanticTileCanvas.SIZE;
import static dev.modvoxel.client.world.SemanticTileMath.*;

/** 程序液体和颗粒精灵瓷砖。 */
final class SemanticLiquidTiles {
    private SemanticLiquidTiles() {
    }

    static byte[] liquidMain(LiquidAppearance appearance) {
        SemanticTileCanvas canvas = new SemanticTileCanvas();
        drawLiquidMain(canvas, seedOf("block/" + appearance.id()), appearance);
        return canvas.pixels;
    }

    static void drawLiquidMain(SemanticTileCanvas canvas, long seed, LiquidAppearance appearance) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float u = (x + 0.5f) / SIZE;
                float v = (y + 0.5f) / SIZE;
                canvas.set(x, y, liquidColor(appearance, seed, 0.0f, u, v));
            }
        }
    }

    /**
     * 所提供外观的确定性动画液体瓷砖。坐标在单位圆环上是周期性的，并通过具有周期性域扭曲的整数周期值噪声进行采样，因此每个帧无缝地包裹在相邻的方块面上，没有方向正弦条纹或每方块边界不连续性。相位在帧计数上遍历闭环，因此帧 7 -> 帧 0 保持与其他帧步骤一样小且平滑。
     */
    static byte[] liquidFrame(LiquidAppearance appearance, int frame, int frameCount) {
        if (frameCount < 2 || frame < 0 || frame >= frameCount) {
            throw new IllegalArgumentException(
                    "Liquid frame " + frame + " out of range for " + frameCount + " frames");
        }
        long seed = seedOf("liquid-frame/" + appearance.id());
        float phase = (float) (frame * Math.PI * 2.0 / frameCount);
        SemanticTileCanvas canvas = new SemanticTileCanvas();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float u = (x + 0.5f) / SIZE;
                float v = (y + 0.5f) / SIZE;
                canvas.set(x, y, liquidColor(appearance, seed, phase, u, v), appearance.textureAlpha());
            }
        }
        return canvas.pixels;
    }

    private static int liquidColor(
            LiquidAppearance appearance, long seed, float phase, float u, float v) {
        // 闭合周期漂移使所有 8 个帧保持在一个循环上：帧相位顺利推进
        // 并且帧 7 -> 帧 0 与相邻帧步骤一致，不按
        // 较大的位移。水使用较小的振幅，因此交叉淡化相邻的帧
        // 保持低对比度；发射液体保留稍多的纹理运动。
        boolean emissive = appearance.emission() >= 0.5f;
        float driftAmplitude = emissive ? 0.038f : 0.013f;
        float driftU = driftAmplitude * (float) Math.sin(phase);
        float driftV = driftAmplitude * 0.60f * (float) Math.cos(phase);
        float flowU = u + driftU;
        float flowV = v + driftV;
        float warpU = 0.085f * (float) Math.sin(TAU * (v + driftU * 0.6f) + (seed & 7));
        float warpV = 0.085f * (float) Math.cos(TAU * (u - driftV * 0.4f) + ((seed >>> 3) & 7));
        float broad = periodicNoise(seed, (flowU + warpU) * 3.0f, (flowV + warpV) * 3.0f, 3, 3, 1);
        float detail = periodicNoise(seed, (flowU - warpV) * 6.0f, (flowV + warpU) * 6.0f, 6, 6, 2);
        float fine = periodicNoise(seed, (flowU + warpV * 1.6f) * 9.0f, (flowV - warpU * 1.6f) * 9.0f, 9, 9, 3);

        if (emissive) {
            // 岩浆：缓慢的湍流通道场，具有明亮的热核心和较暗的冷却
            // 地壳脊。所有场都是周期性的；没有对角波或硬闪光带。
            float channel = clamp01(broad * 0.58f + detail * 0.30f + fine * 0.12f);
            float ridge = 1.0f - Math.abs(detail * 2.0f - 1.0f);
            float crust = smoothstep(0.62f, 0.90f, ridge) * (0.55f + 0.45f * broad);
            float core = smoothstep(0.46f, 0.82f, channel);
            float hottest = smoothstep(0.64f, 0.92f, channel * 0.72f + broad * 0.28f);
            int color = mix(appearance.deepColor(), appearance.midColor(),
                    clamp01(0.28f + channel * 0.72f));
            color = mix(color, shade(appearance.deepColor(), 0.34f), crust * 0.66f);
            color = mix(color, appearance.lightColor(), core * 0.80f);
            color = mix(color, appearance.glintColor(), hottest * 0.62f);
            return color;
        }

        // 水和半透明/定制液体：宽阔、光滑的环形波纹，带有柔和的波纹
        // 低对比度闪烁。高频细微噪声保持微妙，因此放大倍率和
        // 距离 mip 平均永远不会将图块变成可见点或扫描线条纹。
        float swell = clamp01(0.5f + (broad - 0.5f) * 0.58f + (detail - 0.5f) * 0.30f
                + (fine - 0.5f) * 0.08f);
        float crest = smoothstep(0.58f, 0.90f, swell);
        float glint = smoothstep(0.70f, 0.94f, broad * 0.62f + detail * 0.30f + fine * 0.08f);
        int color = mix(appearance.deepColor(), appearance.midColor(), swell);
        color = mix(color, appearance.lightColor(), crest * 0.32f);
        color = mix(color, appearance.glintColor(), glint * 0.28f);
        return color;
    }

    private static final float TAU = (float) (Math.PI * 2.0);

    /**
     * 平滑整数晶格上的周期值噪声。在 {@code x + periodX} 或 {@code y + periodY} 处采样会产生相同的值，从而保证环形图块的连续性。
     */
    private static float periodicNoise(
            long seed, float x, float y, int periodX, int periodY, int salt) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        float fx = x - x0;
        float fy = y - y0;
        float sx = fx * fx * (3.0f - 2.0f * fx);
        float sy = fy * fy * (3.0f - 2.0f * fy);
        float v00 = periodicLattice(seed, x0, y0, periodX, periodY, salt);
        float v10 = periodicLattice(seed, x0 + 1, y0, periodX, periodY, salt);
        float v01 = periodicLattice(seed, x0, y0 + 1, periodX, periodY, salt);
        float v11 = periodicLattice(seed, x0 + 1, y0 + 1, periodX, periodY, salt);
        float top = v00 + (v10 - v00) * sx;
        float bottom = v01 + (v11 - v01) * sx;
        return top + (bottom - top) * sy;
    }

    private static float periodicLattice(
            long seed, int x, int y, int periodX, int periodY, int salt) {
        int wrapX = Math.floorMod(x, periodX);
        int wrapY = Math.floorMod(y, periodY);
        long mixed = seed ^ ((long) salt * 0x9E3779B97F4A7C15L);
        return (hash(mixed, wrapX, wrapY) & 0xFFFF) / 65535.0f;
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = clamp01((x - edge0) / (edge1 - edge0));
        return t * t * (3.0f - 2.0f * t);
    }

    /** 原始程序粒子精灵 （{@code smoke, flame, spark, bubble, splash, snow, dust, sparkle}）。 */
    static byte[] particleSprite(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        long seed = seedOf("particle/" + key);
        SemanticTileCanvas canvas = new SemanticTileCanvas();
        switch (key) {
            case "smoke" -> drawSmokeSprite(canvas, seed);
            case "flame" -> drawFlameSprite(canvas);
            case "spark" -> drawSparkSprite(canvas, 0xFFF2A8, 0xFF9A3C);
            case "bubble" -> drawBubbleSprite(canvas);
            case "splash" -> drawSplashSprite(canvas);
            case "snow" -> drawSnowSprite(canvas);
            case "sparkle" -> drawSparkSprite(canvas, 0xFFFFFF, 0xFFE27A);
            case "dust" -> drawDustSprite(canvas, seed);
            default -> throw new IllegalArgumentException("Unknown particle sprite '" + name + "'");
        }
        return canvas.pixels;
    }

    private static void drawSmokeSprite(SemanticTileCanvas canvas, long seed) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = (x - 7.5f) / 7.2f;
                float dy = (y - 7.8f) / 6.8f;
                float radius = dx * dx + dy * dy;
                if (radius >= 1.0f) {
                    continue;
                }
                float n = noise01(seed, x, y);
                float alpha = (1.0f - radius) * (0.55f + n * 0.4f);
                int gray = 150 + (int) (n * 80);
                int color = (gray << 16) | (gray << 8) | gray;
                canvas.set(x, y, color, (int) Math.min(220, alpha * 240));
            }
        }
    }

    private static void drawFlameSprite(SemanticTileCanvas canvas) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = (x - 7.5f) / 5.6f;
                float widthAtY = Math.max(0.0f, (y - 2.0f) / 12.0f);
                float center = 7.5f + (float) Math.sin(y * 0.55f) * 1.2f * (y / 15.0f);
                float dist = Math.abs(x - center) / Math.max(1.2f, 6.0f * (1.0f - widthAtY * 0.55f));
                float shape = 1.0f - Math.max(Math.abs(dx) * 0.7f, dist) - Math.abs(y - 8.0f) / 14.0f;
                if (shape <= 0.05f || y < 1 || y > 14) {
                    continue;
                }
                int color = y > 10 ? 0xFFE28A : (shape > 0.45f ? 0xFFC04A : 0xF46A2A);
                canvas.set(x, y, color, (int) Math.min(255, shape * 380.0f));
            }
        }
    }

    private static void drawSparkSprite(SemanticTileCanvas canvas, int centerColor, int edgeColor) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = Math.abs(x - 7.5f);
                float dy = Math.abs(y - 7.5f);
                float core = Math.max(0.0f, 1.0f - (dx + dy) / 6.5f);
                float ray = (dx < 1.2f || dy < 1.2f) ? Math.max(0.0f, 1.0f - Math.max(dx, dy) / 7.5f) : 0.0f;
                float strength = Math.max(core, ray * 0.8f);
                if (strength <= 0.05f) {
                    continue;
                }
                int color = mix(edgeColor, centerColor, Math.min(1.0f, strength * 1.2f));
                canvas.set(x, y, color, (int) Math.min(255, strength * 420.0f));
            }
        }
    }

    private static void drawBubbleSprite(SemanticTileCanvas canvas) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = (x - 7.5f) / 6.2f;
                float dy = (y - 7.5f) / 6.2f;
                float radius = (float) Math.sqrt(dx * dx + dy * dy);
                if (radius > 1.0f || radius < 0.52f) {
                    continue;
                }
                int alpha = (int) ((1.0f - Math.abs(radius - 0.78f) / 0.22f) * 230.0f);
                int color = (dx + dy < -0.7f) ? 0xFFFFFF : 0x8ED8F5;
                canvas.set(x, y, color, Math.max(30, alpha));
            }
        }
        canvas.set(6, 5, 0xFFFFFF, 230);
        canvas.set(7, 5, 0xFFFFFF, 190);
        canvas.set(6, 6, 0xFFFFFF, 160);
    }

    private static void drawSplashSprite(SemanticTileCanvas canvas) {
        int[][] drops = {{7, 4, 3}, {3, 6, 2}, {11, 7, 2}, {5, 10, 2}, {9, 11, 2}, {7, 8, 3}};
        for (int[] drop : drops) {
            int cx = drop[0];
            int cy = drop[1];
            int radius = drop[2];
            for (int y = cy - radius; y <= cy + radius; y++) {
                for (int x = cx - radius; x <= cx + radius; x++) {
                    float dx = x - cx;
                    float dy = (y - cy) * 0.85f;
                    if (dx * dx + dy * dy <= radius * radius) {
                        int color = dy < -0.5f ? 0xEAF9FF : 0x86D2F2;
                        canvas.set(x, y, color, 210);
                    }
                }
            }
        }
    }

    private static void drawSnowSprite(SemanticTileCanvas canvas) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = Math.abs(x - 7.5f);
                float dy = Math.abs(y - 7.5f);
                float cross = Math.min(dx, dy);
                float diagonal = Math.abs(dx - dy);
                float distance = Math.max(0.0f, Math.max(dx, dy));
                boolean arm = (cross < 0.9f || diagonal < 0.85f) && distance < 7.0f;
                boolean center = dx < 2.0f && dy < 2.0f;
                if (!arm && !center) {
                    continue;
                }
                int alpha = distance < 1.5f ? 245 : (int) (210 - distance * 12);
                canvas.set(x, y, 0xF4FAFF, Math.max(80, alpha));
            }
        }
    }

    private static void drawDustSprite(SemanticTileCanvas canvas, long seed) {
        for (int i = 0; i < 26; i++) {
            int x = 2 + (int) (hash(seed, i, 1) % 12);
            int y = 2 + (int) (hash(seed, i, 2) % 12);
            int tone = 150 + (int) (hash(seed, i, 3) % 80);
            int color = (tone << 16) | ((tone - 14) << 8) | (tone - 32);
            canvas.set(x, y, color, 120 + (int) (hash(seed, i, 4) % 90));
            if (i % 3 == 0) {
                canvas.set(x + 1, y, color, 90);
                canvas.set(x, y + 1, color, 80);
            }
        }
    }

}
