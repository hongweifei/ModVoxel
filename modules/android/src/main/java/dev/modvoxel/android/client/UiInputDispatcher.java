package dev.modvoxel.android.client;

import android.util.Log;
import android.view.MotionEvent;

import dev.modvoxel.android.ui.AndroidViewportMetrics;
import dev.modvoxel.android.ui.OverlayActions;
import dev.modvoxel.client.ui.UiAction;
import dev.modvoxel.client.ui.UiKey;
import dev.modvoxel.client.ui.UiKeyEvent;
import dev.modvoxel.client.ui.UiPointerEvent;
import dev.modvoxel.client.ui.UiViewport;

import java.util.Objects;

/** 将触摸、按键、操作、后退和覆盖菜单事件路由到 GL 线程。 */
final class UiInputDispatcher {

    private final UiCoordinator ui;
    private final GameRenderer renderer;

    private int uiPointerId = -1;
    private float uiPointerX;
    private float uiPointerY;

    UiInputDispatcher(UiCoordinator ui, GameRenderer renderer) {
        this.ui = ui;
        this.renderer = renderer;
    }

    void dispatch(OverlayActions.MenuButton button) {
        renderer.commands.add(() -> dispatchMenu(button));
    }

    void onUiPointer(int action, int pointerId, float x, float y, float width, float height) {
        float normalizedX = AndroidViewportMetrics.normalizeCoordinate(x, width);
        float normalizedY = AndroidViewportMetrics.normalizeCoordinate(y, height);
        renderer.commands.add(() -> handleUiPointer(action, pointerId, normalizedX, normalizedY));
    }

    void clearPointerId() {
        uiPointerId = -1;
    }

    void cancelForResize() {
        renderer.touchControls.cancel();
        if (uiPointerId != -1 && ui.uiHost != null) {
            ui.uiHost.pointerMove(-10000.0f, -10000.0f, false, false, false);
            ui.uiHost.pointerRelease(-10000.0f, -10000.0f,
                    UiPointerEvent.Button.LEFT, false, false, false);
        }
        uiPointerId = -1;
        ui.refreshModalState();
    }

    void handleBackPressed() {
        renderer.commands.add(() -> {
            ui.overlays.markInteraction();
            if (ui.signEditor.isOpen()) {
                ui.signEditor.close(false);
            } else if (ui.uiHost != null && ui.uiHost.topScreen() != null) {
                ui.uiHost.key(UiKeyEvent.of(UiKey.ESCAPE));
                ui.refreshModalState();
            } else {
                ui.menus.requestPauseMenu();
            }
            ui.syncFrameworkTextInput();
        });
    }

    void onUiKeyEvent(UiKeyEvent event) {
        Objects.requireNonNull(event, "event");
        renderer.commands.add(() -> {
            ui.overlays.markInteraction();
            if (ui.uiHost != null && ui.uiHost.key(event)) {
                ui.refreshModalState();
            }
            ui.syncFrameworkTextInput();
        });
    }

    void onUiAction(UiAction action) {
        Objects.requireNonNull(action, "action");
        renderer.commands.add(() -> {
            ui.overlays.markInteraction();
            if (ui.uiHost != null && ui.uiHost.button(action)) {
                ui.refreshModalState();
            }
            ui.syncFrameworkTextInput();
        });
    }

    private void dispatchMenu(OverlayActions.MenuButton button) {
        switch (button) {
            case PAUSE -> ui.menus.requestPauseMenu();
            case INVENTORY -> ui.inventory.request();
            case DEBUG -> {
                boolean enabled = ui.debug.toggleOverlay();
                ui.overlays.forceAnimationWindow();
                ui.overlays.invalidate();
                Log.i(GameRenderer.TAG, "Debug overlay " + (enabled ? "enabled" : "disabled"));
            }
            case QUALITY -> renderer.gl.applyQuality(renderer.gl.qualityPreset.next(), true);
        }
    }

    private void handleUiPointer(
            int action, int pointerId, float normalizedX, float normalizedY) {
        int width = renderer.gl.surfaceWidth;
        int height = renderer.gl.surfaceHeight;
        if (width <= 0 || height <= 0) {
            return;
        }
        float x = normalizedX * width;
        float y = normalizedY * height;
        if (ui.signEditor.isOpen()) {
            ui.signEditor.handleTouch(action, x, y, width, height);
            return;
        }
        if (ui.uiHost == null || ui.uiHost.topScreen() == null) {
            return;
        }
        UiViewport viewport = ui.uiHost.viewport();
        float vx = viewport.toVirtualX(x);
        float vy = viewport.toVirtualY(y);
        ui.overlays.markInteraction();
        switch (action) {
            case MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (uiPointerId == -1) {
                    uiPointerId = pointerId;
                    uiPointerX = vx;
                    uiPointerY = vy;
                    ui.uiHost.pointerMove(vx, vy, false, false, false);
                    ui.uiHost.pointerPress(vx, vy, UiPointerEvent.Button.LEFT, false, false, false);
                }
            }
            case MotionEvent.ACTION_MOVE -> {
                if (pointerId == uiPointerId) {
                    uiPointerX = vx;
                    uiPointerY = vy;
                    ui.uiHost.pointerMove(vx, vy, false, false, false);
                }
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (pointerId == uiPointerId) {
                    uiPointerX = vx;
                    uiPointerY = vy;
                    ui.uiHost.pointerMove(vx, vy, false, false, false);
                    ui.uiHost.pointerRelease(vx, vy, UiPointerEvent.Button.LEFT, false, false, false);
                    uiPointerId = -1;
                    ui.refreshModalState();
                }
            }
            case MotionEvent.ACTION_CANCEL -> {
                if (uiPointerId != -1) {
                    ui.uiHost.pointerMove(-10000.0f, -10000.0f, false, false, false);
                    ui.uiHost.pointerRelease(-10000.0f, -10000.0f,
                            UiPointerEvent.Button.LEFT, false, false, false);
                    uiPointerId = -1;
                    ui.refreshModalState();
                }
            }
            default -> {
            }
        }
        boolean revealKeyboard = action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_POINTER_UP;
        ui.syncFrameworkTextInput(revealKeyboard);
    }
}
