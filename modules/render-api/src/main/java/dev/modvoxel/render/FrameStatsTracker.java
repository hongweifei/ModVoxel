package dev.modvoxel.render;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.Optional;

/**
 * {@link FrameStats} 的滚动窗口累加器。保留最新的 {@code windowSize} 样本。不是线程安全的；用于渲染线程。
 */
public final class FrameStatsTracker {

    private final int windowSize;
    private final Deque<FrameStats> samples = new ArrayDeque<>();
    private long totalCpuNanos;
    private long totalGpuNanos;

    public FrameStatsTracker(int windowSize) {
        if (windowSize < 1 || windowSize > 10_000) {
            throw new IllegalArgumentException("windowSize must be in [1, 10000]");
        }
        this.windowSize = windowSize;
    }

    public void add(FrameStats stats) {
        Objects.requireNonNull(stats, "stats");
        samples.addLast(stats);
        totalCpuNanos += stats.cpuFrameNanos();
        totalGpuNanos += stats.gpuFrameNanos();
        if (samples.size() > windowSize) {
            FrameStats removed = samples.removeFirst();
            totalCpuNanos -= removed.cpuFrameNanos();
            totalGpuNanos -= removed.gpuFrameNanos();
        }
    }

    public int sampleCount() {
        return samples.size();
    }

    public Optional<FrameStats> last() {
        return Optional.ofNullable(samples.peekLast());
    }

    public double averageCpuNanos() {
        return samples.isEmpty() ? 0.0 : (double) totalCpuNanos / samples.size();
    }

    public double averageGpuNanos() {
        return samples.isEmpty() ? 0.0 : (double) totalGpuNanos / samples.size();
    }

    public void reset() {
        samples.clear();
        totalCpuNanos = 0L;
        totalGpuNanos = 0L;
    }
}
