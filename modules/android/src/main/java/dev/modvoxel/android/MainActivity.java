package dev.modvoxel.android;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import dev.modvoxel.android.client.AndroidLaunchOptions;
import dev.modvoxel.android.client.GameRenderer;
import dev.modvoxel.android.input.TouchControls;
import dev.modvoxel.android.log.AndroidModLogFactory;
import dev.modvoxel.android.text.AndroidTextInputBridge;
import dev.modvoxel.android.ui.AndroidViewportMetrics;
import dev.modvoxel.android.ui.GameHostViews;
import dev.modvoxel.android.ui.HostWindowChrome;

/**
 * 托管 GLES 3.0
 * 客户端的启动器活动：沉浸式边缘到边缘全屏、保持界面开启、{@link GameHostViews}（SurfaceView、覆盖、IME 编辑器、加载/错误视图）和生命周期转发到 {@link GameRenderer}。转发安全区域/密度变化，无需重新创建活动或 GL
 * 上下文；通过有界 GL 线程命令队列暂停/完成保存。
 */
public final class MainActivity extends Activity
        implements GameRenderer.ErrorListener, GameRenderer.UiCallbacks {

    private static final String TAG = AndroidModLogFactory.TAG;

    private GameRenderer renderer;
    private GameHostViews hostViews;
    private TouchControls touchControls;
    private AndroidTextInputBridge textInputBridge;
    private Object backCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        float density = getResources().getDisplayMetrics().density;
        touchControls = new TouchControls(0.12f / Math.max(1.0f, density));
        AndroidTextInputBridge.ImeEditText hiddenEditor =
                new AndroidTextInputBridge.ImeEditText(this);
        textInputBridge = new AndroidTextInputBridge(this, hiddenEditor);
        AndroidLaunchOptions options = AndroidLaunchOptions.fromIntent(getIntent());
        renderer = new GameRenderer(
                getApplicationContext(), touchControls, this, this, textInputBridge,
                options.demoMode(), options.demoView());
        options.applyTo(renderer);
        renderer.setHostMetrics(density, 0.0f, 0.0f, 0.0f, 0.0f, 0, 0);
        textInputBridge.setListener(renderer::onImeEvent);

        HostWindowChrome.configureCutout(getWindow());
        hostViews = new GameHostViews(this, renderer, touchControls, hiddenEditor);
        View root = hostViews.root();
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            applyHostMetrics(insets);
            return insets;
        });
        root.addOnLayoutChangeListener((view, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                applyHostMetrics(root.getRootWindowInsets());
            }
        });
        setContentView(root);
        HostWindowChrome.enterImmersive(this);
        registerBackCallback();
        root.post(() -> applyHostMetrics(root.getRootWindowInsets()));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hostViews != null) {
            hostViews.surfaceView().onResume();
        }
        if (renderer != null) {
            renderer.resumeAudio();
        }
        HostWindowChrome.enterImmersive(this);
        applyHostMetrics(getWindow().getDecorView().getRootWindowInsets());
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (touchControls != null) {
            float density = getResources().getDisplayMetrics().density;
            touchControls.setSensitivityDegreesPerPixel(
                    0.12f / AndroidViewportMetrics.contentScale(density));
        }
        HostWindowChrome.enterImmersive(this);
        getWindow().getDecorView().requestApplyInsets();
        if (hostViews != null) {
            hostViews.surfaceView().requestLayout();
            hostViews.overlayView().requestLayout();
        }
        applyHostMetrics(getWindow().getDecorView().getRootWindowInsets());
    }

    /**
     * 将显示密度和安全区域插入转发到 GL-线程渲染器。运行在 UI 线程上；渲染器在 GL 线程上应用新的视口，而不重新创建活动或 GL 上下文。
     */
    private void applyHostMetrics(WindowInsets insets) {
        if (renderer == null || hostViews == null) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        int viewWidth = hostViews.rootWidth();
        int viewHeight = hostViews.rootHeight();
        if (insets == null) {
            renderer.setHostMetrics(density, 0.0f, 0.0f, 0.0f, 0.0f, viewWidth, viewHeight);
            return;
        }
        HostWindowChrome.SafeInsets safe = HostWindowChrome.safeInsets(insets);
        renderer.setHostMetrics(density, safe.left(), safe.top(), safe.right(), safe.bottom(),
                viewWidth, viewHeight);
    }

    @Override
    protected void onPause() {
        if (renderer != null) {
            renderer.pauseAudio();
            if (isFinishing()) {
                renderer.shutdownBlocking(2500L);
            } else {
                renderer.saveBlocking(2000L);
            }
        }
        if (hostViews != null) {
            hostViews.surfaceView().onPause();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        unregisterBackCallback();
        renderer = null;
        hostViews = null;
        touchControls = null;
        textInputBridge = null;
        super.onDestroy();
    }

    private void dispatchBack() {
        if (renderer != null) {
            renderer.handleBackPressed();
        }
    }

    private void registerBackCallback() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            OnBackInvokedCallback callback = this::dispatchBack;
            backCallback = callback;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
        }
    }

    private void unregisterBackCallback() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && backCallback instanceof OnBackInvokedCallback callback) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(callback);
            backCallback = null;
        }
    }

    /** API 级别低于 33 的旧版回退，其中 OnBackInvokedDispatcher 不存在。 */
    @SuppressLint("GestureBackNavigation")
    @Override
    public void onBackPressed() {
        dispatchBack();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            HostWindowChrome.enterImmersive(this);
            View decor = getWindow().getDecorView();
            applyHostMetrics(decor.getRootWindowInsets());
        }
    }

    @Override
    public void onRendererError(String message, Throwable failure) {
        Log.e(TAG, "Renderer error: " + message, failure);
        runOnUiThread(() -> {
            if (isFinishing() || hostViews == null) {
                return;
            }
            hostViews.showError(message);
        });
    }

    @Override
    public void onGameReady() {
        runOnUiThread(() -> {
            if (hostViews != null) {
                hostViews.hideLoading();
            }
        });
    }

    @Override
    public void postToUiThread(Runnable action) {
        runOnUiThread(action);
    }

    @Override
    public void onModalStateChanged() {
        if (hostViews != null) {
            hostViews.invalidateOverlay();
        }
    }

    @Override
    public void setSurfaceBufferScale(float scale) {
        if (hostViews != null) {
            hostViews.surfaceView().setBufferScale(scale);
        }
        if (touchControls != null) {
            touchControls.setHudScale(scale);
        }
    }

    @Override
    public void finishClient() {
        finish();
    }
}
