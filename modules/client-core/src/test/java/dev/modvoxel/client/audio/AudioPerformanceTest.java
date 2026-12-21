package dev.modvoxel.client.audio;

import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.sound.AudioSettings;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.client.ui.UiSound;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证游戏/渲染线程音频契约：热门游戏/UI 触发器和监听器更新不执行合成，不进行缓存查找，不进行锁定，也不进行每次调用分配；它们只填充池命令并将它们排入无锁队列。帧延迟是在几个稳定的状态轮中采样的，并用中位数/p95 进行汇总，因此一个 OS 调度程序或 GC 暂停不能剥落 CI，而持续回归和重复峰值仍然失败。分配样本是在适合
 * 256-槽位命令池的有界批次中获取的，并在样本之间排出，因此每个热调用都会执行真正的排队路径，而不会丢弃命令。
 */
class AudioPerformanceTest {

    private static final int ROUNDS = 5;
    private static final int FRAMES_PER_ROUND = 200;
    private static final int WARMUP_ITERATIONS = 50;
    private static final int ALLOCATION_ITERATIONS = 5_000;
    private static final int ALLOCATION_BATCH_ITERATIONS = 50;
    private static final int RAW_CALLS_PER_ALLOCATION_ITERATION = 3;
    private static final long WAIT_TIMEOUT_MILLIS = 15_000L;

    private static final class PacerSink implements AudioSink {
        final AtomicInteger blocks = new AtomicInteger();
        volatile boolean closed;

        @Override
        public int channels() {
            return 2;
        }

        @Override
        public void write(short[] interleavedStereo, int frames) {
            blocks.incrementAndGet();
            try {
                Thread.sleep(3L);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    @Test
    void hotPlayPathIsAllocationFreeAndCheapOnGameThread() throws InterruptedException {
        TestWorld testWorld = TestWorld.create();
        World world = testWorld.newWorld();
        BlockPos pos = new BlockPos(2, 3, 4);
        PacerSink sink = new PacerSink();
        AudioEngine engine = new AudioEngine(new SoundBank(), AudioSettings.DEFAULT, sink, 48_000, 512)
                .setPrewarmEnabled(false)
                .setThreadPriority(Thread.NORM_PRIORITY);
        engine.start();
        assertTrue(engine.awaitOutputReady(WAIT_TIMEOUT_MILLIS),
                "audio thread did not become ready: " + state(engine));
        assertTrue(engine.awaitFirstBlock(WAIT_TIMEOUT_MILLIS),
                "audio thread did not start: " + state(engine));

        GameplaySoundSink sounds = new GameplaySoundSink(engine, world);
        // 温暖缓存（材质分类，声音 ID 缓存，类加载，JIT）并让
        // 音频线程在计时之前合成测量循环使用的每个提示。
        long warmupRawBefore = engine.resolvedRawPlays();
        for (int index = 0; index < WARMUP_ITERATIONS; index++) {
            sounds.blockBreak(pos, testWorld.stone.defaultState());
            sounds.blockStep(pos, testWorld.stone.defaultState(), false);
            sounds.blockPlace(pos, testWorld.stone.defaultState());
            sounds.ui(UiSound.PRESS);
            sounds.ui(UiSound.HOVER);
            engine.updateListener(1.0, 2.0, 3.0, 0.0, 0.0, -1.0);
        }
        long warmupRaw = (long) WARMUP_ITERATIONS * 5L;
        awaitRawResolved(engine, warmupRawBefore + warmupRaw, "warmup");
        assertTrue(engine.pendingDropped() == 0L,
                "warmup dropped " + engine.pendingDropped() + " commands before pacing started");
        long generatedBefore = engine.bank().generatedCount();
        long droppedBefore = engine.pendingDropped();

        long[] frameNanos = new long[FRAMES_PER_ROUND];
        double[] roundAvgUs = new double[ROUNDS];
        double[] roundP95Us = new double[ROUNDS];
        double[] roundP99Us = new double[ROUNDS];
        double[] roundMaxUs = new double[ROUNDS];
        for (int round = 0; round < ROUNDS; round++) {
            long rawBefore = engine.resolvedRawPlays();
            long sumNanos = 0L;
            for (int frame = 0; frame < FRAMES_PER_ROUND; frame++) {
                long start = System.nanoTime();
                double px = 1.0 + (frame % 7) * 0.01;
                engine.updateListener(px, 2.0, 3.0, Math.sin(frame * 0.01), 0.0, -1.0);
                sounds.blockStep(pos, testWorld.stone.defaultState(), frame % 2 == 1);
                if ((frame & 15) == 0) {
                    sounds.blockBreak(pos, testWorld.stone.defaultState());
                    sounds.ui(UiSound.HOVER);
                }
                long elapsed = System.nanoTime() - start;
                frameNanos[frame] = elapsed;
                sumNanos += elapsed;
            }
            long expectedRaw = FRAMES_PER_ROUND + (long) ((FRAMES_PER_ROUND + 15) / 16) * 2L;
            awaitRawResolved(engine, rawBefore + expectedRaw, "measured round " + round);
            Arrays.sort(frameNanos);
            roundAvgUs[round] = sumNanos / 1000.0 / FRAMES_PER_ROUND;
            roundP95Us[round] = percentileUs(frameNanos, 0.95);
            roundP99Us[round] = percentileUs(frameNanos, 0.99);
            roundMaxUs[round] = frameNanos[FRAMES_PER_ROUND - 1] / 1000.0;
        }
        assertTrue(engine.pendingDropped() == droppedBefore,
                "measured hot path dropped " + (engine.pendingDropped() - droppedBefore) + " commands");
        assertTrue(engine.bank().generatedCount() == generatedBefore,
                "steady-state hot path synthesized new buffers");

        // 分配检查超过 20,000 个热调用，以 50 次迭代为批次进行测量
        // （200 个调用，每个调用 150 个原始命令）因此每个批次适合 256-槽位池。排水
        // 发生在每个分配样本之外，并且不允许批量删除命令。
        com.sun.management.ThreadMXBean bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long threadId = Thread.currentThread().threadId();
        long allocatedBytes = 0L;
        int allocationBatches = 0;
        for (int batchStart = 0; batchStart < ALLOCATION_ITERATIONS;
                batchStart += ALLOCATION_BATCH_ITERATIONS) {
            long rawBefore = engine.resolvedRawPlays();
            int batchIterations = Math.min(ALLOCATION_BATCH_ITERATIONS,
                    ALLOCATION_ITERATIONS - batchStart);
            long allocatedBefore = bean.getThreadAllocatedBytes(threadId);
            for (int offset = 0; offset < batchIterations; offset++) {
                int index = batchStart + offset;
                sounds.blockBreak(pos, testWorld.stone.defaultState());
                sounds.blockStep(pos, testWorld.stone.defaultState(), index % 2 == 1);
                sounds.ui(UiSound.HOVER);
                engine.updateListener(1.0 + index * 0.001, 2.0, 3.0, 0.0, 0.0, -1.0);
            }
            long allocatedAfter = bean.getThreadAllocatedBytes(threadId);
            allocatedBytes += allocatedAfter - allocatedBefore;
            long expectedRaw = (long) batchIterations * RAW_CALLS_PER_ALLOCATION_ITERATION;
            awaitRawResolved(engine, rawBefore + expectedRaw, "allocation batch " + allocationBatches);
            allocationBatches++;
        }
        assertTrue(engine.pendingDropped() == 0L,
                "allocation batches dropped " + engine.pendingDropped() + " commands");
        assertTrue(engine.pendingDropped() == droppedBefore,
                "allocation batches changed dropped count to " + engine.pendingDropped());
        assertTrue(engine.bank().generatedCount() == generatedBefore,
                "allocation batches synthesized new buffers");

        double medianAvgUs = median(roundAvgUs);
        double medianP95Us = median(roundP95Us);
        double medianP99Us = median(roundP99Us);
        double worstMaxUs = 0.0;
        for (double value : roundMaxUs) {
            worstMaxUs = Math.max(worstMaxUs, value);
        }
        System.out.printf(java.util.Locale.ROOT,
                "AUDIO-PERF gameThread rounds=%d framesPerRound=%d totalFrames=%d"
                        + " allocationBatches=%d medianAvgAudioGameThreadUs=%.3f"
                        + " medianP95AudioGameThreadUs=%.3f medianP99AudioGameThreadUs=%.3f"
                        + " worstMaxAudioGameThreadUs=%.3f allocatedBytesOver20kCalls=%d"
                        + " bytesPerHotCall=%.4f pendingDropped=%d resolvedPlays=%d sinkBlocks=%d%n",
                ROUNDS, FRAMES_PER_ROUND, (long) ROUNDS * FRAMES_PER_ROUND, allocationBatches,
                medianAvgUs, medianP95Us, medianP99Us, worstMaxUs,
                allocatedBytes, allocatedBytes / 20_000.0, engine.pendingDropped(),
                engine.resolvedPlays(), sink.blocks.get());
        // 目标 <= 0.2 毫秒/帧；在稳定状态轮中断言中位数和 p95。
        assertTrue(medianAvgUs < 200.0,
                "game-thread audio cost too high: " + medianAvgUs + " us/frame");
        assertTrue(medianP95Us < 1000.0,
                "game-thread audio p95 spike: " + medianP95Us + " us");
        assertTrue(allocatedBytes < 8L * 1024L,
                "hot path allocated on game thread: " + allocatedBytes + " bytes over 20k calls");

        assertTrue(engine.closeAndAwait(WAIT_TIMEOUT_MILLIS), "audio thread did not stop promptly");
        assertTrue(sink.closed || engine.isFailed(), "sink should be closed by audio thread");
    }

    private static void awaitRawResolved(AudioEngine engine, long target, String phase)
            throws InterruptedException {
        boolean drained = engine.awaitRawResolved(target, WAIT_TIMEOUT_MILLIS);
        assertTrue(drained,
                "audio thread did not drain " + phase + " commands: resolved="
                        + engine.resolvedRawPlays() + " target=" + target + " " + state(engine));
    }

    private static String state(AudioEngine engine) {
        return "running=" + engine.isRunning() + " failed=" + engine.isFailed()
                + " reason='" + engine.failureReason() + "'";
    }

    private static double percentileUs(long[] sorted, double fraction) {
        int index = (int) Math.ceil(sorted.length * fraction) - 1;
        if (index < 0) {
            index = 0;
        } else if (index >= sorted.length) {
            index = sorted.length - 1;
        }
        return sorted[index] / 1000.0;
    }

    private static double median(double[] values) {
        double[] copy = Arrays.copyOf(values, values.length);
        Arrays.sort(copy);
        return copy[copy.length / 2];
    }
}
