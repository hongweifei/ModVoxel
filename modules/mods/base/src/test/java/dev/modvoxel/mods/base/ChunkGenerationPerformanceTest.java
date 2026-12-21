package dev.modvoxel.mods.base;

import com.sun.management.ThreadMXBean;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 确定性基础-模组区块生成基准。生成 13x13 区块网格，并报告每个生成的区块到 ThreadMXBean 经过的毫秒数和分配的字节数。
 */
class ChunkGenerationPerformanceTest {

    private static final int WARMUP_RADIUS = 2;
    private static final int CHUNK_RADIUS = 6;

    @Test
    void measureBaseChunkGenerationWithBiomeSelectionAndFeatures() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World warmup = harness.newWorld(4242L);
        for (int chunkX = -WARMUP_RADIUS; chunkX <= WARMUP_RADIUS; chunkX++) {
            for (int chunkZ = -WARMUP_RADIUS; chunkZ <= WARMUP_RADIUS; chunkZ++) {
                warmup.getOrCreateChunk(chunkX, chunkZ);
            }
        }

        World world = harness.newWorld(4242L);
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long allocatedBefore = bean.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        for (int chunkX = -CHUNK_RADIUS; chunkX <= CHUNK_RADIUS; chunkX++) {
            for (int chunkZ = -CHUNK_RADIUS; chunkZ <= CHUNK_RADIUS; chunkZ++) {
                world.getOrCreateChunk(chunkX, chunkZ);
            }
        }
        long elapsed = System.nanoTime() - start;
        long allocated = bean.getCurrentThreadAllocatedBytes() - allocatedBefore;

        int chunks = (CHUNK_RADIUS * 2 + 1) * (CHUNK_RADIUS * 2 + 1);
        assertEquals(chunks, world.loadedChunkCount());
        double msPerChunk = elapsed / 1_000_000.0 / chunks;
        double bytesPerChunk = allocated / (double) chunks;
        System.out.printf(
                "CHUNK_GEN_BENCHMARK chunks=%d avgMsPerChunk=%.4f avgBytesPerChunk=%.1f%n",
                chunks, msPerChunk, bytesPerChunk);
        assertTrue(msPerChunk < 20.0, "chunk generation should remain under 20 ms/chunk");
        assertTrue(bytesPerChunk < 150_000.0,
                "chunk generation should stay below the per-chunk allocation regression guard");

        for (int chunkX = -CHUNK_RADIUS; chunkX <= CHUNK_RADIUS; chunkX++) {
            for (int chunkZ = -CHUNK_RADIUS; chunkZ <= CHUNK_RADIUS; chunkZ++) {
                world.snapshotLoadedChunk(chunkX, chunkZ);
            }
        }
        int snapshotRounds = 20;
        long snapshotBefore = bean.getCurrentThreadAllocatedBytes();
        long snapshotStart = System.nanoTime();
        for (int round = 0; round < snapshotRounds; round++) {
            for (int chunkX = -CHUNK_RADIUS; chunkX <= CHUNK_RADIUS; chunkX++) {
                for (int chunkZ = -CHUNK_RADIUS; chunkZ <= CHUNK_RADIUS; chunkZ++) {
                    world.snapshotLoadedChunk(chunkX, chunkZ);
                }
            }
        }
        long snapshotElapsed = System.nanoTime() - snapshotStart;
        long snapshotAllocated = bean.getCurrentThreadAllocatedBytes() - snapshotBefore;
        int snapshots = chunks * snapshotRounds;
        System.out.printf(
                "CHUNK_SNAPSHOT_BENCHMARK snapshots=%d avgMsPerSnapshot=%.4f avgBytesPerSnapshot=%.1f%n",
                snapshots,
                snapshotElapsed / 1_000_000.0 / snapshots,
                snapshotAllocated / (double) snapshots);
        assertTrue(snapshotAllocated / (double) snapshots < 50_000.0,
                "immutable chunk snapshot capture should stay below the meshing-data allocation guard");
    }
}
