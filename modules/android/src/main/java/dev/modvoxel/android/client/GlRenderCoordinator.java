package dev.modvoxel.android.client;

import android.content.Context;
import android.content.SharedPreferences;
import android.opengl.EGL14;
import android.opengl.GLES20;
import android.os.Debug;
import android.util.Log;

import dev.modvoxel.android.game.AndroidPlayer;
import dev.modvoxel.android.perf.AndroidPerfRecorder;
import dev.modvoxel.android.perf.AndroidQualityGovernor;
import dev.modvoxel.android.perf.AndroidQualityPreset;
import dev.modvoxel.android.render.AndroidGlesBackend;
import dev.modvoxel.android.render.AndroidGlesDevice;
import dev.modvoxel.android.render.AndroidGlesSurface;
import dev.modvoxel.android.render.GameShaders;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.render.SceneOverlay;
import dev.modvoxel.client.render.SceneRenderer;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.ui.DebugInfo;
import dev.modvoxel.client.ui.UiHost;
import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ChunkBuildScheduler;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.render.RenderDeviceConfig;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.SurfaceDescriptor;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.Objects;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * 拥有 EGL/GLES 生命周期和渲染资源（后端、设备、表面、区块渲染器、场景渲染器）、直接 SurfaceView 缓冲区缩放和自适应质量。除非另有说明，所有方法都在 GL 线程上运行。
 */
final class GlRenderCoordinator {

    private static final String QUALITY_PREFS = "modvoxel_android";
    private static final String QUALITY_PREF_KEY = "quality";

    private final GameRenderer renderer;

    AndroidGlesBackend backend;
    AndroidGlesDevice device;
    AndroidGlesSurface surface;
    SceneRenderer sceneRenderer;
    ChunkRenderer chunks;
    int contextSentinel;
    volatile int surfaceWidth = 1;
    volatile int surfaceHeight = 1;
    volatile String backendName = "OPENGL_ES";
    volatile boolean surfaceAvailable;
    volatile boolean surfaceSizeLogged;
    float publishedSurfaceScale = 1.0f;
    AndroidQualityPreset qualityPreset = AndroidQualityPreset.HIGH;
    AndroidQualityPreset chunksQualityPreset = AndroidQualityPreset.HIGH;
    AndroidQualityGovernor qualityGovernor;
    float currentRenderScale = 1.0f;
    volatile boolean glCheckEnabled;
    volatile String qualityOverride;
    volatile Boolean vsyncOverride;
    int appliedSwapInterval = Integer.MIN_VALUE;
    boolean initialized;

    SceneOverlay cachedSceneOverlay;
    SceneOverlay.TargetOverlay cachedTargetOverlay;
    BlockPos cachedTargetPosition;
    BlockState cachedTargetState;

    GlRenderCoordinator(GameRenderer renderer) {
        this.renderer = renderer;
        SharedPreferences preferences = renderer.appContext.getSharedPreferences(
                QUALITY_PREFS, Context.MODE_PRIVATE);
        qualityPreset = AndroidQualityPreset.fromId(
                preferences.getString(QUALITY_PREF_KEY, AndroidQualityPreset.HIGH.id()));
    }

    void setGlCheckEnabled(boolean enabled) {
        glCheckEnabled = enabled;
    }

    void setQualityOverride(String value) {
        qualityOverride = value == null || value.isBlank() ? null : value.trim();
    }

    void setVsyncOverride(boolean enabled) {
        vsyncOverride = enabled;
    }

    boolean resolveVsync() {
        Boolean override = vsyncOverride;
        if (override != null) {
            return override;
        }
        return renderer.ui.uiSettings == null || renderer.ui.uiSettings.vsync();
    }

    void applySwapInterval(boolean vsync) {
        int interval = vsync ? 1 : 0;
        if (appliedSwapInterval == interval) {
            return;
        }
        try {
            android.opengl.EGLDisplay display = EGL14.eglGetCurrentDisplay();
            if (display == null || display == EGL14.EGL_NO_DISPLAY) {
                Log.w(GameRenderer.TAG, "No current EGL display; cannot set swap interval");
                return;
            }
            boolean applied = EGL14.eglSwapInterval(display, interval);
            if (applied) {
                appliedSwapInterval = interval;
            }
            Log.i(GameRenderer.TAG, "EGL swap interval=" + interval + " requested=" + vsync
                    + " applied=" + applied);
        } catch (RuntimeException failure) {
            Log.w(GameRenderer.TAG, "Failed to set EGL swap interval", failure);
        }
    }

    void onSurfaceDestroyed() {
        surfaceAvailable = false;
        surfaceSizeLogged = false;
        renderer.touchControls.cancel();
        renderer.commands.add(renderer.ui::cancelPointerInteractionsForResize);
    }

    void onSurfaceCreated(GL10 unused, EGLConfig config) {
        surfaceAvailable = true;
        if (renderer.failed) {
            return;
        }
        try {
            renderer.bench.glInitStartedNanos = System.nanoTime();
            appliedSwapInterval = Integer.MIN_VALUE;
            if (qualityOverride != null) {
                qualityPreset = AndroidQualityPreset.fromId(qualityOverride);
                qualityOverride = null;
            }
            releasePreviousContextResources();
            backend = AndroidGlesBackend.create();
            RenderDeviceConfig deviceConfig = RenderDeviceConfig.defaults("ModVoxel");
            device = (AndroidGlesDevice) backend.createDevice(deviceConfig);
            device.setGlCheckEnabled(glCheckEnabled);
            renderer.bench.startUploadTracking(device);
            surface = (AndroidGlesSurface) device.createSurface(
                    SurfaceDescriptor.window("ModVoxel", surfaceWidth, surfaceHeight));
            contextSentinel = createContextSentinel();
            backendName = backend.kind().name();
            ClientSession session = renderer.session;
            if (session.runtime == null && !session.gameStateReady) {
                if (session.initFailure != null) {
                    renderer.fail("Game initialization failed: "
                            + GameRenderer.describe(session.initFailure), session.initFailure);
                    return;
                }
                session.startBackgroundInitialization();
                return;
            }
            if (session.initializing) {
                return;
            }
            finishGameInitializationOnGlThread();
        } catch (Throwable failure) {
            renderer.fail("OpenGL ES initialization failed: " + GameRenderer.describe(failure), failure);
        }
    }

    void finishGameInitializationOnGlThread() {
        ClientSession session = renderer.session;
        UiCoordinator ui = renderer.ui;
        if (renderer.failed || session.runtime == null || session.runtime.isClosed()
                || device == null || surface == null) {
            return;
        }
        try {
            int renderDistance = ui.uiSettings == null
                    ? ChunkRenderer.DEFAULT_RENDER_DISTANCE : ui.uiSettings.renderDistance();
            configureQualityForContext(renderDistance);
            chunksQualityPreset = qualityPreset;
            renderer.bench.chunkCreateStartNanos = System.nanoTime();
            chunks = createChunkRenderer(device, session.runtime.world(), session.visuals, renderDistance);
            renderer.bench.chunkCreateEndNanos = System.nanoTime();
            sceneRenderer = new SceneRenderer(
                    device, surface, session.atlas,
                    GameShaders.load(renderer.appContext.getAssets()), session.textRenderer);
            initialized = true;
            ui.openStartupScreenIfRequested();
            renderer.bench.glInitFinishedNanos = System.nanoTime();
            applySwapInterval(resolveVsync());
            renderer.bench.firstFrameStartNanos = 0L;
            renderer.bench.firstFrameLoggedNanos = 0L;
            renderer.loop.resetFrameClock();
            renderer.bench.prepareRecorder();
            Log.i(GameRenderer.TAG, "GL initialized: version=" + backend.version()
                    + " renderer=" + backend.renderer()
                    + " device=" + device.versionDescription()
                    + " maxTexture=" + device.capabilities().maxTextureSize()
                    + " renderDistance=" + chunks.renderDistance()
                    + " quality=" + qualityPreset.id()
                    + " renderScale=" + currentRenderScale
                    + " greedy=true"
                    + " textPages=" + (session.textRenderer == null
                    ? 0 : session.textRenderer.atlas().maxPages())
                    + " mods=" + session.runtime.mods().size()
                    + " seed=" + session.runtime.world().settings().seed()
                    + " dimension=" + session.runtime.world().settings().dimensionId()
                    + " save=" + renderer.saveFile);
        } catch (Throwable failure) {
            renderer.fail("OpenGL ES initialization failed: " + GameRenderer.describe(failure), failure);
        }
    }

    void onSurfaceChanged(GL10 unused, int width, int height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException(
                    "Surface dimensions must not be negative: " + width + "x" + height);
        }
        boolean changed = width != surfaceWidth || height != surfaceHeight;
        surfaceAvailable = true;
        surfaceWidth = Math.max(0, width);
        surfaceHeight = Math.max(0, height);
        UiCoordinator ui = renderer.ui;
        if (changed) {
            ui.cancelPointerInteractionsForResize();
        }
        if (surface != null && !surface.isClosed()) {
            surface.resize(surfaceWidth, surfaceHeight);
        }
        ui.updateUiViewport();
        ui.invalidateOverlayCache();
        if (surfaceWidth > 0 && surfaceHeight > 0) {
            GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight);
        } else {
            GLES20.glViewport(0, 0, 0, 0);
        }
        if (changed || !surfaceSizeLogged) {
            surfaceSizeLogged = surfaceWidth > 0 && surfaceHeight > 0;
            Log.i(GameRenderer.TAG, "Surface changed: " + surfaceWidth + "x" + surfaceHeight
                    + " contentScale=" + ui.hostContentScale
                    + " safeInsets=[" + ui.hostSafeLeft + "," + ui.hostSafeTop + ","
                    + ui.hostSafeRight + "," + ui.hostSafeBottom + "]"
                    + " uiScale=" + (ui.uiHost == null ? -1.0f : ui.uiHost.viewport().scale()));
        }
        ClientSession session = renderer.session;
        if (surfaceWidth > 0 && surfaceHeight > 0 && session.gameStateReady
                && session.runtime != null && !initialized && !session.initializing
                && device != null && surface != null) {
            finishGameInitializationOnGlThread();
        }
        ui.updateActiveImeCaretRectangle();
    }

    private ChunkRenderer createChunkRenderer(
            AndroidGlesDevice glesDevice, dev.modvoxel.engine.world.World world,
            BlockVisuals blockVisuals, int renderDistance) {
        int defaultWorkers = ChunkBuildScheduler.defaultWorkerCount();
        int workers = qualityPreset.workerCount(defaultWorkers);
        return new ChunkRenderer(
                glesDevice, world, blockVisuals, renderDistance, true,
                workers, qualityPreset.maxUploadsPerFrame(), qualityPreset.uploadBudgetNanos());
    }

    private void configureQualityForContext(int renderDistance) {
        if (qualityPreset == AndroidQualityPreset.AUTO) {
            qualityGovernor = AndroidQualityGovernor.forAuto(
                    renderDistance, Math.min(4, renderDistance));
            applyRenderScale(qualityGovernor.scale());
        } else {
            qualityGovernor = null;
            applyRenderScale(qualityPreset.renderScale());
        }
    }

    private void applyRenderScale(float scale) {
        currentRenderScale = scale;
        publishSurfaceScale(scale);
    }

    private void publishSurfaceScale(float scale) {
        float clamped = Math.max(0.25f, Math.min(1.0f, scale));
        if (Math.abs(publishedSurfaceScale - clamped) < 0.001f) {
            return;
        }
        publishedSurfaceScale = clamped;
        renderer.runOnUiThread(() -> renderer.uiCallbacks.setSurfaceBufferScale(clamped));
    }

    boolean recreateChunkRendererIfNeeded() {
        ClientSession session = renderer.session;
        UiSettings settings = renderer.ui.uiSettings;
        if (!initialized || chunks == null || device == null || session.runtime == null
                || session.runtime.isClosed() || settings == null || session.visuals == null) {
            return false;
        }
        boolean distanceChanged = chunks.renderDistance() != settings.renderDistance();
        boolean qualityChanged = chunksQualityPreset != qualityPreset;
        if (!distanceChanged && !qualityChanged) {
            return false;
        }
        ChunkRenderer previous = chunks;
        chunks = createChunkRenderer(device, session.runtime.world(), session.visuals,
                settings.renderDistance());
        chunksQualityPreset = qualityPreset;
        previous.close();
        if (qualityPreset == AndroidQualityPreset.AUTO) {
            qualityGovernor = AndroidQualityGovernor.forAuto(
                    chunks.renderDistance(), Math.min(4, chunks.renderDistance()));
            applyRenderScale(qualityGovernor.scale());
        }
        Log.i(GameRenderer.TAG, "Chunk renderer reconfigured: distance=" + chunks.renderDistance()
                + " quality=" + qualityPreset.id()
                + " workers=" + qualityPreset.workerCount(ChunkBuildScheduler.defaultWorkerCount())
                + " maxUploads=" + qualityPreset.maxUploadsPerFrame()
                + " uploadBudgetMs=" + (qualityPreset.uploadBudgetNanos() / 1_000_000.0));
        return true;
    }

    void applyQuality(AndroidQualityPreset preset, boolean announce) {
        Objects.requireNonNull(preset, "preset");
        qualityPreset = preset;
        renderer.appContext.getSharedPreferences(QUALITY_PREFS, Context.MODE_PRIVATE)
                .edit().putString(QUALITY_PREF_KEY, preset.id()).apply();
        UiCoordinator ui = renderer.ui;
        UiSettings settings = ui.uiSettings;
        if (preset == AndroidQualityPreset.AUTO) {
            int distance = settings != null
                    ? settings.renderDistance() : ChunkRenderer.DEFAULT_RENDER_DISTANCE;
            qualityGovernor = AndroidQualityGovernor.forAuto(distance, Math.min(4, distance));
            applyRenderScale(qualityGovernor.scale());
            recreateChunkRendererIfNeeded();
        } else {
            qualityGovernor = null;
            applyRenderScale(preset.renderScale());
            boolean distanceChanged = settings != null && preset.renderDistance() > 0
                    && settings.renderDistance() != preset.renderDistance();
            if (distanceChanged) {
                settings.setRenderDistance(preset.renderDistance());
            } else {
                recreateChunkRendererIfNeeded();
            }
        }
        if (announce && ui.uiHost != null) {
            ui.uiHost.toast("Quality: " + preset.label(), UiTheme.Status.SUCCESS);
        }
        ui.overlays.forceAnimationWindow();
        ui.overlays.invalidate();
        Log.i(GameRenderer.TAG, "Quality preset=" + preset.id()
                + " renderScale=" + currentRenderScale
                + " renderDistance=" + (chunks == null ? -1 : chunks.renderDistance()));
    }

    void observeQualityGovernor(long frameIntervalNanos) {
        if (qualityPreset != AndroidQualityPreset.AUTO || qualityGovernor == null
                || !initialized || frameIntervalNanos <= 0L) {
            return;
        }
        ClientSession session = renderer.session;
        qualityGovernor.observe(frameIntervalNanos / 1_000_000.0);
        if (qualityGovernor.consumeScaleChanged()) {
            applyRenderScale(qualityGovernor.scale());
            Log.i(GameRenderer.TAG, "Quality auto renderScale=" + currentRenderScale
                    + " surfaceScale=" + publishedSurfaceScale);
        }
        if (qualityGovernor.consumeDistanceChanged()) {
            int target = Math.max(1, Math.min(16, qualityGovernor.distance()));
            if (chunks != null && chunks.renderDistance() != target) {
                ChunkRenderer previous = chunks;
                chunks = createChunkRenderer(device, session.runtime.world(), session.visuals, target);
                chunksQualityPreset = qualityPreset;
                previous.close();
                if (renderer.ui.uiSettings != null) {
                    renderer.ui.uiSettings.setRenderDistanceSilently(target);
                }
                Log.i(GameRenderer.TAG, "Quality auto renderDistance=" + target);
            }
        }
    }

    void renderLoadingFrame() {
        int width = surfaceWidth;
        int height = surfaceHeight;
        if (width <= 0 || height <= 0) {
            return;
        }
        GLES20.glViewport(0, 0, width, height);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glDisable(GLES20.GL_CULL_FACE);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glClearColor(0.047f, 0.055f, 0.07f, 1.0f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        if (renderer.bench.firstLoadingFrameNanos == 0L) {
            renderer.bench.firstLoadingFrameNanos = System.nanoTime();
            Log.i(GameRenderer.TAG, "PERF startup loadingFirstFrameMs="
                    + BenchmarkCoordinator.formatMillis(
                    renderer.bench.firstLoadingFrameNanos - renderer.bench.createdNanos));
        }
    }

    void renderFrame(
            SceneState state,
            EnvironmentState environment,
            boolean captureScreenshot,
            Path screenshotPath) {
        BenchmarkCoordinator bench = renderer.bench;
        bench.lastUiBuildNanos = 0L;
        bench.lastSceneRenderNanos = 0L;
        bench.lastChunkUploadNanos = 0L;
        bench.lastGlUploadNanos = 0L;
        bench.lastRenderAllocBytes = 0L;
        bench.lastUiAllocBytes = 0L;
        int width = surfaceWidth;
        int height = surfaceHeight;
        ClientSession session = renderer.session;
        UiCoordinator ui = renderer.ui;
        AndroidPlayer player = session.player;
        boolean modal = ui.hasModalUiForInput();
        SceneOverlay.TargetOverlay targetOverlay = null;
        if (!ui.signEditor.isOpen() && !modal) {
            dev.modvoxel.client.target.Targeting.RayHit hit = player.currentTarget();
            if (hit != null) {
                if (cachedTargetOverlay == null
                        || !hit.block().equals(cachedTargetPosition)
                        || !hit.state().equals(cachedTargetState)) {
                    cachedTargetPosition = hit.block();
                    cachedTargetState = hit.state();
                    cachedTargetOverlay = new SceneOverlay.TargetOverlay(
                            hit.block(), session.visuals.shape(hit.state()), 0.0f);
                }
                targetOverlay = cachedTargetOverlay;
            } else {
                cachedTargetOverlay = null;
                cachedTargetPosition = null;
                cachedTargetState = null;
            }
        } else {
            cachedTargetOverlay = null;
            cachedTargetPosition = null;
            cachedTargetState = null;
        }
        DebugInfo debugInfo = ui.debug.overlayEnabled
                ? buildDebugInfo(width, height, environment)
                : null;
        ui.debug.currentFrameDebug = debugInfo;
        boolean hideHud = ui.signEditor.isOpen() || modal;
        if (cachedSceneOverlay == null
                || cachedSceneOverlay.target() != targetOverlay
                || cachedSceneOverlay.particles() != player.particles()
                || cachedSceneOverlay.hudOverlay() != ui.overlays.overlaySource
                || cachedSceneOverlay.hideHud() != hideHud) {
            cachedSceneOverlay = new SceneOverlay(
                    targetOverlay, player.particles(), ui.overlays.overlaySource, hideHud);
        }
        SceneOverlay overlay = cachedSceneOverlay;
        if (device != null) {
            device.resetFrameUploadStats();
        }
        long chunkUploadBefore = chunks == null ? 0L : chunks.uploadNanos();
        boolean trackRenderAlloc = bench.enabled && bench.recorder != null;
        int renderAllocBefore = trackRenderAlloc ? Debug.getThreadAllocSize() : 0;
        long renderStart = System.nanoTime();
        sceneRenderer.render(
                state, chunks, captureScreenshot, screenshotPath, environment, overlay);
        bench.lastSceneRenderNanos = System.nanoTime() - renderStart;
        bench.lastChunkUploadNanos = chunks == null ? 0L : chunks.uploadNanos() - chunkUploadBefore;
        bench.lastGlUploadNanos = device == null ? 0L : device.frameUploadNanos();
        bench.lastRenderAllocBytes = trackRenderAlloc
                ? Math.max(0L, (long) Debug.getThreadAllocSize() - renderAllocBefore) : 0L;
        if (glCheckEnabled) {
            int glError = GLES20.glGetError();
            if (glError != GLES20.GL_NO_ERROR) {
                throw new RenderException(
                        "OpenGL ES error 0x" + Integer.toHexString(glError) + " after rendering frame");
            }
        }
    }

    DebugInfo buildDebugInfo(int width, int height, EnvironmentState environment) {
        ClientSession session = renderer.session;
        AndroidPlayer player = session.player;
        Vec3 eye = player.position();
        int chunkX = Math.floorDiv((int) Math.floor(eye.x()), 16);
        int chunkZ = Math.floorDiv((int) Math.floor(eye.z()), 16);
        Biome biome = session.runtime.world().biomeAt(
                (int) Math.floor(eye.x()), (int) Math.floor(eye.z()));
        String biomeId = session.runtime.registries().registry(Registries.BIOME).keyOf(biome)
                .map(key -> key.location().toString())
                .orElse("unknown");
        dev.modvoxel.client.target.Targeting.RayHit hit = player.currentTarget();
        String target;
        if (hit == null) {
            target = "none";
        } else {
            String blockId = session.runtime.registries().registry(Registries.BLOCK)
                    .keyOf(hit.state().block())
                    .map(key -> key.location().toString())
                    .orElse("unknown");
            target = blockId + " @ " + hit.block().x() + "," + hit.block().y() + "," + hit.block().z()
                    + " " + hit.state().values();
        }
        long totalMemory = Runtime.getRuntime().totalMemory();
        long freeMemory = Runtime.getRuntime().freeMemory();
        long usedMb = Math.max(0L, (totalMemory - freeMemory) / (1024L * 1024L));
        long totalMb = totalMemory / (1024L * 1024L);
        double smoothed = renderer.loop.smoothedFrameMillis;
        double fps = smoothed > 0.0 ? 1000.0 / smoothed : 0.0;
        return new DebugInfo(
                fps,
                (float) smoothed,
                backend.kind().name(),
                device.versionDescription(),
                eye.x(), eye.y(), eye.z(),
                chunkX, chunkZ,
                biomeId,
                target,
                session.runtime.world().entityCount(),
                chunks.chunkCount(),
                chunks.visibleChunkCount(),
                chunks.visibleTriangles(),
                environment.timeOfDay(),
                usedMb, totalMb,
                session.runtime.world().settings().seed(),
                renderer.loop.renderedFrames);
    }

    private void releasePreviousContextResources() {
        if (device == null) {
            return;
        }
        boolean sameContext = contextSentinel != 0 && GLES20.glIsTexture(contextSentinel);
        if (sameContext) {
            closeGlResources();
            GLES20.glDeleteTextures(1, new int[] {contextSentinel}, 0);
        } else {
            discardGlResources();
        }
        initialized = false;
    }

    private int createContextSentinel() {
        int[] ids = new int[1];
        GLES20.glGenTextures(1, ids, 0);
        if (ids[0] == 0) {
            throw new IllegalStateException("Failed to allocate GL context sentinel texture");
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0]);
        ByteBuffer pixel = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder());
        pixel.put((byte) 0).put((byte) 0).put((byte) 0).put((byte) 0);
        pixel.position(0);
        GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixel);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
        return ids[0];
    }

    void closeGlResources() {
        RuntimeException failure = null;
        failure = closeStep(chunks, failure);
        failure = closeStep(sceneRenderer, failure);
        failure = closeStep(surface, failure);
        failure = closeStep(device, failure);
        failure = closeStep(backend, failure);
        chunks = null;
        sceneRenderer = null;
        surface = null;
        device = null;
        backend = null;
        contextSentinel = 0;
        if (failure != null) {
            Log.e(GameRenderer.TAG, "Error closing GL resources", failure);
        }
    }

    private void discardGlResources() {
        chunks = null;
        sceneRenderer = null;
        surface = null;
        device = null;
        backend = null;
        contextSentinel = 0;
    }

    private static RuntimeException closeStep(AutoCloseable resource, RuntimeException failure) {
        if (resource == null) {
            return failure;
        }
        try {
            resource.close();
        } catch (Exception error) {
            RuntimeException wrapped = error instanceof RuntimeException runtime
                    ? runtime
                    : new IllegalStateException("Failed to close client resource", error);
            if (failure == null) {
                return wrapped;
            }
            failure.addSuppressed(wrapped);
        }
        return failure;
    }
}
