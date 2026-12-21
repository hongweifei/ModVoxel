package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/**
 * 有界短提示的低优先级背景预热。在可配置的延迟后启动，仅解析 {@link PrewarmCatalog#shortHotCues()}，在物品之间短暂休眠，并在条目/字节预算或关闭时停止。它永远不会预热长循环，也永远不会音频块音频线程。
 */
final class AudioWarmup {

    private final SoundBank bank;
    private final AudioMixer mixer;
    private final AtomicBoolean running;
    private final AtomicBoolean closed;
    private final AtomicLong prewarmedCount;
    private final LongSupplier delayMillis;
    private final IntSupplier maxEntries;
    private final LongSupplier maxBytes;
    private volatile int priority;
    private final Runnable onPrewarmed;
    private volatile Thread thread;

    AudioWarmup(SoundBank bank, AudioMixer mixer, AtomicBoolean running, AtomicBoolean closed,
            AtomicLong prewarmedCount, LongSupplier delayMillis, IntSupplier maxEntries, LongSupplier maxBytes,
            int priority, Runnable onPrewarmed) {
        this.bank = bank;
        this.mixer = mixer;
        this.running = running;
        this.closed = closed;
        this.prewarmedCount = prewarmedCount;
        this.delayMillis = delayMillis;
        this.maxEntries = maxEntries;
        this.maxBytes = maxBytes;
        this.priority = priority;
        this.onPrewarmed = onPrewarmed;
    }

    void start() {
        Thread worker = new Thread(this::warmupLoop, "ModVoxel-AudioWarmup");
        worker.setDaemon(true);
        worker.setPriority(priority);
        thread = worker;
        worker.start();
    }

    private void warmupLoop() {
        long delayNanos = delayMillis.getAsLong() * 1_000_000L;
        long deadline = System.nanoTime() + delayNanos;
        while (!closed.get() && running.get()) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0L) {
                break;
            }
            try {
                Thread.sleep(Math.min(50L, Math.max(1L, remaining / 1_000_000L)));
            } catch (InterruptedException interrupted) {
                return;
            }
        }
        if (closed.get() || !running.get()) {
            return;
        }
        List<ResourceLocation> ids = PrewarmCatalog.shortHotCues();
        int generated = 0;
        int rate = mixer.sampleRate();
        int entryLimit = maxEntries.getAsInt();
        long startBytes = bank.cacheBytes();
        long byteCeiling = Math.min(bank.maxCacheBytes(), startBytes + maxBytes.getAsLong());
        for (ResourceLocation id : ids) {
            if (closed.get() || !running.get()) {
                return;
            }
            if (generated >= entryLimit || bank.cacheBytes() >= byteCeiling) {
                return;
            }
            long before = bank.generatedCount();
            bank.resolve(id, rate, 0L);
            if (bank.generatedCount() != before) {
                generated++;
                prewarmedCount.incrementAndGet();
                onPrewarmed.run();
            }
            // 产量在物品之间，因此预热仅占一个核心的一小部分（适合移动设备）。
            try {
                Thread.sleep(6L);
            } catch (InterruptedException interrupted) {
                return;
            }
        }
    }

    void interrupt() {
        Thread worker = thread;
        if (worker != null) {
            worker.interrupt();
        }
    }

    void setPriority(int newPriority) {
        priority = newPriority;
        Thread worker = thread;
        if (worker != null) {
            worker.setPriority(newPriority);
        }
    }

    boolean isAlive() {
        Thread worker = thread;
        return worker != null && worker.isAlive();
    }

    void join(long timeoutMillis) {
        Thread worker = thread;
        if (worker == null || worker == Thread.currentThread() || !worker.isAlive()) {
            return;
        }
        try {
            worker.join(Math.max(1L, timeoutMillis));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
