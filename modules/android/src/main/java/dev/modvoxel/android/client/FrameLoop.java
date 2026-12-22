package dev.modvoxel.android.client;

import android.os.Debug;
import android.util.Log;

import dev.modvoxel.android.game.AndroidPlayer;
import dev.modvoxel.android.input.GameLoopClock;
import dev.modvoxel.android.input.TouchSnapshot;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.LiquidViewState;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.engine.world.ChunkColumn;

import java.nio.file.Path;
import java.util.Optional;

import javax.microedition.khronos.opengles.GL10;

/**
 * 每帧游戏循环：固定刻进度、触摸/玩家更新、环境/液体缓存、音频更新、调试历史记录采样、屏幕截图调度、渲染调用、基准记录和质量治理。完全在 GL 线程上运行。
 */
final class FrameLoop {

    private static final int STARTUP_SCREENSHOT_FRAME = 5;
    private static final String PAUSE_SCREENSHOT = "pause.png";

    private final GameRenderer renderer;

    long lastFrameStartNanos;
    long lastFrameNanos;
    double smoothedFrameMillis;
    int renderedFrames;
    int frameCount;
    boolean gameReadyNotified;
    boolean screenshotCaptured;
    boolean manualScreenshotPending;

    private int lastSelectedSlot;
    private int lastBreakCount;
    private int lastPlaceCount;
    private boolean lastFlying;
    private boolean lastOnGround;
    private boolean lastSubmerged;
    private String lastLiquidId = "";

    private EnvironmentState cachedEnvironment;
    private long cachedEnvironmentTick = Long.MIN_VALUE;
    private LiquidViewState cachedLiquidView;
    private double cachedLiquidEyeX;
    private double cachedLiquidEyeY;
    private double cachedLiquidEyeZ;
    private long cachedLiquidTick = Long.MIN_VALUE;

    FrameLoop(GameRenderer renderer) {
        this.renderer = renderer;
    }

    void resetFrameClock() {
        lastFrameStartNanos = 0L;
    }

    void onDrawFrame(GL10 unused) {
        if (renderer.failed || !renderer.gl.surfaceAvailable) {
            return;
        }
        renderer.runQueuedCommands();
        if (renderer.failed) {
            return;
        }
        UiCoordinator ui = renderer.ui;
        GlRenderCoordinator gl = renderer.gl;
        if (ui.uiViewportDirty) {
            ui.updateUiViewport();
        }
        ui.syncFrameworkTextInput();
        if (gl.surfaceWidth <= 0 || gl.surfaceHeight <= 0) {
            // 最小化/零大小的可绘制对象没有可渲染的帧缓冲区。上面的命令
            // 仍然运行，因此保存和关闭请求保持响应。
            return;
        }
        ClientSession session = renderer.session;
        if (gl.sceneRenderer == null || session.runtime == null || session.runtime.isClosed()) {
            if (session.initFailure != null) {
                renderer.fail("Game initialization failed: "
                        + GameRenderer.describe(session.initFailure), session.initFailure);
                return;
            }
            if (session.runtime == null && !session.initializing && !session.gameStateReady) {
                session.startBackgroundInitialization();
            } else if (session.gameStateReady && session.runtime == null) {
                renderer.fail("Game initialization produced no runtime",
                        new IllegalStateException("runtime is null"));
                return;
            }
            gl.renderLoadingFrame();
            return;
        }
        long frameStart = System.nanoTime();
        long frameIntervalNanos = lastFrameStartNanos == 0L
                ? 0L : frameStart - lastFrameStartNanos;
        lastFrameStartNanos = frameStart;
        BenchmarkCoordinator bench = renderer.bench;
        if (bench.firstFrameStartNanos == 0L) {
            bench.firstFrameStartNanos = frameStart;
        }
        boolean benchActive = bench.enabled && bench.recorder != null;
        int allocCountBefore = benchActive ? Debug.getThreadAllocCount() : 0;
        int allocSizeBefore = benchActive ? Debug.getThreadAllocSize() : 0;
        int allocAfterTick = allocSizeBefore;
        int allocAfterInput = allocSizeBefore;
        try {
            long tickStart = System.nanoTime();
            GameLoopClock.FrameAdvance advance = session.clock.advance(System.nanoTime());
            boolean paused = ui.pauseOpen() || ui.signEditor.isOpen();
            long engineTickNanos = 0L;
            if (!paused) {
                for (int index = 0; index < advance.ticks(); index++) {
                    long tickCallStart = System.nanoTime();
                    session.runtime.tick();
                    engineTickNanos += System.nanoTime() - tickCallStart;
                }
            }
            long tickNanos = System.nanoTime() - tickStart;
            if (benchActive) {
                allocAfterTick = Debug.getThreadAllocSize();
            }
            long inputStart = System.nanoTime();
            AndroidPlayer player = session.player;
            TouchSnapshot input = renderer.touchControls.snapshot();
            if (!ui.hasModalUiForInput() && !renderer.textInputBridge.isTextFieldFocused()) {
                player.update(input, advance.deltaSeconds(), gl.chunks, session.atlas);
                BlockPos signTarget = player.pollSignOpenRequest();
                if (signTarget != null) {
                    ui.openSignEditor(signTarget);
                }
                BlockPos workstationTarget = player.pollWorkstationOpenRequest();
                if (workstationTarget != null) {
                    ui.inventory.openWorkstation(workstationTarget);
                }
                int tradeTarget = player.pollTradeOpenRequest();
                if (tradeTarget > 0) {
                    ui.inventory.openTrade(tradeTarget);
                }
            }
            if (!ui.pauseOpen() && !ui.signEditor.isOpen()) {
                player.particles().update(advance.deltaSeconds(), this::solidAt);
            }
            if (ui.uiHost != null) {
                ui.uiHost.update(advance.deltaSeconds());
            }
            ui.refreshModalState();
            if (player.selectedSlot() != lastSelectedSlot) {
                lastSelectedSlot = player.selectedSlot();
                Log.i(GameRenderer.TAG, "Selected hotbar slot " + lastSelectedSlot);
            }
            if (player.isFlying() != lastFlying) {
                lastFlying = player.isFlying();
                Log.i(GameRenderer.TAG, "Player mode: flying=" + lastFlying
                        + " feet=" + player.feetPosition());
            }
            if (player.isOnGround() != lastOnGround) {
                lastOnGround = player.isOnGround();
                Log.i(GameRenderer.TAG, "Player ground=" + lastOnGround
                        + " feet=" + player.feetPosition() + " velocity=" + player.velocity());
            }
            if (player.breakCount() != lastBreakCount || player.placeCount() != lastPlaceCount) {
                lastBreakCount = player.breakCount();
                lastPlaceCount = player.placeCount();
                Log.i(GameRenderer.TAG, "Player action: breaks=" + lastBreakCount
                        + " places=" + lastPlaceCount
                        + " selected=" + player.selectedSlot() + " feet=" + player.feetPosition()
                        + " fly=" + player.isFlying());
            }
            long worldTick = session.runtime.world().currentTick();
            if (cachedEnvironment == null || cachedEnvironmentTick != worldTick) {
                cachedEnvironment = session.environmentClock.environment(worldTick);
                cachedEnvironmentTick = worldTick;
            }
            EnvironmentState environment = cachedEnvironment;
            Vec3 eye = player.position();
            LiquidViewState liquid;
            if (cachedLiquidView != null && cachedLiquidTick == worldTick
                    && Double.compare(cachedLiquidEyeX, eye.x()) == 0
                    && Double.compare(cachedLiquidEyeY, eye.y()) == 0
                    && Double.compare(cachedLiquidEyeZ, eye.z()) == 0) {
                liquid = cachedLiquidView;
            } else {
                liquid = gl.chunks.liquidView(eye);
                cachedLiquidView = liquid;
                cachedLiquidEyeX = eye.x();
                cachedLiquidEyeY = eye.y();
                cachedLiquidEyeZ = eye.z();
                cachedLiquidTick = worldTick;
            }
            boolean underwater = liquid.submerged();
            String liquidId = liquid.liquidId() == null ? "" : liquid.liquidId().toString();
            if (underwater != lastSubmerged || !liquidId.equals(lastLiquidId)) {
                lastSubmerged = underwater;
                lastLiquidId = liquidId;
                Log.i(GameRenderer.TAG, "Liquid state changed: submerged=" + underwater
                        + " liquid=" + (liquidId.isEmpty() ? "none" : liquidId)
                        + " strength=" + liquid.strength()
                        + (liquid.appearance() == null ? "" : " kind=" + liquid.appearance().kind())
                        + " eye=" + player.position());
            }
            renderer.audio.update(advance.deltaSeconds(), environment, underwater, liquidId, paused);
            SceneState state = player.sceneState(session.atlas);
            long inputNanos = System.nanoTime() - inputStart;
            if (benchActive) {
                allocAfterInput = Debug.getThreadAllocSize();
            }
            frameCount++;
            renderedFrames++;
            long now = System.nanoTime();
            double frameMillis = lastFrameNanos == 0L
                    ? 0.0
                    : Math.max(0.0, (now - lastFrameNanos) / 1_000_000.0);
            lastFrameNanos = now;
            smoothedFrameMillis = smoothedFrameMillis <= 0.0
                    ? Math.max(0.0, frameMillis)
                    : smoothedFrameMillis * 0.9 + Math.max(0.0, frameMillis) * 0.1;
            if (ui.debug.overlayEnabled) {
                ui.debug.history.record(
                        smoothedFrameMillis > 0.0 ? 1000.0 / smoothedFrameMillis : 0.0,
                        (float) smoothedFrameMillis);
            }

            boolean terrainReady = gl.chunks.visibleChunkCount() > 0
                    || frameCount >= STARTUP_SCREENSHOT_FRAME + 60;
            boolean startupCapture = !screenshotCaptured
                    && frameCount >= STARTUP_SCREENSHOT_FRAME && terrainReady;
            boolean manualCapture = manualScreenshotPending;
            boolean capture = startupCapture || manualCapture;
            Path capturePath = capture
                    ? (manualCapture ? renderer.manualScreenshotFile
                    : renderer.startupScreenshotFile)
                    : null;
            if (manualCapture) {
                manualScreenshotPending = false;
            }
            gl.renderFrame(state, environment, capture, capturePath);
            long frameWorkNanos = System.nanoTime() - frameStart;
            if (!gameReadyNotified) {
                gameReadyNotified = true;
                renderer.runOnUiThread(renderer.uiCallbacks::onGameReady);
            }
            gl.observeQualityGovernor(frameIntervalNanos);
            if (benchActive) {
                int allocAfterRender = Debug.getThreadAllocSize();
                int allocCount = Debug.getThreadAllocCount() - allocCountBefore;
                int allocSize = allocAfterRender - allocSizeBefore;
                long tickAllocBytes = (long) allocAfterTick - allocSizeBefore;
                long inputAllocBytes = (long) allocAfterInput - allocAfterTick;
                long renderAllocBytes = (long) allocAfterRender - allocAfterInput;
                long frameEnd = System.nanoTime();
                bench.logStartupIfNeeded(frameEnd);
                bench.ensureRuntimeWindowStarted();
                boolean complete = bench.recorder.record(
                        frameIntervalNanos,
                        frameWorkNanos,
                        paused ? 0 : advance.ticks(),
                        tickNanos,
                        engineTickNanos,
                        inputNanos,
                        bench.lastUiBuildNanos,
                        bench.lastSceneRenderNanos,
                        bench.lastChunkUploadNanos,
                        bench.lastGlUploadNanos,
                        allocCount,
                        allocSize,
                        tickAllocBytes,
                        inputAllocBytes,
                        renderAllocBytes,
                        bench.lastUiAllocBytes,
                        gl.chunks.chunkCount(),
                        gl.chunks.visibleChunkCount(),
                        gl.chunks.visibleTriangles(),
                        (int) Math.min(Integer.MAX_VALUE, gl.chunks.uploadCount()),
                        player.particles().count());
                if (complete) {
                    int blockCount = session.runtime.registries().registry(Registries.BLOCK).size();
                    int itemCount = session.runtime.registries().registry(Registries.ITEM).size();
                    String summary = bench.recorder.summary(
                            gl.surfaceWidth, gl.surfaceHeight, gl.chunks.renderDistance(),
                            gl.currentRenderScale,
                            gl.qualityPreset.id() + (renderer.demoMode ? "/demo" : ""),
                            session.runtime.mods().size(), blockCount, itemCount,
                            session.runtime.recipes().size());
                    String runtimeSummary = bench.runtimeSummary(frameEnd);
                    Log.i(GameRenderer.TAG, summary);
                    Log.i(GameRenderer.TAG, runtimeSummary);
                    bench.writeSummary(summary + "\n" + runtimeSummary);
                }
            }

            if (capture && capturePath != null) {
                if (startupCapture) {
                    screenshotCaptured = true;
                }
                Log.i(GameRenderer.TAG, "Captured screenshot " + capturePath);
            }
            if (frameCount == 1 || frameCount % 120 == 0) {
                Log.i(GameRenderer.TAG, "Frames=" + frameCount
                        + " tick=" + session.runtime.currentTick()
                        + " chunks=" + gl.chunks.chunkCount()
                        + " visible=" + gl.chunks.visibleChunkCount()
                        + " triangles=" + gl.chunks.visibleTriangles()
                        + " uploads=" + gl.chunks.uploadCount()
                        + " entities=" + session.runtime.world().entityCount()
                        + " particles=" + player.particles().count()
                        + " timeOfDay=" + environment.timeOfDay()
                        + " daylight=" + environment.daylight()
                        + " underwater=" + underwater
                        + " liquid=" + (liquidId.isEmpty() ? "none" : liquidId)
                        + " strength=" + liquid.strength()
                        + " feet=" + player.feetPosition()
                        + " pos=" + player.position()
                        + " ground=" + player.isOnGround()
                        + " fly=" + player.isFlying()
                        + " yaw=" + player.yawDegrees()
                        + " pitch=" + player.pitchDegrees()
                        + " breaks=" + player.breakCount()
                        + " places=" + player.placeCount()
                        + " modal=" + ui.modalLabel()
                        + " sign=" + (ui.signEditor.isOpen() ? "open" : "closed"));
            }
        } catch (Throwable failure) {
            renderer.fail("OpenGL ES frame failed: " + GameRenderer.describe(failure), failure);
        }
    }

    private boolean solidAt(double x, double y, double z) {
        var world = renderer.session.runtime.world();
        int blockY = (int) Math.floor(y);
        if (!world.containsY(blockY)) {
            return false;
        }
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        int chunkX = Math.floorDiv(blockX, 16);
        int chunkZ = Math.floorDiv(blockZ, 16);
        Optional<ChunkColumn> chunk = world.getLoadedChunk(chunkX, chunkZ);
        if (chunk.isEmpty()) {
            return false;
        }
        BlockState state = chunk.get().getBlock(
                Math.floorMod(blockX, 16),
                blockY - world.minY(),
                Math.floorMod(blockZ, 16));
        return state.block().settings().solid();
    }
}
