package dev.modvoxel.android.ui;

import android.view.MotionEvent;

import dev.modvoxel.android.input.TouchControls;

import java.util.Objects;

/**
 * 将原始多点触控事件从透明覆盖层路由到活动模式 UI 或 {@link TouchControls} 和左上角菜单按钮。独立于游戏指针跟踪菜单指针。
 */
final class TouchOverlayInputHandler {

    private final TouchControls controls;
    private final OverlayActions actions;
    private int menuPointer = -1;
    private OverlayActions.MenuButton menuPressed;

    TouchOverlayInputHandler(TouchControls controls, OverlayActions actions) {
        this.controls = Objects.requireNonNull(controls, "controls");
        this.actions = actions;
    }

    OverlayActions.MenuButton menuPressed() {
        return menuPressed;
    }

    void reset() {
        menuPointer = -1;
        menuPressed = null;
        controls.cancel();
    }

    /**
     * 可处理 1 个 MotionEvent。消耗时返回 true；false 表示默认视图路径应该处理它。
     */
    boolean onTouchEvent(MotionEvent event, int width, int height, Runnable invalidate) {
        int action = event.getActionMasked();
        if (width <= 0 || height <= 0) {
            return true;
        }
        if (actions != null && actions.isModalActive()) {
            if (action == MotionEvent.ACTION_MOVE) {
                for (int index = 0; index < event.getPointerCount(); index++) {
                    actions.onUiPointer(action, event.getPointerId(index),
                            event.getX(index), event.getY(index), width, height);
                }
            } else {
                int index = event.getActionIndex();
                actions.onUiPointer(action, event.getPointerId(index),
                        event.getX(index), event.getY(index), width, height);
            }
            // 当模态 GL 渲染的 UI 拥有输入时，覆盖层不绘制任何内容。
            return true;
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                int index = event.getActionIndex();
                float x = event.getX(index);
                float y = event.getY(index);
                OverlayActions.MenuButton menu =
                        OverlayMenuLayout.menuAt(x, y, width, height);
                if (menu != null) {
                    menuPointer = event.getPointerId(index);
                    menuPressed = menu;
                    invalidate.run();
                    return true;
                }
                if (controls.pointerDown(
                        event.getPointerId(index), x, y, width, height)) {
                    invalidate.run();
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE -> {
                int count = event.getPointerCount();
                boolean changed = false;
                for (int index = 0; index < count; index++) {
                    float x = event.getX(index);
                    float y = event.getY(index);
                    if (menuPressed != null && event.getPointerId(index) == menuPointer) {
                        OverlayActions.MenuButton current =
                                OverlayMenuLayout.menuAt(x, y, width, height);
                        if (current != menuPressed) {
                            menuPressed = current;
                            changed = true;
                        }
                        continue;
                    }
                    if (controls.pointerMove(
                            event.getPointerId(index), x, y, width, height)) {
                        changed = true;
                    }
                }
                if (changed) {
                    invalidate.run();
                }
                return true;
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                int index = event.getActionIndex();
                float x = event.getX(index);
                float y = event.getY(index);
                if (menuPressed != null && event.getPointerId(index) == menuPointer) {
                    OverlayActions.MenuButton pressed = menuPressed;
                    menuPointer = -1;
                    menuPressed = null;
                    invalidate.run();
                    if (OverlayMenuLayout.menuAt(x, y, width, height) == pressed
                            && actions != null) {
                        actions.dispatch(pressed);
                    }
                    return true;
                }
                if (controls.pointerUp(event.getPointerId(index))) {
                    invalidate.run();
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL -> {
                if (menuPointer != -1) {
                    menuPointer = -1;
                    menuPressed = null;
                    invalidate.run();
                }
                controls.cancel();
                invalidate.run();
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
