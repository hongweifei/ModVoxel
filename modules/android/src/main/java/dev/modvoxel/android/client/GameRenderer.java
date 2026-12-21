package dev.modvoxel.android.client;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.util.Log;

import dev.modvoxel.android.input.TouchControls;
import dev.modvoxel.android.log.AndroidModLogFactory;
import dev.modvoxel.android.text.AndroidImeEvent;
import dev.modvoxel.android.text.AndroidTextInputBridge;
import dev.modvoxel.android.ui.OverlayActions;
import dev.modvoxel.client.ui.UiAction;
import dev.modvoxel.client.ui.UiKeyEvent;

import java.io.File;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Android 客户端的公共 GL
 * 线程外观。{@code GameRenderer} 拥有主机配置和命令队列，并将内聚职责委托给 {@link ClientSession}（世界/玩家生命周期和持久性），{@link GlRenderCoordinator}（GL 资源，直接缓冲区缩放和质量），{@link UiCoordinator}（界面，覆盖）缓存、模态/符号/IME）、{@link AudioCoordinator}（游戏音频挂钩）、{@link BenchmarkCoordinator}（计时/运行时摘要）和 {@link FrameLoop}（每个帧更新/渲染序列）。
 */
public final class GameRenderer implements GLSurfaceView.Renderer, OverlayActions {

    /** 当渲染无法继续时在 GL 线程上调用的回调。 */
    public interface ErrorListener {
        void onRendererError(String message, Throwable failure);
    }

    /** UI-活动提供的线程回调。 */
    public interface UiCallbacks {
        void postToUiThread(Runnable action);
        void onModalStateChanged();
        void finishClient();
        void onGameReady();

        /** 请求 {@code (0, 1]} 中的直接 SurfaceView 缓冲区比例（1 = 原始分辨率）。 */
        default void setSurfaceBufferScale(float scale) {
        }
    }

    static final String TAG = AndroidModLogFactory.TAG;
    static final long DEFAULT_TICK_SEED = 0L;
    private static final long SAVE_COMMAND_TIMEOUT_MILLIS = 2000L;
    private static final String PAUSE_SCREENSHOT = "pause.png";

    final Context appContext;
    final TouchControls touchControls;
    private final ErrorListener errorListener;
    final UiCallbacks uiCallbacks;
    final AndroidTextInputBridge textInputBridge;
    final Path modsDirectory;
    final Path saveFile;
    final Path playerFile;
    final Path startupScreenshotFile;
    final Path manualScreenshotFile;
    final boolean demoMode;
    final String demoView;
    final ConcurrentLinkedQueue<Runnable> commands = new ConcurrentLinkedQueue<>();

    final ClientSession session;
    final GlRenderCoordinator gl;
    final UiCoordinator ui;
    final AudioCoordinator audio;
    final BenchmarkCoordinator bench;
    final FrameLoop loop;

    volatile boolean failed;

    public GameRenderer(
            Context appContext,
            TouchControls touchControls,
            ErrorListener errorListener,
            UiCallbacks uiCallbacks,
            AndroidTextInputBridge textInputBridge) {
        this(appContext, touchControls, errorListener, uiCallbacks, textInputBridge, false, null);
    }

    public GameRenderer(
            Context appContext,
            TouchControls touchControls,
            ErrorListener errorListener,
            UiCallbacks uiCallbacks,
            AndroidTextInputBridge textInputBridge,
            boolean demoMode,
            String demoView) {
        this.appContext = Objects.requireNonNull(appContext, "appContext");
        this.touchControls = Objects.requireNonNull(touchControls, "touchControls");
        this.errorListener = Objects.requireNonNull(errorListener, "errorListener");
        this.uiCallbacks = Objects.requireNonNull(uiCallbacks, "uiCallbacks");
        this.textInputBridge = Objects.requireNonNull(textInputBridge, "textInputBridge");
        this.demoMode = demoMode;
        this.demoView = demoView;
        File filesDir = appContext.getFilesDir();
        this.modsDirectory = new File(filesDir, "mods").toPath();
        this.saveFile = new File(new File(filesDir, "saves"),
                demoMode ? "demo.mvxw" : "world.mvxw").toPath();
        this.playerFile = new File(new File(filesDir, "saves"),
                demoMode ? "demo-player.properties" : "player.properties").toPath();
        this.startupScreenshotFile = new File(new File(filesDir, "screenshots"), "startup.png").toPath();
        this.manualScreenshotFile = new File(new File(filesDir, "screenshots"), PAUSE_SCREENSHOT).toPath();
        this.session = new ClientSession(this);
        this.gl = new GlRenderCoordinator(this);
        this.ui = new UiCoordinator(this);
        this.audio = new AudioCoordinator(this);
        this.bench = new BenchmarkCoordinator(this);
        this.loop = new FrameLoop(this);
    }

    public void configureBenchmark(boolean enabled, int measureFrames, int warmupFrames) {
        bench.configure(enabled, measureFrames, warmupFrames);
    }

    public void setGlCheckEnabled(boolean enabled) {
        gl.setGlCheckEnabled(enabled);
    }

    public void setQualityOverride(String value) {
        gl.setQualityOverride(value);
    }

    public void setVsyncOverride(boolean enabled) {
        gl.setVsyncOverride(enabled);
    }

    public void setStartupScreen(String screen) {
        ui.setStartupScreen(screen);
    }

    public void setAudioEnabled(boolean enabled) {
        audio.setEnabled(enabled);
    }

    public void setAudioPrewarmEnabled(boolean enabled) {
        audio.setPrewarmEnabled(enabled);
    }

    public void setAudioLowMemory(boolean enabled) {
        audio.setLowMemory(enabled);
    }

    public void setHostMetrics(
            float contentScale,
            float safeLeft,
            float safeTop,
            float safeRight,
            float safeBottom) {
        setHostMetrics(contentScale, safeLeft, safeTop, safeRight, safeBottom, 0, 0);
    }

    public void setHostMetrics(
            float contentScale,
            float safeLeft,
            float safeTop,
            float safeRight,
            float safeBottom,
            int viewWidth,
            int viewHeight) {
        ui.setHostMetrics(contentScale, safeLeft, safeTop, safeRight, safeBottom, viewWidth, viewHeight);
    }

    public void setLanguageOverride(String languageTag) {
        session.setLanguageOverride(languageTag);
    }

    public void onSurfaceDestroyed() {
        gl.onSurfaceDestroyed();
    }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        gl.onSurfaceCreated(unused, config);
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
        gl.onSurfaceChanged(unused, width, height);
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        loop.onDrawFrame(unused);
    }

    void onBackgroundInitComplete() {
        if (failed) {
            return;
        }
        if (session.initFailure != null) {
            fail("Game initialization failed: " + describe(session.initFailure), session.initFailure);
            return;
        }
        if (session.runtime == null || session.runtime.isClosed()) {
            fail("Game initialization produced no runtime",
                    new IllegalStateException("runtime is null"));
            return;
        }
        if (!gl.surfaceAvailable || gl.surfaceWidth <= 0 || gl.surfaceHeight <= 0
                || gl.device == null || gl.surface == null) {
            return;
        }
        gl.finishGameInitializationOnGlThread();
    }

    @Override
    public boolean isModalActive() {
        return ui.isModalActive();
    }

    @Override
    public void dispatch(OverlayActions.MenuButton button) {
        ui.dispatch(button);
    }

    @Override
    public void onUiPointer(int action, int pointerId, float x, float y, float width, float height) {
        ui.onUiPointer(action, pointerId, x, y, width, height);
    }

    public void handleBackPressed() {
        ui.handleBackPressed();
    }

    public void onUiKeyEvent(UiKeyEvent event) {
        ui.onUiKeyEvent(event);
    }

    public void onUiAction(UiAction action) {
        ui.onUiAction(action);
    }

    public void onImeEvent(AndroidImeEvent event) {
        ui.onImeEvent(event);
    }

    /** 暂停主机 UI 线程的音频输出（后台活动）。 */
    public void pauseAudio() {
        audio.pause();
    }

    /** 恢复主机 UI 线程的音频输出（前台活动）。 */
    public void resumeAudio() {
        audio.resume();
    }

    /** 将保存命令发送到 GL 线程并等待 {@code timeoutMillis}。 */
    public boolean saveBlocking(long timeoutMillis) {
        if (!gl.initialized || !gl.surfaceAvailable || failed) {
            return false;
        }
        return runOnGlThreadBlocking(session::saveWorld, timeoutMillis);
    }

    /** 保存、释放 GL 资源并关闭 GL 线程上的运行时；完成时使用。 */
    public boolean shutdownBlocking(long timeoutMillis) {
        if (!gl.initialized || failed) {
            return false;
        }
        if (!gl.surfaceAvailable) {
            Log.w(TAG, "GL surface is unavailable; skipping GL-thread shutdown");
            return false;
        }
        return runOnGlThreadBlocking(this::shutdownOnGlThread, timeoutMillis);
    }

    private boolean runOnGlThreadBlocking(Runnable task, long timeoutMillis) {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        commands.add(() -> {
            try {
                task.run();
            } catch (Throwable error) {
                failure.set(error);
            } finally {
                latch.countDown();
            }
        });
        try {
            if (!latch.await(timeoutMillis, TimeUnit.MILLISECONDS)) {
                Log.w(TAG, "GL-thread command did not finish within " + timeoutMillis + " ms");
                return false;
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
        Throwable error = failure.get();
        if (error != null) {
            Log.e(TAG, "GL-thread command failed", error);
            return false;
        }
        return true;
    }

    void runQueuedCommands() {
        Runnable command;
        while ((command = commands.poll()) != null) {
            try {
                command.run();
            } catch (Throwable failure) {
                Log.e(TAG, "Queued GL command failed", failure);
            }
        }
    }

    void quitClient() {
        commands.add(() -> {
            session.saveWorld();
            runOnUiThread(uiCallbacks::finishClient);
        });
    }

    private void shutdownOnGlThread() {
        audio.close();
        session.saveWorld();
        gl.closeGlResources();
        session.closeRuntime();
        gl.initialized = false;
    }

    void runOnUiThread(Runnable action) {
        if (uiCallbacks == null) {
            return;
        }
        uiCallbacks.postToUiThread(action);
    }

    void fail(String message, Throwable failure) {
        if (failed) {
            return;
        }
        failed = true;
        Log.e(TAG, message, failure);
        try {
            audio.close();
        } catch (RuntimeException closeFailure) {
            Log.w(TAG, "Error closing audio after failure", closeFailure);
        }
        try {
            errorListener.onRendererError(message, failure);
        } catch (RuntimeException callbackFailure) {
            Log.e(TAG, "Error listener failed", callbackFailure);
        }
    }

    static String describe(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.trim().isEmpty()
                ? failure.getClass().getSimpleName()
                : failure.getClass().getSimpleName() + ": " + message;
    }
}
