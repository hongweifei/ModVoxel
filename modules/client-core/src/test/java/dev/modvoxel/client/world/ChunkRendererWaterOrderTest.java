package dev.modvoxel.client.world;

import dev.modvoxel.client.render.SceneRenderer;
import dev.modvoxel.render.pipeline.BlendMode;
import dev.modvoxel.render.pipeline.CullMode;
import dev.modvoxel.render.pipeline.DepthMode;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 半透明水区块排序和管线状态的回归覆盖。 */
class ChunkRendererWaterOrderTest {

    private static final double CAMERA_X = 0.0;
    private static final double CAMERA_Z = 0.0;

    @Test
    void translucentChunksSortDeterministicallyAndUseDepthTestedBlending() {
        translucentChunksSortFarToNearWithDeterministicTieBreak();
        translucentWaterPipelineUsesDepthTestedBlendingWithoutDepthWrites();
    }

    private void translucentChunksSortFarToNearWithDeterministicTieBreak() {
        // 区块 （0,1）和（1,0）距相机原点的水平距离相等。
        double center0x = 8.0;
        double center0z = 24.0;
        double center1x = 24.0;
        double center1z = 8.0;
        int tieForward = ChunkRenderer.compareTranslucent(
                center0x, center0z, 0, 1,
                center1x, center1z, 1, 0,
                CAMERA_X, CAMERA_Z);
        int tieReverse = ChunkRenderer.compareTranslucent(
                center1x, center1z, 1, 0,
                center0x, center0z, 0, 1,
                CAMERA_X, CAMERA_Z);
        assertTrue(tieForward != 0, "equal-distance chunks need a non-zero tie-break");
        assertEquals(-Integer.signum(tieReverse), Integer.signum(tieForward),
                "tie-break must be antisymmetric");
        assertEquals(tieForward, ChunkRenderer.compareTranslucent(
                center0x, center0z, 0, 1,
                center1x, center1z, 1, 0,
                CAMERA_X, CAMERA_Z), "tie-break must be deterministic");

        // 较远的区块与较近的区块进行比较。
        int farBeforeNear = ChunkRenderer.compareTranslucent(
                64.0, 8.0, 3, 0,
                16.0, 8.0, 0, 0,
                CAMERA_X, CAMERA_Z);
        assertTrue(farBeforeNear < 0, "farther chunk must sort before nearer chunk");
        assertTrue(ChunkRenderer.compareTranslucent(
                16.0, 8.0, 0, 0,
                64.0, 8.0, 3, 0,
                CAMERA_X, CAMERA_Z) > 0);

        // 打乱相同的区块列表总是会产生相同的从远到近的绘制顺序。
        record Chunk(int x, int z) {
            double centerX() {
                return x * 16.0 + 8.0;
            }

            double centerZ() {
                return z * 16.0 + 8.0;
            }
        }
        Comparator<Chunk> comparator = (first, second) -> ChunkRenderer.compareTranslucent(
                first.centerX(), first.centerZ(), first.x(), first.z(),
                second.centerX(), second.centerZ(), second.x(), second.z(),
                CAMERA_X, CAMERA_Z);
        List<Chunk> baseline = new ArrayList<>(List.of(
                new Chunk(0, 0), new Chunk(1, 0), new Chunk(0, 1), new Chunk(-1, 0),
                new Chunk(0, -1), new Chunk(1, 1), new Chunk(-1, -1)));
        baseline.sort(comparator);
        List<Chunk> expected = List.copyOf(baseline);
        Random random = new Random(42L);
        for (int trial = 0; trial < 20; trial++) {
            List<Chunk> shuffled = new ArrayList<>(expected);
            Collections.shuffle(shuffled, random);
            shuffled.sort(comparator);
            assertEquals(expected, shuffled, "translucent draw order must not oscillate");
        }
    }

    private void translucentWaterPipelineUsesDepthTestedBlendingWithoutDepthWrites() {
        PipelineDescriptor descriptor = SceneRenderer.translucentTerrainDescriptor();
        assertEquals(CullMode.NONE, descriptor.cullMode(),
                "single-surface water quads must be visible from above and underwater");
        assertEquals(DepthMode.LESS_OR_EQUAL, descriptor.depthMode(), "water must depth-test against opaque terrain");
        assertFalse(descriptor.depthWrite(), "translucent water must not write depth");
        assertEquals(BlendMode.ALPHA, descriptor.blendMode());
    }
}
