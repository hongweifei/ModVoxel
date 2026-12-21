package dev.modvoxel.android.audio;

import dev.modvoxel.api.sound.AudioSettings;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.AudioEngine;
import dev.modvoxel.client.audio.AudioSink;
import dev.modvoxel.client.audio.SoundBank;
import dev.modvoxel.client.audio.SoundIds;
import dev.modvoxel.client.audio.synth.MaterialKind;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JVM 游戏基准/GL-Android GameRenderer
 * 使用的线程音频更新路径。将音频 ON（节奏为输出端的线程引擎）与音频 OFF（无音频呼叫）进行比较。运行分为校准的热身批次和稳定状态轮；使用中位数和 p95 帧延迟，因此单个
 * OS/GC 暂停不会剥落 CI，同时重复的热路径回归仍然会失败。
 */
class AndroidAudioPerformanceTest {

    private static final int WARMUP_BATCHES = 3;
    private static final int WARMUP_BATCH_FRAMES = 200;
    private static final int ROUNDS = 5;
    private static final int FRAMES_PER_ROUND = 2_000;
    private static final long WAIT_TIMEOUT_MILLIS = 15_000L;

    private static final class PacingSink implements AudioSink {
        @Override
        public int channels() {
            return 2;
        }

        @Override
        public void write(short[] interleavedStereo, int frames) {
            try {
                Thread.sleep(2L);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }

        @Override
        public void close() {
        }
    }

    @Test
    void gameThreadAudioCostIsNegligibleComparedToAudioOff() throws InterruptedException {
        PacingSink sink = new PacingSink();
        long initStart = System.nanoTime();
        AudioEngine engine = new AudioEngine(new SoundBank(), AudioSettings.DEFAULT, sink, 48_000, 512)
                .setLowMemoryProfile(true)
                .setPrewarmEnabled(false)
                .setThreadPriority(Thread.NORM_PRIORITY);
        engine.start();
        double initMs = (System.nanoTime() - initStart) / 1_000_000.0;
        assertTrue(initMs < 150.0, "async audio init blocked caller for " + initMs + " ms");
        assertTrue(engine.awaitOutputReady(WAIT_TIMEOUT_MILLIS),
                "audio thread did not become ready: " + state(engine));
        assertTrue(engine.awaitFirstBlock(WAIT_TIMEOUT_MILLIS),
                "audio thread did not start: " + state(engine));
        // Android 默认为低内存配置：<= 6 MiB LRU 缓存、32-声部上限、有界预热。
        assertTrue(engine.lowMemoryProfile());
        assertTrue(engine.bank().maxCacheBytes() <= 6L * 1024L * 1024L);
        assertEquals(AudioEngine.LOW_MEMORY_MAX_VOICES, engine.settings().maxVoices());

        // 使用相同的稳定位置种子 GameplaySoundSink 导出重复事件在
        // 音频块位置。每帧改变种子将强制音频线程进行合成
        // 每事件分配一个新的 PCM 缓冲区，测量合成/GC 负载，不测游戏线程成本。
        long stepSeed = 0x5EED_1234L;
        long uiSeed = 0xCAFE_5678L;

        double sinkAccum = 0.0;
        // OFF 基线：仅每帧监听器数学/无操作工作，经过预热然后分轮采样。
        for (int frame = 0; frame < 1_000; frame++) {
            double yaw = Math.toRadians(frame * 0.01);
            double pitch = Math.toRadians(10.0);
            double cos = Math.cos(pitch);
            sinkAccum += -Math.sin(yaw) * cos + Math.sin(pitch) - Math.cos(yaw) * cos;
        }
        double[] offRoundAvgUs = new double[ROUNDS];
        for (int round = 0; round < ROUNDS; round++) {
            long offStart = System.nanoTime();
            for (int frame = 0; frame < FRAMES_PER_ROUND; frame++) {
                double yaw = Math.toRadians(frame * 0.01);
                double pitch = Math.toRadians(10.0);
                double cos = Math.cos(pitch);
                sinkAccum += -Math.sin(yaw) * cos + Math.sin(pitch) - Math.cos(yaw) * cos;
            }
            offRoundAvgUs[round] = (System.nanoTime() - offStart) / 1000.0 / FRAMES_PER_ROUND;
        }
        double offUs = median(offRoundAvgUs);

        // 校准的预热批次：触摸类、编译热路径并让音频线程
        // 在计时之前解决每个提示。每个批次都适合 256-槽位原始命令池，并且是
        // 在下一批之前耗尽，因此预热本身永远不会使队列饱和。
        for (int batch = 0; batch < WARMUP_BATCHES; batch++) {
            long rawBefore = engine.resolvedRawPlays();
            for (int frame = 0; frame < WARMUP_BATCH_FRAMES; frame++) {
                double yaw = Math.toRadians(frame * 0.01);
                double pitch = Math.toRadians(10.0);
                double cos = Math.cos(pitch);
                engine.updateListener(1.0, 2.0, 3.0, -Math.sin(yaw) * cos, Math.sin(pitch), -Math.cos(yaw) * cos);
                engine.playSpatial(SoundIds.material(MaterialKind.STONE, "step"), SoundCategory.BLOCK,
                        2.5, 3.5, 4.5, 0.45f, 1.0f, 16.0f, 0, 3, stepSeed);
                if ((frame % 180) == 0) {
                    engine.playGlobal(SoundIds.UI_CLICK, SoundCategory.UI, 0.6f, 1.0f, 0, 4, uiSeed);
                }
            }
            long expectedRaw = WARMUP_BATCH_FRAMES + (long) ((WARMUP_BATCH_FRAMES + 179) / 180);
            awaitRawResolved(engine, rawBefore + expectedRaw, "warmup batch " + batch);
        }
        long generatedBefore = engine.bank().generatedCount();
        assertTrue(generatedBefore >= 2L, "warmup did not resolve the step and UI cues");
        assertEquals(0L, engine.pendingDropped(), "warmup dropped audio commands");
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
                long frameStart = System.nanoTime();
                double yaw = Math.toRadians(frame * 0.01);
                double pitch = Math.toRadians(10.0);
                double cos = Math.cos(pitch);
                engine.updateListener(1.0, 2.0, 3.0, -Math.sin(yaw) * cos, Math.sin(pitch), -Math.cos(yaw) * cos);
                if ((frame % 12) == 0) {
                    engine.playSpatial(SoundIds.material(MaterialKind.STONE, "step"), SoundCategory.BLOCK,
                            2.5, 3.5, 4.5, 0.45f, 1.0f, 16.0f, 0, 3, stepSeed);
                }
                if ((frame % 180) == 0) {
                    engine.playGlobal(SoundIds.UI_CLICK, SoundCategory.UI, 0.6f, 1.0f, 0, 4, uiSeed);
                }
                long elapsed = System.nanoTime() - frameStart;
                frameNanos[frame] = elapsed;
                sumNanos += elapsed;
            }
            long expectedRaw = (long) ((FRAMES_PER_ROUND + 11) / 12)
                    + (long) ((FRAMES_PER_ROUND + 179) / 180);
            awaitRawResolved(engine, rawBefore + expectedRaw, "measured round " + round);
            Arrays.sort(frameNanos);
            roundAvgUs[round] = sumNanos / 1000.0 / FRAMES_PER_ROUND;
            roundP95Us[round] = percentileUs(frameNanos, 0.95);
            roundP99Us[round] = percentileUs(frameNanos, 0.99);
            roundMaxUs[round] = frameNanos[FRAMES_PER_ROUND - 1] / 1000.0;
        }
        assertEquals(generatedBefore, engine.bank().generatedCount(),
                "steady-state measurement must reuse cached cues, not synthesize new buffers");
        assertEquals(droppedBefore, engine.pendingDropped(),
                "measured hot path changed dropped command count");
        assertEquals(0L, engine.pendingDropped(),
                "steady-state measured hot path dropped audio commands");
        double onUs = median(roundAvgUs);
        double p95Us = median(roundP95Us);
        double p99Us = median(roundP99Us);
        double worstMaxUs = 0.0;
        for (double value : roundMaxUs) {
            worstMaxUs = Math.max(worstMaxUs, value);
        }
        System.out.printf(java.util.Locale.ROOT,
                "ANDROID-AUDIO-PERF rounds=%d framesPerRound=%d totalFrames=%d initMs=%.3f"
                        + " profile=low-memory cacheMaxMB=%.1f maxVoices=%d"
                        + " audioOffUsPerFrame=%.4f audioOnUsPerFrame=%.4f deltaUsPerFrame=%.4f"
                        + " p95FrameUs=%.3f p99FrameUs=%.3f worstMaxFrameUs=%.3f"
                        + " pendingDropped=%d%n",
                ROUNDS, FRAMES_PER_ROUND, (long) ROUNDS * FRAMES_PER_ROUND, initMs,
                engine.bank().maxCacheBytes() / (1024.0 * 1024.0), engine.settings().maxVoices(),
                offUs, onUs, onUs - offUs, p95Us, p99Us, worstMaxUs, engine.pendingDropped());
        assertTrue(onUs < 200.0, "audio ON game-thread cost too high: " + onUs + " us/frame");
        assertTrue(p95Us < 1000.0, "audio ON game-thread p95 spike: " + p95Us + " us");
        assertTrue(engine.closeAndAwait(WAIT_TIMEOUT_MILLIS), "audio thread did not stop promptly");
        assertTrue(sinkAccum != 0.0);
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
