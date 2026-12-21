package dev.modvoxel.android.client;

import dev.modvoxel.android.game.AndroidPlayer;
import dev.modvoxel.client.render.HudOverlaySource;
import dev.modvoxel.client.ui.DebugInfo;
import dev.modvoxel.client.ui.HudState;
import dev.modvoxel.client.ui.SignEditorRenderer;
import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.client.ui.UiCanvas;
import dev.modvoxel.client.ui.UiMesh;
import dev.modvoxel.client.ui.UiOverlayComposer;
import dev.modvoxel.client.world.ProceduralAtlas;

/** 构建缓存组合的 HUD/UI 覆盖网格并拥有覆盖动画计时。 */
final class UiOverlayCache {

    private static final long HUD_ANIMATION_INTERVAL_NANOS = 1_000_000_000L;
    private static final long OVERLAY_ANIMATION_WINDOW_NANOS = 1_500_000_000L;
    private static final long UI_INTERACTION_ANIMATION_NANOS = 500_000_000L;

    private final UiCoordinator ui;
    private final GameRenderer renderer;

    private UiCanvas overlayCanvas;
    private int overlayCanvasWidth = -1;
    private int overlayCanvasHeight = -1;
    private UiMesh cachedOverlayUi;
    private int cachedOverlayWidth = -1;
    private int cachedOverlayHeight = -1;
    private ProceduralAtlas cachedOverlayAtlas;
    private TextRenderer cachedOverlayText;
    private HudState cachedOverlayHudState;
    private String cachedOverlayThemeId = "";
    private String cachedOverlayLanguage = "";
    private boolean cachedOverlayReducedMotion;
    private float cachedOverlayScale = -1.0f;
    private boolean cachedOverlayDebug;
    private long cachedOverlayLastBuildNanos;
    private long overlayRevision;
    private long overlayForceAnimationUntilNanos;
    private long uiInteractionAnimationUntilNanos;

    final HudOverlaySource overlaySource = new HudOverlaySource() {
        @Override
        public long version() {
            return overlayRevision;
        }

        @Override
        public UiMesh buildUi(
                int width, int height, ProceduralAtlas currentAtlas, TextRenderer text) {
            if (ui.signEditor.isOpen()) {
                return SignEditorRenderer.render(
                        ui.signEditor.editor().model(), width, height,
                        ui.signEditor.mouseX(), ui.signEditor.mouseY(), text);
            }
            return buildOverlayUi(width, height, currentAtlas, text, ui.debug.currentFrameDebug);
        }
    };

    UiOverlayCache(UiCoordinator ui, GameRenderer renderer) {
        this.ui = ui;
        this.renderer = renderer;
    }

    void forceAnimationWindow() {
        overlayForceAnimationUntilNanos = System.nanoTime() + OVERLAY_ANIMATION_WINDOW_NANOS;
    }

    void markInteraction() {
        uiInteractionAnimationUntilNanos = System.nanoTime() + UI_INTERACTION_ANIMATION_NANOS;
    }

    void invalidate() {
        cachedOverlayUi = null;
        cachedOverlayHudState = null;
        overlayRevision++;
    }

    UiMesh buildOverlayUi(
            int width, int height, ProceduralAtlas currentAtlas, TextRenderer text, DebugInfo debug) {
        if (ui.uiHost == null) {
            return UiMesh.EMPTY;
        }
        BenchmarkCoordinator bench = renderer.bench;
        long uiStart = System.nanoTime();
        boolean trackAlloc = bench.enabled && bench.recorder != null;
        int uiAllocBefore = trackAlloc ? android.os.Debug.getThreadAllocSize() : 0;
        boolean modal = ui.hasModalUi();
        AndroidPlayer player = renderer.session.player;
        HudState hudState = !modal && player != null && currentAtlas != null
                ? player.hudState(currentAtlas) : null;
        long now = System.nanoTime();
        // 模态界面和空闲 HUD 只需要在交互或交互时不断重建
        // 动画。之前任何打开的界面 （`uiHost.size() > 0`）都会强制完全重建 UI 网格
        // 每帧，即使暂停时，也会持续燃烧 CPU 并分配新的 UiMesh。
        boolean animating = debug != null || ui.uiHost.tooltipVisible()
                || now < overlayForceAnimationUntilNanos
                || now < uiInteractionAnimationUntilNanos;
        String themeId = ui.uiHost.theme().id();
        String language = ui.uiHost.strings().languageCode();
        boolean reducedMotion = ui.uiHost.reducedMotion();
        float scale = ui.uiHost.viewport().scale();
        boolean contentChanged = cachedOverlayUi == null
                || cachedOverlayWidth != width
                || cachedOverlayHeight != height
                || cachedOverlayAtlas != currentAtlas
                || cachedOverlayText != text
                || cachedOverlayHudState != hudState
                || cachedOverlayDebug != (debug != null)
                || !cachedOverlayThemeId.equals(themeId)
                || !cachedOverlayLanguage.equals(language)
                || cachedOverlayReducedMotion != reducedMotion
                || Math.abs(cachedOverlayScale - scale) > 1.0e-4f;
        if (!animating && !contentChanged
                && now - cachedOverlayLastBuildNanos < HUD_ANIMATION_INTERVAL_NANOS) {
            bench.lastUiBuildNanos += System.nanoTime() - uiStart;
            if (trackAlloc) {
                bench.lastUiAllocBytes += Math.max(0L,
                        (long) android.os.Debug.getThreadAllocSize() - uiAllocBefore);
            }
            return cachedOverlayUi;
        }
        if (overlayCanvas == null || overlayCanvasWidth != width || overlayCanvasHeight != height) {
            overlayCanvas = new UiCanvas(width, height);
            overlayCanvasWidth = width;
            overlayCanvasHeight = height;
        } else {
            overlayCanvas.reset();
        }
        UiOverlayComposer.paint(overlayCanvas, ui.uiHost, text, hudState, debug,
                ui.debug.history, ui.uiRegistry);
        UiMesh mesh = UiMesh.of(overlayCanvas);
        cachedOverlayUi = mesh;
        cachedOverlayWidth = width;
        cachedOverlayHeight = height;
        cachedOverlayAtlas = currentAtlas;
        cachedOverlayText = text;
        cachedOverlayHudState = hudState;
        cachedOverlayThemeId = themeId;
        cachedOverlayLanguage = language;
        cachedOverlayReducedMotion = reducedMotion;
        cachedOverlayScale = scale;
        cachedOverlayDebug = debug != null;
        cachedOverlayLastBuildNanos = System.nanoTime();
        overlayRevision++;
        bench.lastUiBuildNanos += cachedOverlayLastBuildNanos - uiStart;
        if (trackAlloc) {
            bench.lastUiAllocBytes += Math.max(0L,
                    (long) android.os.Debug.getThreadAllocSize() - uiAllocBefore);
        }
        return mesh;
    }
}
