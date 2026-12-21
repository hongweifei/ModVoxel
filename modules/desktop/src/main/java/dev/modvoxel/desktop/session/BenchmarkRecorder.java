package dev.modvoxel.desktop.session;

import java.lang.management.ManagementFactory;
import java.util.Arrays;

/**
 * 收集每个帧计时阶段并打印 {@code BENCHMARK}/{@code BENCHMARK-PHASES} 摘要行。预热后，一旦区块管线耗尽，即可开始测量，因此稳定的状态数字不会因启动工作而受到污染。
 */
final class BenchmarkRecorder {

    enum Phase {
        UI,
        TICK,
        EFFECTS,
        AUDIO
    }

    private static final int WARMUP_FRAMES = 30;

    private final SessionContext ctx;
    private boolean ready;
    private double firstFrameMs;
    private double[] frames;
    private int frameCount;
    private double renderNanosTotal;
    private long pollNanos;
    private long uiNanos;
    private long tickNanos;
    private long effectsNanos;
    private long audioNanos;
    private long renderNanos;
    private long chunkUploadNanos;
    private long chunkUploads;
    private long allocatedBytesStart = -1L;
    private long allocatedBytesEnd = -1L;
    private long heapBeforeBytes;
    private long heapAfterBytes;

    BenchmarkRecorder(SessionContext ctx) {
        this.ctx = ctx;
        int capacity = ctx.options.benchmark()
                ? Math.max(16, ctx.options.frames() > 0 ? ctx.options.frames() : 1024) : 0;
        this.frames = capacity > 0 ? new double[capacity] : null;
    }

    boolean enabled() {
        return ctx.options.benchmark();
    }

    boolean measuring() {
        return enabled() && ready;
    }

    void addPoll(long nanos) {
        if (measuring()) {
            pollNanos += nanos;
        }
    }

    long beginPhase() {
        return measuring() ? System.nanoTime() : 0L;
    }

    long endPhase(long phaseStart, Phase phase) {
        if (!measuring()) {
            return 0L;
        }
        long now = System.nanoTime();
        switch (phase) {
            case UI -> uiNanos += now - phaseStart;
            case TICK -> tickNanos += now - phaseStart;
            case EFFECTS -> effectsNanos += now - phaseStart;
            case AUDIO -> audioNanos += now - phaseStart;
        }
        return now;
    }

    void addRender(long frameRenderNanos, long chunkUploadNanosDelta, long chunkUploadCountDelta) {
        if (measuring()) {
            renderNanos += frameRenderNanos;
            chunkUploadNanos += chunkUploadNanosDelta;
            chunkUploads += chunkUploadCountDelta;
        }
    }

    /** 记录一个已完成的帧；每个渲染的帧使用后增量帧计数调用一次。 */
    void recordFrame(int renderedFrames, long frameStart, long frameEnd, long frameRenderNanos) {
        if (renderedFrames == 1) {
            firstFrameMs = frameRenderNanos / 1_000_000.0;
        }
        if (!enabled()) {
            return;
        }
        if (!ready) {
            if (renderedFrames >= WARMUP_FRAMES
                    && ctx.chunks.pendingBuildCount() == 0
                    && ctx.chunks.readyBuildCount() == 0
                    && ctx.chunks.uploadCount() >= ctx.chunks.chunkCount()) {
                ready = true;
                allocatedBytesStart = threadAllocatedBytes();
                heapBeforeBytes = usedHeapBytes();
                renderNanosTotal = 0.0;
                pollNanos = 0L;
                uiNanos = 0L;
                tickNanos = 0L;
                effectsNanos = 0L;
                audioNanos = 0L;
                renderNanos = 0L;
                chunkUploadNanos = 0L;
                chunkUploads = 0L;
                ctx.sceneRenderer.setProfiling(true);
                ctx.sceneRenderer.resetProfile();
            }
        } else {
            if (frameCount == frames.length) {
                frames = Arrays.copyOf(frames, frames.length * 2);
            }
            frames[frameCount++] = (frameEnd - frameStart) / 1_000_000.0;
            renderNanosTotal += frameRenderNanos;
        }
    }

    void printSummary(int renderedFramesTotal) {
        int measured = frameCount;
        if (measured == 0) {
            System.out.printf("BENCHMARK backend=%s size=%dx%d frames=%d measured=0 vsync=%s%n",
                    ctx.options.backend(), ctx.options.width(), ctx.options.height(),
                    renderedFramesTotal, ctx.options.vsync());
            return;
        }
        double sum = 0.0;
        for (int index = 0; index < measured; index++) {
            sum += frames[index];
        }
        double[] sorted = Arrays.copyOf(frames, measured);
        Arrays.sort(sorted);
        double average = sum / measured;
        double p50 = sorted[Math.max(0, (int) Math.ceil(measured * 0.50) - 1)];
        double p95 = sorted[Math.max(0, (int) Math.ceil(measured * 0.95) - 1)];
        double max = sorted[measured - 1];
        double fps = average > 0.0 ? 1000.0 / average : 0.0;
        double averageRenderMs = renderNanosTotal / measured / 1_000_000.0;
        allocatedBytesEnd = threadAllocatedBytes();
        heapAfterBytes = usedHeapBytes();
        double allocatedMbPerFrame = allocatedBytesStart >= 0L
                && allocatedBytesEnd >= allocatedBytesStart
                ? (allocatedBytesEnd - allocatedBytesStart)
                        / (double) measured / (1024.0 * 1024.0)
                : -1.0;
        double pollMs = pollNanos / measured / 1_000_000.0;
        double uiMs = uiNanos / measured / 1_000_000.0;
        double tickMs = tickNanos / measured / 1_000_000.0;
        double effectsMs = effectsNanos / measured / 1_000_000.0;
        double audioMs = audioNanos / measured / 1_000_000.0;
        double renderMs = renderNanos / measured / 1_000_000.0;
        double chunkUploadMs = chunkUploadNanos / measured / 1_000_000.0;
        double acquireMs = ctx.sceneRenderer.profileAcquireNanos() / measured / 1_000_000.0;
        double chunkUpdateMs = ctx.sceneRenderer.profileChunkUpdateNanos() / measured / 1_000_000.0;
        double scenePrepMs = ctx.sceneRenderer.profileScenePrepNanos() / measured / 1_000_000.0;
        double uiOverlayMs = ctx.sceneRenderer.profileUiOverlayNanos() / measured / 1_000_000.0;
        double drawMs = ctx.sceneRenderer.profileDrawNanos() / measured / 1_000_000.0;
        double presentMs = ctx.sceneRenderer.profilePresentNanos() / measured / 1_000_000.0;
        System.out.printf(
                "BENCHMARK backend=%s size=%dx%d frames=%d measured=%d vsync=%s"
                        + " startupMs=%.1f firstFrameMs=%.2f avgFrameMs=%.2f p50FrameMs=%.2f"
                        + " p95FrameMs=%.2f maxFrameMs=%.2f fps=%.1f avgRenderMs=%.2f"
                        + " allocMbPerFrame=%.3f heapBeforeMb=%.1f heapAfterMb=%.1f"
                        + " chunks=%d meshes=%d uploads=%d meshTimeMs=%.1f visibleChunks=%d triangles=%d%n",
                ctx.options.backend(),
                ctx.options.width(),
                ctx.options.height(),
                renderedFramesTotal,
                measured,
                ctx.options.vsync(),
                ctx.startupNanos / 1_000_000.0,
                firstFrameMs,
                average,
                p50,
                p95,
                max,
                fps,
                averageRenderMs,
                allocatedMbPerFrame,
                heapBeforeBytes / (1024.0 * 1024.0),
                heapAfterBytes / (1024.0 * 1024.0),
                ctx.chunks.chunkCount(),
                ctx.chunks.meshCount(),
                ctx.chunks.uploadCount(),
                ctx.chunks.meshNanos() / 1_000_000.0,
                ctx.chunks.visibleChunkCount(),
                ctx.chunks.visibleTriangles());
        System.out.printf(java.util.Locale.ROOT,
                "BENCHMARK-PHASES backend=%s size=%dx%d measured=%d"
                        + " pollMs=%.3f uiMs=%.3f tickMs=%.3f fxMs=%.3f audioMs=%.3f renderMs=%.3f"
                        + " sceneAcquireMs=%.3f chunkUpdateMs=%.3f scenePrepMs=%.3f"
                        + " uiOverlayMs=%.3f drawMs=%.3f presentMs=%.3f"
                        + " chunkUploadMs=%.3f chunkUploadsPerFrame=%.2f%n",
                ctx.options.backend(), ctx.options.width(), ctx.options.height(), measured,
                pollMs, uiMs, tickMs, effectsMs, audioMs, renderMs,
                acquireMs, chunkUpdateMs, scenePrepMs, uiOverlayMs, drawMs, presentMs,
                chunkUploadMs, chunkUploads / (double) measured);
        ctx.audio.printBenchmarkSummary();
    }

    private static long usedHeapBytes() {
        Runtime runtime = Runtime.getRuntime();
        return Math.max(0L, runtime.totalMemory() - runtime.freeMemory());
    }

    private static long threadAllocatedBytes() {
        java.lang.management.ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        if (bean instanceof com.sun.management.ThreadMXBean sun) {
            if (!sun.isThreadAllocatedMemorySupported()) {
                return -1L;
            }
            if (!sun.isThreadAllocatedMemoryEnabled()) {
                sun.setThreadAllocatedMemoryEnabled(true);
            }
            return sun.getThreadAllocatedBytes(Thread.currentThread().threadId());
        }
        return -1L;
    }
}
