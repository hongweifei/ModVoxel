package dev.modvoxel.mods.base;

import com.sun.management.ThreadMXBean;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 确定性基础-模组区块生成基准。完整生成一轮 13x13 区块网格完成类加载与 JIT 预热，
 * 再以 5 轮独立世界测量完整网格和连续 16 区块稳定窗口；采用当前测试线程 CPU 时间与中位数，
 * 抵抗并行构建的瞬时调度抖动，同时保留每区块分配上限约束。
 */
class ChunkGenerationPerformanceTest {

    private static final int CHUNK_RADIUS = 6;
    private static final int CHUNKS = (CHUNK_RADIUS * 2 + 1) * (CHUNK_RADIUS * 2 + 1);
    private static final int MEASURED_ROUNDS = 5;
    private static final int STABLE_WINDOW_CHUNKS = 16;
    private static final long SEED = 4242L;

    private record RoundMeasurement(
            double avgMsPerChunk,
            double minStableWindowMsPerChunk,
            double bytesPerChunk) {
    }

    @Test
    void measureBaseChunkGenerationWithBiomeSelectionAndFeatures() {
        BaseTestHarness harness = BaseTestHarness.boot();
        ThreadMXBean bean = timingBean();
        World warmup = harness.newWorld(SEED);
        generateChunks(warmup, bean);
        assertEquals(CHUNKS, warmup.loadedChunkCount());
        warmup = null;

        double[] roundAvgMs = new double[MEASURED_ROUNDS];
        double[] roundStableMs = new double[MEASURED_ROUNDS];
        double[] roundBytes = new double[MEASURED_ROUNDS];
        World roundWorld = null;
        for (int round = 0; round < MEASURED_ROUNDS; round++) {
            roundWorld = null;
            System.gc();
            roundWorld = harness.newWorld(SEED);
            RoundMeasurement measurement = measureRound(roundWorld, bean);
            roundAvgMs[round] = measurement.avgMsPerChunk();
            roundStableMs[round] = measurement.minStableWindowMsPerChunk();
            roundBytes[round] = measurement.bytesPerChunk();
        }

        double medianAvgMs = median(roundAvgMs);
        double medianStableMs = median(roundStableMs);
        double medianBytes = median(roundBytes);
        System.out.printf(
                "CHUNK_GEN_BENCHMARK chunks=%d rounds=%d warmupChunks=%d "
                        + "medianMsPerChunk=%.4f minStableWindowMsPerChunk=%.4f "
                        + "medianBytesPerChunk=%.1f roundMs=%s roundBytes=%s%n",
                CHUNKS, MEASURED_ROUNDS, CHUNKS, medianAvgMs, medianStableMs, medianBytes,
                Arrays.toString(roundAvgMs), Arrays.toString(roundBytes));
        assertTrue(medianAvgMs < 20.0,
                "chunk generation median round average should remain under 20 ms/chunk, was "
                        + medianAvgMs);
        assertTrue(medianStableMs < 20.0,
                "chunk generation median minimum stable 16-chunk window should remain under "
                        + "20 ms/chunk, was " + medianStableMs);
        assertTrue(medianBytes < 150_000.0,
                "chunk generation should stay below the per-chunk allocation regression guard, was "
                        + medianBytes);

        for (int chunkX = -CHUNK_RADIUS; chunkX <= CHUNK_RADIUS; chunkX++) {
            for (int chunkZ = -CHUNK_RADIUS; chunkZ <= CHUNK_RADIUS; chunkZ++) {
                roundWorld.snapshotLoadedChunk(chunkX, chunkZ);
            }
        }
        int snapshotRounds = 20;
        long snapshotBefore = bean.getCurrentThreadAllocatedBytes();
        long snapshotStart = System.nanoTime();
        for (int round = 0; round < snapshotRounds; round++) {
            for (int chunkX = -CHUNK_RADIUS; chunkX <= CHUNK_RADIUS; chunkX++) {
                for (int chunkZ = -CHUNK_RADIUS; chunkZ <= CHUNK_RADIUS; chunkZ++) {
                    roundWorld.snapshotLoadedChunk(chunkX, chunkZ);
                }
            }
        }
        long snapshotElapsed = System.nanoTime() - snapshotStart;
        long snapshotAllocated = bean.getCurrentThreadAllocatedBytes() - snapshotBefore;
        int snapshots = CHUNKS * snapshotRounds;
        System.out.printf(
                "CHUNK_SNAPSHOT_BENCHMARK snapshots=%d avgMsPerSnapshot=%.4f avgBytesPerSnapshot=%.1f%n",
                snapshots,
                snapshotElapsed / 1_000_000.0 / snapshots,
                snapshotAllocated / (double) snapshots);
        assertTrue(snapshotAllocated / (double) snapshots < 50_000.0,
                "immutable chunk snapshot capture should stay below the meshing-data allocation guard");
    }

    private static RoundMeasurement measureRound(World world, ThreadMXBean bean) {
        long allocatedBefore = bean.getCurrentThreadAllocatedBytes();
        long start = bean.getCurrentThreadCpuTime();
        long[] chunkNanos = generateChunks(world, bean);
        long elapsed = bean.getCurrentThreadCpuTime() - start;
        if (elapsed < 0L) {
            throw new AssertionError("Thread CPU time moved backwards: " + elapsed);
        }
        long allocated = bean.getCurrentThreadAllocatedBytes() - allocatedBefore;
        if (allocated < 0L) {
            throw new AssertionError("Thread allocation counter moved backwards: " + allocated);
        }
        assertEquals(CHUNKS, world.loadedChunkCount());
        return new RoundMeasurement(
                elapsed / 1_000_000.0 / CHUNKS,
                minimumWindowMsPerChunk(chunkNanos, STABLE_WINDOW_CHUNKS),
                allocated / (double) CHUNKS);
    }

    private static long[] generateChunks(World world, ThreadMXBean bean) {
        long[] chunkNanos = new long[CHUNKS];
        int index = 0;
        for (int chunkX = -CHUNK_RADIUS; chunkX <= CHUNK_RADIUS; chunkX++) {
            for (int chunkZ = -CHUNK_RADIUS; chunkZ <= CHUNK_RADIUS; chunkZ++) {
                long start = bean.getCurrentThreadCpuTime();
                world.getOrCreateChunk(chunkX, chunkZ);
                chunkNanos[index++] = Math.max(0L, bean.getCurrentThreadCpuTime() - start);
            }
        }
        return chunkNanos;
    }

    private static ThreadMXBean timingBean() {
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        assertTrue(bean.isThreadCpuTimeSupported(), "current-thread CPU time must be supported");
        if (!bean.isThreadCpuTimeEnabled()) {
            bean.setThreadCpuTimeEnabled(true);
        }
        assertTrue(bean.isThreadCpuTimeEnabled(), "current-thread CPU time must be enabled");
        assertTrue(bean.isThreadAllocatedMemorySupported(),
                "current-thread allocation accounting must be supported");
        if (!bean.isThreadAllocatedMemoryEnabled()) {
            bean.setThreadAllocatedMemoryEnabled(true);
        }
        assertTrue(bean.isThreadAllocatedMemoryEnabled(),
                "current-thread allocation accounting must be enabled");
        return bean;
    }

    private static double minimumWindowMsPerChunk(long[] samples, int window) {
        if (window < 1 || window > samples.length) {
            throw new IllegalArgumentException("Invalid stable window " + window);
        }
        long sum = 0L;
        for (int index = 0; index < window; index++) {
            sum += samples[index];
        }
        long minimum = sum;
        for (int index = window; index < samples.length; index++) {
            sum += samples[index] - samples[index - window];
            minimum = Math.min(minimum, sum);
        }
        return minimum / 1_000_000.0 / window;
    }

    private static double median(double[] samples) {
        double[] sorted = samples.clone();
        Arrays.sort(sorted);
        int middle = sorted.length / 2;
        if ((sorted.length & 1) == 1) {
            return sorted[middle];
        }
        return (sorted[middle - 1] + sorted[middle]) / 2.0;
    }
}
