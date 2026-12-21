package dev.modvoxel.android.perf;

import java.util.Arrays;
import java.util.Locale;

/**
 * 用于 Android 基准测试的 Allocation-light 帧计时记录器。跳过热身帧；测量的窗口累积在预先分配的原始数组中，并在最后汇总一次平均值、p50、p95 和最大值。纯
 * Java，因此统计/格式是 JVM-可测试的。
 */
public final class AndroidPerfRecorder {

    private final int warmupFrames;
    private final int measureFrames;
    private int warmupRemaining;
    private int count;
    private boolean complete;
    private long startupNanos;

    private final double[] frameMs;
    private final double[] fps;
    private final double[] tickMs;
    private final double[] inputMs;
    private final double[] uiBuildMs;
    private final double[] sceneMs;
    private final double[] chunkUploadMs;
    private final double[] glUploadMs;
    private final double[] swapResidualMs;
    private final double[] allocBytes;
    private final double[] allocCount;

    private int lastChunks;
    private int lastVisibleChunks;
    private int lastTriangles;
    private int lastUploads;
    private int lastParticles;
    private long totalTicks;
    private long totalTickNanos;
    private long totalEngineTickNanos;
    private long totalTickAllocBytes;
    private long totalInputAllocBytes;
    private long totalRenderAllocBytes;
    private long totalUiAllocBytes;

    public AndroidPerfRecorder(int warmupFrames, int measureFrames) {
        this.warmupFrames = Math.max(0, warmupFrames);
        this.measureFrames = Math.max(0, measureFrames);
        this.warmupRemaining = this.warmupFrames;
        int capacity = Math.max(1, this.measureFrames);
        frameMs = new double[capacity];
        fps = new double[capacity];
        tickMs = new double[capacity];
        inputMs = new double[capacity];
        uiBuildMs = new double[capacity];
        sceneMs = new double[capacity];
        chunkUploadMs = new double[capacity];
        glUploadMs = new double[capacity];
        swapResidualMs = new double[capacity];
        allocBytes = new double[capacity];
        allocCount = new double[capacity];
    }

    public boolean isEnabled() {
        return measureFrames > 0;
    }

    public int warmupFrames() {
        return warmupFrames;
    }

    public int measureFrames() {
        return measureFrames;
    }

    public int recordedFrames() {
        return count;
    }

    public boolean isComplete() {
        return complete;
    }

    /** 确实如此，虽然预热结束并且测量的帧仍在收集中。 */
    public boolean isMeasuring() {
        return measureFrames > 0 && !complete && warmupRemaining == 0;
    }

    public void setStartupNanos(long startupNanos) {
        this.startupNanos = Math.max(0L, startupNanos);
    }

    /**
     * 记录完成 1 个帧。当测量窗口完成且 {@link #summary} 准备就绪时，仅返回 true 一次。
     */
    public boolean record(
            long intervalNanos,
            long workNanos,
            int ticksExecuted,
            long tickNanos,
            long engineTickNanos,
            long inputNanos,
            long uiBuildNanos,
            long sceneNanos,
            long chunkUploadNanos,
            long glUploadNanos,
            long allocCountValue,
            long allocBytesValue,
            long tickAllocBytesValue,
            long inputAllocBytesValue,
            long renderAllocBytesValue,
            long uiAllocBytesValue,
            int chunks,
            int visibleChunks,
            int triangles,
            int uploads,
            int particles) {
        if (complete || measureFrames <= 0) {
            return false;
        }
        if (warmupRemaining > 0) {
            warmupRemaining--;
            return false;
        }
        int index = count;
        if (index >= measureFrames) {
            complete = true;
            return false;
        }
        double intervalMs = intervalNanos > 0L ? intervalNanos / 1_000_000.0 : 0.0;
        frameMs[index] = intervalMs;
        fps[index] = intervalMs > 0.0 ? 1000.0 / intervalMs : 0.0;
        tickMs[index] = tickNanos / 1_000_000.0;
        inputMs[index] = inputNanos / 1_000_000.0;
        uiBuildMs[index] = uiBuildNanos / 1_000_000.0;
        sceneMs[index] = sceneNanos / 1_000_000.0;
        chunkUploadMs[index] = chunkUploadNanos / 1_000_000.0;
        glUploadMs[index] = glUploadNanos / 1_000_000.0;
        double workMs = workNanos / 1_000_000.0;
        swapResidualMs[index] = Math.max(0.0, intervalMs - workMs);
        allocCount[index] = Math.max(0L, allocCountValue);
        allocBytes[index] = Math.max(0L, allocBytesValue);
        lastChunks = chunks;
        lastVisibleChunks = visibleChunks;
        lastTriangles = triangles;
        lastUploads = uploads;
        lastParticles = particles;
        totalTicks += Math.max(0, ticksExecuted);
        totalTickNanos += Math.max(0L, tickNanos);
        totalEngineTickNanos += Math.max(0L, engineTickNanos);
        totalTickAllocBytes += Math.max(0L, tickAllocBytesValue);
        totalInputAllocBytes += Math.max(0L, inputAllocBytesValue);
        totalRenderAllocBytes += Math.max(0L, renderAllocBytesValue);
        totalUiAllocBytes += Math.max(0L, uiAllocBytesValue);
        count++;
        if (count >= measureFrames) {
            complete = true;
            return true;
        }
        return false;
    }

    public String summary(int width, int height, int renderDistance, float renderScale,
            String quality, int mods, int blocks, int items, int recipes) {
        if (count == 0) {
            return "PERF summary: no frames measured";
        }
        double[] frame = Arrays.copyOf(frameMs, count);
        double[] fpsValues = Arrays.copyOf(fps, count);
        Stats frameStats = Stats.of(frame);
        Stats fpsStats = Stats.of(fpsValues);
        Stats tickStats = Stats.of(Arrays.copyOf(tickMs, count));
        Stats inputStats = Stats.of(Arrays.copyOf(inputMs, count));
        Stats uiStats = Stats.of(Arrays.copyOf(uiBuildMs, count));
        Stats sceneStats = Stats.of(Arrays.copyOf(sceneMs, count));
        Stats chunkUploadStats = Stats.of(Arrays.copyOf(chunkUploadMs, count));
        Stats glUploadStats = Stats.of(Arrays.copyOf(glUploadMs, count));
        Stats swapStats = Stats.of(Arrays.copyOf(swapResidualMs, count));
        Stats allocBytesStats = Stats.of(Arrays.copyOf(allocBytes, count));
        Stats allocCountStats = Stats.of(Arrays.copyOf(allocCount, count));

        StringBuilder out = new StringBuilder(1200);
        out.append("PERF summary frames=").append(count)
                .append(" warmup=").append(warmupFrames)
                .append(" startupMs=").append(format(startupNanos / 1_000_000.0))
                .append(" viewport=").append(width).append('x').append(height)
                .append(" renderDistance=").append(renderDistance)
                .append(" renderScale=").append(format(renderScale))
                .append(" quality=").append(quality == null ? "unknown" : quality)
                .append('\n');
        out.append("PERF fps avg=").append(format(fpsStats.avg))
                .append(" p50=").append(format(fpsStats.p50))
                .append(" p95=").append(format(fpsStats.p95))
                .append(" max=").append(format(fpsStats.max))
                .append(" min=").append(format(fpsStats.min))
                .append('\n');
        out.append("PERF frameMs avg=").append(format(frameStats.avg))
                .append(" p50=").append(format(frameStats.p50))
                .append(" p95=").append(format(frameStats.p95))
                .append(" max=").append(format(frameStats.max))
                .append('\n');
        out.append("PERF ticks avgPerFrame=")
                .append(format((double) totalTicks / count))
                .append(" msPerTick=")
                .append(totalTicks > 0
                        ? format(totalTickNanos / 1_000_000.0 / totalTicks)
                        : "0.00")
                .append(" engineMsPerTick=")
                .append(totalTicks > 0
                        ? format(totalEngineTickNanos / 1_000_000.0 / totalTicks)
                        : "0.00")
                .append(" wrapperMsPerFrame=")
                .append(format((totalTickNanos - totalEngineTickNanos) / 1_000_000.0 / count))
                .append('\n');
        out.append("PERF phasesMs tick(avg/p95/max)=")
                .append(format(tickStats.avg)).append('/').append(format(tickStats.p95)).append('/')
                .append(format(tickStats.max))
                .append(" input=").append(format(inputStats.avg)).append('/')
                .append(format(inputStats.p95)).append('/').append(format(inputStats.max))
                .append(" uiBuild=").append(format(uiStats.avg)).append('/')
                .append(format(uiStats.p95)).append('/').append(format(uiStats.max))
                .append(" scene=").append(format(sceneStats.avg)).append('/')
                .append(format(sceneStats.p95)).append('/').append(format(sceneStats.max))
                .append('\n');
        out.append("PERF nestedMs chunkUpload=")
                .append(format(chunkUploadStats.avg)).append('/').append(format(chunkUploadStats.p95))
                .append('/').append(format(chunkUploadStats.max))
                .append(" glUpload=").append(format(glUploadStats.avg)).append('/')
                .append(format(glUploadStats.p95)).append('/').append(format(glUploadStats.max))
                .append(" swapResidual=").append(format(swapStats.avg)).append('/')
                .append(format(swapStats.p95)).append('/').append(format(swapStats.max))
                .append('\n');
        out.append("PERF allocBytesPerFrame avg=").append(format(allocBytesStats.avg))
                .append(" p95=").append(format(allocBytesStats.p95))
                .append(" allocCountPerFrame avg=").append(format(allocCountStats.avg))
                .append(" p95=").append(format(allocCountStats.p95)).append('\n');
        out.append("PERF allocBreakdownBytesPerFrame tick=")
                .append(format((double) totalTickAllocBytes / count))
                .append(" input=").append(format((double) totalInputAllocBytes / count))
                .append(" render=").append(format((double) totalRenderAllocBytes / count))
                .append(" (uiBuild=").append(format((double) totalUiAllocBytes / count))
                .append(")\n");
        out.append("PERF counts chunks=").append(lastChunks)
                .append(" visibleChunks=").append(lastVisibleChunks)
                .append(" triangles=").append(lastTriangles)
                .append(" uploads=").append(lastUploads)
                .append(" particles=").append(lastParticles)
                .append(" mods=").append(mods)
                .append(" blocks=").append(blocks)
                .append(" items=").append(items)
                .append(" recipes=").append(recipes);
        return out.toString();
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static final class Stats {
        final double avg;
        final double p50;
        final double p95;
        final double max;
        final double min;

        private Stats(double avg, double p50, double p95, double max, double min) {
            this.avg = avg;
            this.p50 = p50;
            this.p95 = p95;
            this.max = max;
            this.min = min;
        }

        static Stats of(double[] values) {
            if (values.length == 0) {
                return new Stats(0, 0, 0, 0, 0);
            }
            double sum = 0.0;
            for (double value : values) {
                sum += value;
            }
            double[] sorted = values.clone();
            Arrays.sort(sorted);
            return new Stats(
                    sum / values.length,
                    percentile(sorted, 0.50),
                    percentile(sorted, 0.95),
                    sorted[sorted.length - 1],
                    sorted[0]);
        }

        private static double percentile(double[] sorted, double fraction) {
            if (sorted.length == 0) {
                return 0.0;
            }
            int index = (int) Math.ceil(fraction * sorted.length) - 1;
            index = Math.max(0, Math.min(sorted.length - 1, index));
            return sorted[index];
        }
    }
}
