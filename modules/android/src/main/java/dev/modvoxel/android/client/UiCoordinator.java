package dev.modvoxel.android.client;

import android.util.Log;

import dev.modvoxel.android.game.AndroidPlayer;
import dev.modvoxel.android.text.AndroidImeEvent;
import dev.modvoxel.android.ui.AndroidViewportMetrics;
import dev.modvoxel.android.ui.OverlayActions;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.client.audio.AudioEngine;
import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.client.ui.UiAction;
import dev.modvoxel.client.ui.UiHost;
import dev.modvoxel.client.ui.UiKeyEvent;
import dev.modvoxel.client.ui.UiKeybindings;
import dev.modvoxel.client.ui.UiRegistry;
import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiViewport;

import java.util.Locale;

/**
 * 外观和共享主机/视口状态用于共享 UI 主机。界面导航、输入调度、IME/sign-editor 状态、HUD/调试状态和覆盖网格缓存委托给协作类；除非另有说明，所有公共入口点队列都在 {@link GameRenderer} 的
 * GL 线程命令队列上工作。
 */
final class UiCoordinator {

    private final GameRenderer renderer;

    final UiDebugState debug = new UiDebugState();
    final UiSignEditorController signEditor;
    final UiTextInputController textInput;
    final UiInputDispatcher input;
    final UiInventoryScreens inventory;
    final UiMenus menus;
    final UiOverlayCache overlays;

    UiKeybindings uiKeybindings;
    UiHost uiHost;
    UiRegistry uiRegistry;
    UiSettings uiSettings;
    volatile boolean modalActive;
    volatile String startupScreen;

    volatile float hostContentScale = 1.0f;
    volatile float hostSafeLeft;
    volatile float hostSafeTop;
    volatile float hostSafeRight;
    volatile float hostSafeBottom;
    volatile int hostViewWidth;
    volatile int hostViewHeight;
    volatile boolean uiViewportDirty;

    UiCoordinator(GameRenderer renderer) {
        this.renderer = renderer;
        this.signEditor = new UiSignEditorController(this, renderer);
        this.textInput = new UiTextInputController(this, renderer);
        this.input = new UiInputDispatcher(this, renderer);
        this.inventory = new UiInventoryScreens(this, renderer);
        this.menus = new UiMenus(this, renderer, inventory);
        this.overlays = new UiOverlayCache(this, renderer);
    }

    void setStartupScreen(String screen) {
        startupScreen = screen == null || screen.isBlank() ? null : screen.trim();
    }

    void initializeForRuntime(
            GameRuntime runtime,
            AndroidPlayer player,
            TextRenderer textRenderer,
            String languageOverride,
            int presetDistance,
            String backendName) {
        uiSettings = new UiSettings();
        uiKeybindings = new UiKeybindings();
        uiRegistry = new UiRegistry();
        uiSettings.setBackendName(backendName);
        uiSettings.setRenderDistanceSilently(presetDistance > 0
                ? presetDistance : dev.modvoxel.client.world.ChunkRenderer.DEFAULT_RENDER_DISTANCE);
        uiSettings.setFovSilently(dev.modvoxel.client.scene.SceneCamera.DEFAULT_FOV_DEGREES);
        uiSettings.setTouchControlsSilently(true);
        if (languageOverride != null) {
            uiSettings.setLanguageCode(languageOverride);
        }
        uiHost = new UiHost(
                UiTheme.byId(uiSettings.themeId()),
                createUiViewport(),
                UiStrings.of(uiSettings.languageCode()));
        uiHost.setTextRenderer(textRenderer);
        uiSettings.addListener(this::applyUiSettings);
    }

    void applyUiSettings() {
        if (uiHost == null || uiSettings == null) {
            return;
        }
        UiTheme targetTheme = UiTheme.byId(uiSettings.themeId());
        if (!uiHost.theme().id().equals(targetTheme.id())) {
            uiHost.setTheme(targetTheme);
        }
        UiStrings nextStrings = UiStrings.of(uiSettings.languageCode());
        if (!uiHost.strings().languageCode().equals(nextStrings.languageCode())) {
            uiHost.setStrings(nextStrings);
        }
        uiHost.setReducedMotion(uiSettings.reducedMotion());
        // 改变 UI 规模后，SettingsScreen 也会更新主机视口；标记脏所以
        // DPI 感知 Android 视口（内容比例 + 安全插入）将在下一个版本中重新应用
        // 界面操作完成后 GL 帧。
        uiViewportDirty = true;
        AndroidPlayer player = renderer.session.player;
        if (player != null) {
            player.setFovDegrees(uiSettings.fov());
            player.setLookOptions(uiSettings.mouseSensitivity(), uiSettings.invertY());
        }
        AudioEngine currentAudio = renderer.audio.audio;
        if (currentAudio != null) {
            currentAudio.applySettings(uiSettings.audioSettings());
        }
        renderer.gl.recreateChunkRendererIfNeeded();
        if (renderer.gl.initialized) {
            renderer.gl.applySwapInterval(renderer.gl.resolveVsync());
        }
    }

    private UiViewport createUiViewport() {
        int frameWidth = Math.max(0, renderer.gl.surfaceWidth);
        int frameHeight = Math.max(0, renderer.gl.surfaceHeight);
        float scaleX = hostViewWidth > 0 && frameWidth > 0
                ? frameWidth / (float) hostViewWidth : 1.0f;
        float scaleY = hostViewHeight > 0 && frameHeight > 0
                ? frameHeight / (float) hostViewHeight : 1.0f;
        float surfaceScale = (scaleX + scaleY) * 0.5f;
        if (!Float.isFinite(surfaceScale) || surfaceScale <= 0.0f) {
            surfaceScale = 1.0f;
        }
        // 较小的 SurfaceView 缓冲区按比例放大 SurfaceFlinger；补偿密度和
        // 安全区域插入，因此虚拟 UI 画布与全尺寸视图布局匹配。
        float effectiveContentScale = hostContentScale * surfaceScale;
        return AndroidViewportMetrics.viewport(
                frameWidth,
                frameHeight,
                uiSettings == null ? UiViewport.AUTO_SCALE : uiSettings.effectiveUiScale(),
                effectiveContentScale,
                hostSafeLeft * scaleX,
                hostSafeTop * scaleY,
                hostSafeRight * scaleX,
                hostSafeBottom * scaleY);
    }

    void updateUiViewport() {
        uiViewportDirty = false;
        if (uiHost == null || uiSettings == null) {
            return;
        }
        UiViewport next = createUiViewport();
        if (!uiHost.viewport().equals(next)) {
            uiHost.setViewport(next);
            overlays.invalidate();
            textInput.updateActiveImeCaretRectangle();
            Log.i(GameRenderer.TAG, "UI viewport: framebuffer=" + next.framebufferWidth() + "x"
                    + next.framebufferHeight()
                    + " scale=" + next.scale()
                    + " virtual=" + next.virtualWidth() + "x" + next.virtualHeight()
                    + " breakpoint=" + next.breakpoint()
                    + " contentScale=" + hostContentScale
                    + " safeInsets=[" + hostSafeLeft + "," + hostSafeTop + ","
                    + hostSafeRight + "," + hostSafeBottom + "]");
        }
    }

    void setHostMetrics(
            float contentScale,
            float safeLeft,
            float safeTop,
            float safeRight,
            float safeBottom,
            int viewWidth,
            int viewHeight) {
        hostContentScale = AndroidViewportMetrics.contentScale(contentScale);
        hostSafeLeft = AndroidViewportMetrics.inset(safeLeft);
        hostSafeTop = AndroidViewportMetrics.inset(safeTop);
        hostSafeRight = AndroidViewportMetrics.inset(safeRight);
        hostSafeBottom = AndroidViewportMetrics.inset(safeBottom);
        hostViewWidth = Math.max(0, viewWidth);
        hostViewHeight = Math.max(0, viewHeight);
        uiViewportDirty = true;
        renderer.commands.add(this::updateUiViewport);
    }

    boolean isModalActive() {
        return modalActive;
    }

    void dispatch(OverlayActions.MenuButton button) {
        input.dispatch(button);
    }

    void onUiPointer(int action, int pointerId, float x, float y, float width, float height) {
        input.onUiPointer(action, pointerId, x, y, width, height);
    }

    void cancelPointerInteractionsForResize() {
        input.cancelForResize();
    }

    void handleBackPressed() {
        input.handleBackPressed();
    }

    void onUiKeyEvent(UiKeyEvent event) {
        input.onUiKeyEvent(event);
    }

    void onUiAction(UiAction action) {
        input.onUiAction(action);
    }

    void openStartupScreenIfRequested() {
        menus.openStartupScreenIfRequested();
    }

    void onGameplayScreenClosed() {
        menus.onGameplayScreenClosed();
    }

    void openSignEditor(BlockPos position) {
        signEditor.open(position);
    }

    boolean pauseOpen() {
        return uiHost != null && uiHost.isOpen("pause");
    }

    String modalLabel() {
        if (signEditor.isOpen()) {
            return "SIGN";
        }
        if (uiHost == null || uiHost.topScreen() == null) {
            return "NONE";
        }
        return uiHost.topScreen().id().toUpperCase(Locale.ROOT);
    }

    boolean hasModalUi() {
        return signEditor.isOpen() || (uiHost != null && uiHost.topScreen() != null);
    }

    void refreshModalState() {
        boolean modal = hasModalUi();
        if (modal != modalActive) {
            modalActive = modal;
            overlays.markInteraction();
            overlays.forceAnimationWindow();
            overlays.invalidate();
            if (!modal) {
                input.clearPointerId();
            }
            renderer.runOnUiThread(renderer.uiCallbacks::onModalStateChanged);
        }
    }

    boolean hasModalUiForInput() {
        return hasModalUi();
    }

    void syncFrameworkTextInput() {
        textInput.syncFrameworkTextInput();
    }

    void syncFrameworkTextInput(boolean requestKeyboard) {
        textInput.syncFrameworkTextInput(requestKeyboard);
    }

    void updateActiveImeCaretRectangle() {
        textInput.updateActiveImeCaretRectangle();
    }

    /** 从 UI 线程上的 Android IME 桥接收标准化的事件。 */
    void onImeEvent(AndroidImeEvent event) {
        textInput.onImeEvent(event);
    }

    void invalidateOverlayCache() {
        overlays.invalidate();
    }

    void markUiInteraction() {
        overlays.markInteraction();
    }
}
