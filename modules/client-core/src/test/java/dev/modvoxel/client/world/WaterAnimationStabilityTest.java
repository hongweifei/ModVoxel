package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.render.texture.AtlasSprite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 用于动画水块和着色器采样契约的 CPU 稳定安全带。它使用图块局部纹理元素过滤和两个帧交叉淡入淡出来采样图集，以 1:1 光栅比例匹配地形片段着色器，然后在相机/时间保持静态时对帧进行哈希/差异。
 */
class WaterAnimationStabilityTest {

    private static final int TILE = ProceduralAtlas.TILE_SIZE;
    private static final int SIZE = 64;

    private ProceduralAtlas atlas;
    private int[][] frames;

    @BeforeEach
    void setUp() {
        atlas = ProceduralAtlas.generate(List.of(ResourceLocation.of("test", "water")));
        frames = new int[ProceduralAtlas.LIQUID_FRAMES][];
        ProceduralAtlas.LiquidAnimation animation = atlas.liquidAnimationForGroup(
                LiquidAppearance.WATER_GROUP).orElseThrow();
        for (int frame = 0; frame < frames.length; frame++) {
            frames[frame] = tilePixels(atlas.sprite(animation.frameSpriteId(frame)));
        }
    }

    @Test
    void staticTimeAndAtlasFramesRemainBitStableAndOpaque() {
        staticTimeFramesAreBitIdentical();
        everyAtlasFrameUsesOpaqueWaterCoverage();
    }

    @Test
    void animationCrossfadesSmoothlyAcrossAdjacentFramesAndCycleWrap() {
        timeAdvanceMovesWaterSmoothlyAcrossFrameBoundaries();
        animatedFrameCycleWrapsAsSmoothlyAsAdjacentFrames();
    }

    private void staticTimeFramesAreBitIdentical() {
        int[] first = renderSurface(0.35);
        int[] second = renderSurface(0.35);
        assertEquals(hash(first), hash(second), "static camera/time must produce identical frames");
        assertTrue(hasVariance(first), "water frame must not be a constant color");
    }

    private void timeAdvanceMovesWaterSmoothlyAcrossFrameBoundaries() {
        // 步进 0.02 秒（相位步进 0.12 帧），包括帧-7 -> 帧-0 环绕。
        int[] previous = renderSurface(0.0);
        double totalDiff = 0.0;
        int samples = 0;
        for (int step = 1; step <= 50; step++) {
            double time = step * 0.02;
            int[] current = renderSurface(time);
            double diff = meanAbsDiff(previous, current);
            assertTrue(diff > 0.0, "animated water should change over time");
            assertTrue(diff < 6.0,
                    "crossfade should change smoothly, step=" + step + " meanDiff=" + diff);
            totalDiff += diff;
            samples++;
            previous = current;
        }
        assertTrue(totalDiff / samples > 0.01, "water animation must not be frozen");
        // 使用相同的小相位增量明确跨越 8-帧相位缠绕。
        int[] beforeWrap = renderSurface(7.96 / 6.0);
        int[] afterWrap = renderSurface(8.06 / 6.0);
        double wrapDiff = meanAbsDiff(beforeWrap, afterWrap);
        assertTrue(wrapDiff < 6.0,
                "frame 7 -> frame 0 wrap must stay smooth without a jump, meanDiff=" + wrapDiff);
    }

    private void everyAtlasFrameUsesOpaqueWaterCoverage() {
        for (int frame = 0; frame < frames.length; frame++) {
            int alpha = (frames[frame][0] >>> 24) & 0xFF;
            assertTrue(alpha >= 240, "water frame alpha must stay near-opaque for stable blending");
        }
    }

    private void animatedFrameCycleWrapsAsSmoothlyAsAdjacentFrames() {
        double[] steps = new double[frames.length];
        double maxAdjacent = 0.0;
        for (int frame = 0; frame < frames.length; frame++) {
            steps[frame] = meanPixelDiff(frames[frame], frames[(frame + 1) % frames.length]);
            if (frame < frames.length - 1) {
                maxAdjacent = Math.max(maxAdjacent, steps[frame]);
            }
            assertTrue(steps[frame] > 0.0, "consecutive liquid frames must change, frame=" + frame);
        }
        double wrapStep = steps[frames.length - 1];
        assertTrue(wrapStep <= maxAdjacent * 1.25 + 0.5,
                "frame 7 -> frame 0 must stay on the closed cycle instead of jumping: wrap="
                        + wrapStep + " maxAdjacent=" + maxAdjacent);
    }

    private static double meanPixelDiff(int[] first, int[] second) {
        double sum = 0.0;
        for (int index = 0; index < first.length; index++) {
            int a = first[index];
            int b = second[index];
            for (int shift = 0; shift < 24; shift += 8) {
                sum += Math.abs(((a >>> shift) & 0xFF) - ((b >>> shift) & 0xFF));
            }
        }
        return sum / (first.length * 3.0);
    }

    private int[] tilePixels(AtlasSprite sprite) {
        byte[] pixels = atlas.textureData().pixels();
        int originX = Math.round(sprite.u0() * atlas.width());
        int originY = Math.round(sprite.v0() * atlas.height());
        int[] tile = new int[TILE * TILE];
        for (int y = 0; y < TILE; y++) {
            for (int x = 0; x < TILE; x++) {
                int offset = ((originY + y) * atlas.width() + originX + x) * 4;
                int r = pixels[offset] & 0xFF;
                int g = pixels[offset + 1] & 0xFF;
                int b = pixels[offset + 2] & 0xFF;
                int a = pixels[offset + 3] & 0xFF;
                tile[y * TILE + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        return tile;
    }

    /** 镜像 terrain.frag：相位 -> 帧 A/B -> 平铺局部样本 -> 线性交叉淡入淡出。 */
    private int[] renderSurface(double timeSeconds) {
        ProceduralAtlas.LiquidAnimation animation = atlas.liquidAnimationForGroup(
                LiquidAppearance.WATER_GROUP).orElseThrow();
        int frameCount = animation.frameCount();
        double phase = ((timeSeconds * 6.0) % frameCount + frameCount) % frameCount;
        int frameA = (int) Math.floor(phase) % frameCount;
        int frameB = (frameA + 1) % frameCount;
        double blend = phase - Math.floor(phase);
        int[] output = new int[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                // 1:1 平铺光栅化的像素中心，固定到第一个/最后一个纹素中心。
                float localU = clamp((x % TILE + 0.5f) / TILE, 0.5f / TILE, (TILE - 0.5f) / TILE);
                float localV = clamp((y % TILE + 0.5f) / TILE, 0.5f / TILE, (TILE - 0.5f) / TILE);
                int tx = Math.min(TILE - 1, (int) (localU * TILE));
                int ty = Math.min(TILE - 1, (int) (localV * TILE));
                output[y * SIZE + x] = mix(frames[frameA][ty * TILE + tx], frames[frameB][ty * TILE + tx], blend);
            }
        }
        return output;
    }

    private static int mix(int first, int second, double t) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = (first >>> shift) & 0xFF;
            int b = (second >>> shift) & 0xFF;
            int value = (int) Math.round(a + (b - a) * t);
            result |= Math.max(0, Math.min(255, value)) << shift;
        }
        return result;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double meanAbsDiff(int[] first, int[] second) {
        long sum = 0;
        for (int index = 0; index < first.length; index++) {
            int a = first[index];
            int b = second[index];
            for (int shift = 0; shift < 24; shift += 8) {
                sum += Math.abs(((a >>> shift) & 0xFF) - ((b >>> shift) & 0xFF));
            }
        }
        return sum / (double) (first.length * 3);
    }

    private static long hash(int[] pixels) {
        long hash = 0xcbf29ce484222325L;
        for (int pixel : pixels) {
            hash ^= pixel & 0xFFFFFFFFL;
            hash *= 0x100000001b3L;
        }
        return hash;
    }

    private static boolean hasVariance(int[] pixels) {
        for (int index = 1; index < pixels.length; index++) {
            if (pixels[index] != pixels[0]) {
                return true;
            }
        }
        return false;
    }
}
