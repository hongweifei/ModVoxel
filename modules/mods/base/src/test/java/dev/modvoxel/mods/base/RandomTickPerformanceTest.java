package dev.modvoxel.mods.base;

import com.sun.management.ThreadMXBean;
import dev.modvoxel.engine.block.BlockRandomTickEvent;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 确定性加载 - 区块刻线束测量随机 - 刻热路径。打印 ms/刻和分配的字节/刻到 ThreadMXBean，因此优化回归在 CI 日志中可见。
 *
 * <p>刻优化工作之前的基线（169 区块，所有部分 0 龄小麦，20 次热身+60 次测量刻）：~56.1 毫秒/刻和~55MB/刻，最初为~4056 事件。优化路径保持在 2 ms/刻和 ~0.1 MB/刻左右；生成的地形基线为 ~0.02 ms/刻和 0 B/刻。</p>
 *
 * <p>测量前充分热身并在每轮开始前触发 GC；满载压力循环读取当前测试线程的 CPU 时间以过滤并行构建调度等待，生成地形循环保留墙钟时间断言，二者均读取 {@code ThreadMXBean#getCurrentThreadAllocatedBytes()} 并对多轮中位数判定。回归阈值保持不变。</p>
 */
class RandomTickPerformanceTest {

    private static final int CHUNK_RADIUS = 6;
    private static final int WARMUP_TICKS = 60;
    private static final int MEASURED_ROUNDS = 5;
    private static final int MEASURED_TICKS_PER_ROUND = 30;
    private static final int TOTAL_MEASURED_TICKS = MEASURED_ROUNDS * MEASURED_TICKS_PER_ROUND;

    @Test
    void measureLoadedChunkRandomTickAndDenseStressLoops() {
        BaseTestHarness harness = BaseTestHarness.boot();
        measureLoaded169ChunkStressLoop(harness);
        measureLoaded169ChunkRandomTickLoop(harness);
    }

    private void measureLoaded169ChunkStressLoop(BaseTestHarness harness) {
        World world = harness.newWorld(4243L);
        for (int chunkX = -CHUNK_RADIUS; chunkX <= CHUNK_RADIUS; chunkX++) {
            for (int chunkZ = -CHUNK_RADIUS; chunkZ <= CHUNK_RADIUS; chunkZ++) {
                var chunk = world.getOrCreateChunk(chunkX, chunkZ);
                var wheat = harness.block("wheat").stateWith(java.util.Map.of("age", 0));
                for (int section = 0; section < chunk.sectionCount(); section++) {
                    chunk.section(section).fill(wheat);
                }
            }
        }
        assertEquals(169, world.loadedChunkCount());
        for (int i = 0; i < WARMUP_TICKS; i++) {
            world.tick(world.currentTick() + 1);
        }
        Measurement measurement = measureTicks(world, true);
        AtomicInteger events = new AtomicInteger();
        var subscription = harness.events.subscribe(BlockRandomTickEvent.class, event -> events.incrementAndGet());
        world.tick(world.currentTick() + 1);
        subscription.unsubscribe();
        System.out.printf(
                "RANDOM_TICK_STRESS chunks=%d sections=%d measuredTicks=%d rounds=%d medianMsPerTick=%.4f medianBytesPerTick=%.1f roundBytesPerTick=%s eventsPerTick=%d%n",
                world.loadedChunkCount(), world.sectionCount(), TOTAL_MEASURED_TICKS, MEASURED_ROUNDS,
                measurement.msPerTick(), measurement.bytesPerTick(),
                Arrays.toString(measurement.roundBytesPerTick()), events.get());
        assertTrue(events.get() > 3000, "stress should dispatch the dense random-tick workload");
        assertTrue(measurement.msPerTick() < 30.0, "stress tick loop should stay bounded");
        assertTrue(measurement.bytesPerTick() < 500_000.0,
                "stress tick loop should not allocate per-event wrappers, median was "
                        + measurement.bytesPerTick());
    }

    private void measureLoaded169ChunkRandomTickLoop(BaseTestHarness harness) {
        World world = harness.newWorld(4242L);
        long loadStart = System.nanoTime();
        for (int chunkX = -CHUNK_RADIUS; chunkX <= CHUNK_RADIUS; chunkX++) {
            for (int chunkZ = -CHUNK_RADIUS; chunkZ <= CHUNK_RADIUS; chunkZ++) {
                world.getOrCreateChunk(chunkX, chunkZ);
            }
        }
        long loadNanos = System.nanoTime() - loadStart;
        assertEquals(169, world.loadedChunkCount());

        for (int i = 0; i < WARMUP_TICKS; i++) {
            world.tick(world.currentTick() + 1);
        }

        Measurement measurement = measureTicks(world, false);

        AtomicInteger events = new AtomicInteger();
        var subscription = harness.events.subscribe(BlockRandomTickEvent.class, event -> events.incrementAndGet());
        world.tick(world.currentTick() + 1);
        subscription.unsubscribe();

        System.out.printf(
                "RANDOM_TICK_GENERATED chunks=%d sections=%d loadMs=%.2f measuredTicks=%d rounds=%d medianMsPerTick=%.4f medianBytesPerTick=%.1f roundBytesPerTick=%s eventsPerTick=%d%n",
                world.loadedChunkCount(),
                world.sectionCount(),
                loadNanos / 1_000_000.0,
                TOTAL_MEASURED_TICKS,
                MEASURED_ROUNDS,
                measurement.msPerTick(),
                measurement.bytesPerTick(),
                Arrays.toString(measurement.roundBytesPerTick()),
                events.get());
        assertTrue(measurement.msPerTick() < 5.0,
                "tick loop should stay well under 5 ms/tick on generated terrain");
        assertTrue(measurement.bytesPerTick() < 100_000.0,
                "empty eligible-section tick loop must not allocate per-section event/terrain structures, median was "
                        + measurement.bytesPerTick());
    }

    private record Measurement(
            double msPerTick, double bytesPerTick, double[] roundBytesPerTick) {
    }

    private static Measurement measureTicks(World world, boolean useCpuTime) {
        ThreadMXBean bean = allocationBean();
        Thread measuringThread = Thread.currentThread();
        double[] roundMsPerTick = new double[MEASURED_ROUNDS];
        double[] roundBytesPerTick = new double[MEASURED_ROUNDS];
        for (int round = 0; round < MEASURED_ROUNDS; round++) {
            System.gc();
            long allocatedBefore = currentThreadAllocatedBytes(bean, measuringThread);
            long start = useCpuTime
                    ? currentThreadCpuNanos(bean, measuringThread)
                    : System.nanoTime();
            for (int tick = 0; tick < MEASURED_TICKS_PER_ROUND; tick++) {
                world.tick(world.currentTick() + 1);
            }
            long elapsed = (useCpuTime
                    ? currentThreadCpuNanos(bean, measuringThread)
                    : System.nanoTime()) - start;
            if (elapsed < 0L) {
                throw new AssertionError("Thread clock moved backwards: " + elapsed);
            }
            long allocated = currentThreadAllocatedBytes(bean, measuringThread) - allocatedBefore;
            if (allocated < 0L) {
                throw new AssertionError("Thread allocation counter moved backwards: " + allocated);
            }
            roundMsPerTick[round] = elapsed / 1_000_000.0 / MEASURED_TICKS_PER_ROUND;
            roundBytesPerTick[round] = allocated / (double) MEASURED_TICKS_PER_ROUND;
        }
        return new Measurement(
                median(roundMsPerTick),
                median(roundBytesPerTick),
                roundBytesPerTick);
    }

    private static ThreadMXBean allocationBean() {
        java.lang.management.ThreadMXBean raw = ManagementFactory.getThreadMXBean();
        if (!(raw instanceof ThreadMXBean bean)) {
            throw new AssertionError("com.sun.management.ThreadMXBean is required for allocation measurement");
        }
        assertTrue(bean.isThreadAllocatedMemorySupported(),
                "current-thread allocation accounting must be supported");
        if (!bean.isThreadAllocatedMemoryEnabled()) {
            bean.setThreadAllocatedMemoryEnabled(true);
        }
        assertTrue(bean.isThreadAllocatedMemoryEnabled(),
                "current-thread allocation accounting must be enabled");
        assertTrue(bean.isThreadCpuTimeSupported(),
                "current-thread CPU time accounting must be supported");
        if (!bean.isThreadCpuTimeEnabled()) {
            bean.setThreadCpuTimeEnabled(true);
        }
        assertTrue(bean.isThreadCpuTimeEnabled(),
                "current-thread CPU time accounting must be enabled");
        return bean;
    }

    private static long currentThreadCpuNanos(ThreadMXBean bean, Thread measuringThread) {
        assertEquals(measuringThread, Thread.currentThread(),
                "CPU time must be read from the thread executing the measured ticks");
        return bean.getCurrentThreadCpuTime();
    }

    private static long currentThreadAllocatedBytes(ThreadMXBean bean, Thread measuringThread) {
        assertEquals(measuringThread, Thread.currentThread(),
                "allocation measurement must read the thread executing the measured ticks");
        return bean.getCurrentThreadAllocatedBytes();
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
