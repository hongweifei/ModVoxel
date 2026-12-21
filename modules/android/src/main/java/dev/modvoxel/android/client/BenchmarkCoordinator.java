package dev.modvoxel.android.client;

import android.os.Debug;
import android.util.Log;

import dev.modvoxel.android.audio.AndroidAudioBackend;
import dev.modvoxel.android.perf.AndroidPerfRecorder;
import dev.modvoxel.client.audio.AudioEngine;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;

/**
 * 拥有可选的基准配置、启动/阶段计时标记和测量窗口运行时摘要编写器。所有时间戳都是从 {@link System#nanoTime()} 开始的单调纳秒。
 */
final class BenchmarkCoordinator {

    private final GameRenderer renderer;

    volatile boolean enabled;
    volatile int measureFrames = 120;
    volatile int warmupFrames = 30;
    AndroidPerfRecorder recorder;

    final long createdNanos;
    long glInitStartedNanos;
    long runtimeInitStartedNanos;
    long runtimeLoadedNanos;
    long atlasStartedNanos;
    long atlasFinishedNanos;
    long playerInitStartNanos;
    long visualsEndNanos;
    long playerCtorEndNanos;
    long playerInitEndNanos;
    long uiInitEndNanos;
    long stateInitEndNanos;
    long chunkCreateStartNanos;
    long chunkCreateEndNanos;
    long glInitFinishedNanos;
    long initBackgroundStartNanos;
    long initBackgroundEndNanos;
    long firstLoadingFrameNanos;
    long firstFrameStartNanos;
    long firstFrameLoggedNanos;
    long lastUiBuildNanos;
    long lastSceneRenderNanos;
    long lastChunkUploadNanos;
    long lastGlUploadNanos;
    long lastRenderAllocBytes;
    long lastUiAllocBytes;
    boolean runtimeWindowStarted;
    long runtimeWindowStartNanos;
    long audioCpuStartNanos = -1L;
    long gcCountStart;
    long gcTimeMsStart;

    BenchmarkCoordinator(GameRenderer renderer) {
        this.renderer = renderer;
        this.createdNanos = System.nanoTime();
    }

    void configure(boolean enabled, int measureFrames, int warmupFrames) {
        this.enabled = enabled;
        this.measureFrames = Math.max(1, measureFrames);
        this.warmupFrames = Math.max(0, warmupFrames);
    }

    boolean isEnabled() {
        return enabled;
    }

    void startUploadTracking(dev.modvoxel.android.render.AndroidGlesDevice device) {
        if (!enabled) {
            return;
        }
        device.setUploadTrackingEnabled(true);
        try {
            Debug.startAllocCounting();
        } catch (RuntimeException failure) {
            Log.w(GameRenderer.TAG, "Allocation counting unavailable for benchmark", failure);
        }
    }

    void prepareRecorder() {
        recorder = enabled ? new AndroidPerfRecorder(warmupFrames, measureFrames) : null;
    }

    void ensureRuntimeWindowStarted() {
        if (recorder == null || !recorder.isMeasuring() || runtimeWindowStarted) {
            return;
        }
        runtimeWindowStarted = true;
        runtimeWindowStartNanos = System.nanoTime();
        audioCpuStartNanos = AndroidAudioBackend.audioThreadCpuNanos();
        gcCountStart = readArtGcStat("art.gc.gc-count");
        gcTimeMsStart = readArtGcStat("art.gc.gc-time");
    }

    void logStartupIfNeeded(long frameEnd) {
        if (firstFrameLoggedNanos != 0L || recorder == null) {
            return;
        }
        ClientSession session = renderer.session;
        GlRenderCoordinator gl = renderer.gl;
        long contextInit = Math.max(0L, glInitFinishedNanos - glInitStartedNanos);
        long runtimeMods = Math.max(0L, runtimeLoadedNanos - runtimeInitStartedNanos);
        long atlasMs = Math.max(0L, atlasFinishedNanos - atlasStartedNanos);
        long otherGlInit = Math.max(0L, contextInit - runtimeMods - atlasMs);
        long firstFrameWork = Math.max(0L, frameEnd - firstFrameStartNanos);
        long backgroundInit = Math.max(0L, initBackgroundEndNanos - initBackgroundStartNanos);
        long glFinish = initBackgroundEndNanos == 0L ? 0L
                : Math.max(0L, glInitFinishedNanos - initBackgroundEndNanos);
        long loadingFrame = firstLoadingFrameNanos == 0L ? 0L
                : Math.max(0L, firstLoadingFrameNanos - createdNanos);
        long visualsMs = Math.max(0L, visualsEndNanos - playerInitStartNanos);
        long playerCtorMs = Math.max(0L, playerCtorEndNanos - visualsEndNanos);
        long inventoryMs = Math.max(0L, playerInitEndNanos - playerCtorEndNanos);
        long playerInit = Math.max(0L, playerInitEndNanos - playerInitStartNanos);
        long uiInit = Math.max(0L, uiInitEndNanos - playerInitEndNanos);
        long stateInit = Math.max(0L, stateInitEndNanos - uiInitEndNanos);
        long chunkCreate = Math.max(0L, chunkCreateEndNanos - chunkCreateStartNanos);
        long sceneCreate = Math.max(0L, glInitFinishedNanos - chunkCreateEndNanos);
        long audioInit = renderer.audio.initEndNanos > renderer.audio.initStartNanos
                ? renderer.audio.initEndNanos - renderer.audio.initStartNanos : 0L;
        Log.i(GameRenderer.TAG, "PERF startup totalToFirstFrameMs="
                + formatMillis(frameEnd - createdNanos)
                + " loadingFirstFrameMs=" + formatMillis(loadingFrame)
                + " backgroundInitMs=" + formatMillis(backgroundInit)
                + " glFinishMs=" + formatMillis(glFinish)
                + " contextInitMs=" + formatMillis(contextInit)
                + " runtimeModsMs=" + formatMillis(runtimeMods)
                + " atlasMs=" + formatMillis(atlasMs)
                + " otherGlInitMs=" + formatMillis(otherGlInit)
                + " playerMs=" + formatMillis(playerInit)
                + " visualsMs=" + formatMillis(visualsMs)
                + " playerCtorMs=" + formatMillis(playerCtorMs)
                + " inventoryScreenMs=" + formatMillis(inventoryMs)
                + " uiInitMs=" + formatMillis(uiInit)
                + " stateInitMs=" + formatMillis(stateInit)
                + " chunkCreateMs=" + formatMillis(chunkCreate)
                + " sceneCreateMs=" + formatMillis(sceneCreate)
                + " audioInitMs=" + formatMillis(audioInit)
                + " firstFrameWorkMs=" + formatMillis(firstFrameWork));
        recorder.setStartupNanos(Math.max(0L, frameEnd - createdNanos));
        firstFrameLoggedNanos = frameEnd;
    }

    void writeSummary(String summary) {
        try {
            Path file = renderer.appContext.getFilesDir().toPath().resolve("benchmark-last.txt");
            try (FileOutputStream output = new FileOutputStream(file.toFile())) {
                output.write((summary + System.lineSeparator()).getBytes(StandardCharsets.UTF_8));
            }
            Log.i(GameRenderer.TAG, "PERF summary file=" + file);
        } catch (IOException | RuntimeException failure) {
            Log.w(GameRenderer.TAG, "Failed to write benchmark summary file", failure);
        }
    }

    static String formatMillis(long nanos) {
        return String.format(Locale.ROOT, "%.2f", Math.max(0L, nanos) / 1_000_000.0);
    }

    static long readArtGcStat(String key) {
        try {
            String value = Debug.getRuntimeStat(key);
            if (value == null || value.isEmpty()) {
                return 0L;
            }
            return Long.parseLong(value.trim());
        } catch (RuntimeException ignored) {
            return 0L;
        }
    }

    String runtimeSummary(long nowNanos) {
        double windowMs = runtimeWindowStartNanos > 0L
                ? Math.max(0.001, (nowNanos - runtimeWindowStartNanos) / 1_000_000.0)
                : 0.001;
        Runtime rt = Runtime.getRuntime();
        long heapUsed = Math.max(0L, rt.totalMemory() - rt.freeMemory());
        long heapTotal = rt.totalMemory();
        long heapMax = rt.maxMemory();
        long nativeHeap = 0L;
        long pssKb = 0L;
        try {
            nativeHeap = Debug.getNativeHeapAllocatedSize();
            pssKb = Debug.getPss();
        } catch (RuntimeException ignored) {
            // 调试指标是尽力而为的。
        }
        long gcCount = Math.max(0L, readArtGcStat("art.gc.gc-count") - gcCountStart);
        long gcTimeMs = Math.max(0L, readArtGcStat("art.gc.gc-time") - gcTimeMsStart);
        long audioCpuEnd = AndroidAudioBackend.audioThreadCpuNanos();
        double audioCpuMs = audioCpuStartNanos >= 0L && audioCpuEnd >= 0L
                ? Math.max(0L, audioCpuEnd - audioCpuStartNanos) / 1_000_000.0
                : -1.0;
        double audioPct = audioCpuMs >= 0.0 ? audioCpuMs / windowMs * 100.0 : -1.0;
        AudioCoordinator audioCoordinator = renderer.audio;
        AndroidAudioBackend backend = audioCoordinator.audioBackend;
        AndroidAudioBackend.SinkStats audioStats = backend == null
                ? new AndroidAudioBackend.SinkStats(false, 0, 0, 0.0, 0, 0L, 0L, 0L, false)
                : backend.stats();
        double avgWriteMs = audioStats.writeCalls() > 0
                ? audioStats.totalWriteNanos() / 1_000_000.0 / audioStats.writeCalls() : 0.0;
        AudioEngine currentAudio = audioCoordinator.audio;
        String audioProfile = currentAudio == null ? "disabled"
                : (currentAudio.lowMemoryProfile() ? "low-memory" : "full");
        double audioCacheMb = currentAudio == null ? 0.0
                : currentAudio.bank().cacheBytes() / (1024.0 * 1024.0);
        double audioCacheMaxMb = currentAudio == null ? 0.0
                : currentAudio.bank().maxCacheBytes() / (1024.0 * 1024.0);
        int audioCacheEntries = currentAudio == null ? 0 : currentAudio.bank().cacheSize();
        long audioPrewarmed = currentAudio == null ? 0L : currentAudio.prewarmedCount();
        int audioVoices = currentAudio == null ? 0 : currentAudio.settings().maxVoices();
        int audioVoiceBudget = currentAudio == null ? 0 : currentAudio.stats().voiceBudget();
        ClientSession session = renderer.session;
        return String.format(Locale.ROOT,
                "PERF runtime windowMs=%.2f heapUsedMB=%.2f heapTotalMB=%.2f heapMaxMB=%.2f "
                        + "nativeHeapMB=%.2f pssMB=%.2f gcCount=%d gcTimeMs=%d "
                        + "entities=%d audioAvailable=%s audioThreadCpuMs=%.2f audioThreadPct=%.2f "
                        + "audioBufferMs=%.1f audioUnderruns=%d audioWriteCalls=%d "
                        + "audioWriteAvgMs=%.3f audioWriteMaxMs=%.3f audioLowLatency=%s "
                        + "audioProfile=%s audioCacheMB=%.2f audioCacheMaxMB=%.2f "
                        + "audioCacheEntries=%d audioPrewarmed=%d audioVoices=%d audioVoiceBudget=%d",
                windowMs,
                heapUsed / (1024.0 * 1024.0),
                heapTotal / (1024.0 * 1024.0),
                heapMax / (1024.0 * 1024.0),
                nativeHeap / (1024.0 * 1024.0),
                pssKb / 1024.0,
                gcCount,
                gcTimeMs,
                session.runtime == null ? 0 : session.runtime.world().entityCount(),
                audioStats.available(),
                audioCpuMs,
                audioPct,
                audioStats.bufferMs(),
                audioStats.underrunCount(),
                audioStats.writeCalls(),
                avgWriteMs,
                audioStats.maxWriteNanos() / 1_000_000.0,
                audioStats.lowLatency(),
                audioProfile,
                audioCacheMb,
                audioCacheMaxMb,
                audioCacheEntries,
                audioPrewarmed,
                audioVoices,
                audioVoiceBudget);
    }
}
