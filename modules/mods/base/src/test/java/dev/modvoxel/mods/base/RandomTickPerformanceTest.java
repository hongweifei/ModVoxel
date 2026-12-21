package dev.modvoxel.mods.base;

import com.sun.management.ThreadMXBean;
import dev.modvoxel.engine.block.BlockRandomTickEvent;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 确定性加载 - 区块刻线束测量随机 - 刻热路径。打印 ms/刻和分配的字节/刻到 ThreadMXBean，因此优化回归在 CI 日志中可见。
 *
 * <p>刻优化工作之前的基线（169 区块，所有部分 0 龄小麦，20 次热身+60 次测量刻）：~56.1 毫秒/刻和~55MB/刻，最初为~4056 事件。优化路径保持在 2 ms/刻和 ~0.1 MB/刻左右；生成的地形基线为 ~0.02 ms/刻和 0 B/刻。</p>
 */
class RandomTickPerformanceTest {

    private static final int CHUNK_RADIUS = 6;
    private static final int WARMUP_TICKS = 20;
    private static final int MEASURED_TICKS = 60;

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
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long allocatedBefore = bean.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        for (int i = 0; i < MEASURED_TICKS; i++) {
            world.tick(world.currentTick() + 1);
        }
        long elapsed = System.nanoTime() - start;
        long allocated = bean.getCurrentThreadAllocatedBytes() - allocatedBefore;
        AtomicInteger events = new AtomicInteger();
        var subscription = harness.events.subscribe(BlockRandomTickEvent.class, event -> events.incrementAndGet());
        world.tick(world.currentTick() + 1);
        subscription.unsubscribe();
        double msPerTick = elapsed / 1_000_000.0 / MEASURED_TICKS;
        double bytesPerTick = allocated / (double) MEASURED_TICKS;
        System.out.printf(
                "RANDOM_TICK_STRESS chunks=%d sections=%d measuredTicks=%d avgMsPerTick=%.4f avgBytesPerTick=%.1f eventsPerTick=%d%n",
                world.loadedChunkCount(), world.sectionCount(), MEASURED_TICKS, msPerTick, bytesPerTick, events.get());
        assertTrue(events.get() > 3000, "stress should dispatch the dense random-tick workload");
        assertTrue(msPerTick < 30.0, "stress tick loop should stay bounded");
        assertTrue(bytesPerTick < 500_000.0, "stress tick loop should not allocate per-event wrappers");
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

        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long allocatedBefore = bean.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        for (int i = 0; i < MEASURED_TICKS; i++) {
            world.tick(world.currentTick() + 1);
        }
        long elapsed = System.nanoTime() - start;
        long allocated = bean.getCurrentThreadAllocatedBytes() - allocatedBefore;

        AtomicInteger events = new AtomicInteger();
        var subscription = harness.events.subscribe(BlockRandomTickEvent.class, event -> events.incrementAndGet());
        world.tick(world.currentTick() + 1);
        subscription.unsubscribe();

        double msPerTick = elapsed / 1_000_000.0 / MEASURED_TICKS;
        double bytesPerTick = allocated / (double) MEASURED_TICKS;
        System.out.printf(
                "RANDOM_TICK_GENERATED chunks=%d sections=%d loadMs=%.2f measuredTicks=%d avgMsPerTick=%.4f avgBytesPerTick=%.1f eventsPerTick=%d%n",
                world.loadedChunkCount(),
                world.sectionCount(),
                loadNanos / 1_000_000.0,
                MEASURED_TICKS,
                msPerTick,
                bytesPerTick,
                events.get());
        assertTrue(msPerTick < 5.0, "tick loop should stay well under 5 ms/tick on generated terrain");
        assertTrue(bytesPerTick < 100_000.0,
                "empty eligible-section tick loop must not allocate per-section event/terrain structures, was "
                        + bytesPerTick);
    }
}
