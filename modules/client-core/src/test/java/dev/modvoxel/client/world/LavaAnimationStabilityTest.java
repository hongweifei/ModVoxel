package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.render.texture.AtlasSprite;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CPU 用于动画熔岩的稳定安全带帧：无缝静态帧和平滑的交叉淡入淡出。 */
class LavaAnimationStabilityTest {

    private static final int TILE = ProceduralAtlas.TILE_SIZE;
    private static final int SIZE = 64;

    @Test
    void lavaAnimationIsStaticWhenTimeIsStaticAndSmoothAcrossFrameWrap() {
        ProceduralAtlas atlas = ProceduralAtlas.generate(List.of(ResourceLocation.of("test", "lava")));
        ProceduralAtlas.LiquidAnimation animation = atlas.liquidAnimation(
                ResourceLocation.of("test", "lava")).orElseThrow();
        assertEquals(ProceduralAtlas.LIQUID_FRAMES, animation.frameCount());
        int[][] frames = new int[animation.frameCount()][];
        for (int frame = 0; frame < frames.length; frame++) {
            frames[frame] = tilePixels(atlas, animation.frameSpriteId(frame));
            assertEquals(255, (frames[frame][0] >>> 24) & 0xFF, "lava frames must be fully opaque");
            if (frame > 0) {
                assertTrue(!java.util.Arrays.equals(frames[frame - 1], frames[frame]),
                        "lava animation frames must visibly change");
            }
        }
        int[] first = renderSurface(frames, 0.35);
        int[] second = renderSurface(frames, 0.35);
        assertEquals(hash(first), hash(second), "static camera/time must produce identical lava frames");
        assertTrue(hasVariance(first), "lava frame must not be a constant color");

        int[] previous = renderSurface(frames, 0.0);
        double totalDiff = 0.0;
        int samples = 0;
        for (int step = 1; step <= 50; step++) {
            int[] current = renderSurface(frames, step * 0.02);
            double diff = meanAbsDiff(previous, current);
            assertTrue(diff > 0.0, "animated lava should change over time");
            assertTrue(diff < 8.0, "lava crossfade should change smoothly, step=" + step + " diff=" + diff);
            totalDiff += diff;
            samples++;
            previous = current;
        }
        assertTrue(totalDiff / samples > 0.01, "lava animation must not be frozen");
        int[] beforeWrap = renderSurface(frames, 7.96 / 6.0);
        int[] afterWrap = renderSurface(frames, 8.06 / 6.0);
        double wrapDiff = meanAbsDiff(beforeWrap, afterWrap);
        assertTrue(wrapDiff > 0.0 && wrapDiff < 8.0,
                "frame 7 -> frame 0 wrap must be continuous, diff=" + wrapDiff);
    }

    private static int[] tilePixels(ProceduralAtlas atlas, ResourceLocation spriteId) {
        AtlasSprite sprite = atlas.sprite(spriteId);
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

    private static int[] renderSurface(int[][] frames, double timeSeconds) {
        int frameCount = frames.length;
        double phase = ((timeSeconds * 6.0) % frameCount + frameCount) % frameCount;
        int frameA = (int) Math.floor(phase) % frameCount;
        int frameB = (frameA + 1) % frameCount;
        double blend = phase - Math.floor(phase);
        int[] output = new int[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float localU = clamp((x % TILE + 0.5f) / TILE, 0.5f / TILE, (TILE - 0.5f) / TILE);
                float localV = clamp((y % TILE + 0.5f) / TILE, 0.5f / TILE, (TILE - 0.5f) / TILE);
                int tx = Math.min(TILE - 1, (int) (localU * TILE));
                int ty = Math.min(TILE - 1, (int) (localV * TILE));
                output[y * SIZE + x] = mix(
                        frames[frameA][ty * TILE + tx], frames[frameB][ty * TILE + tx], blend);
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
