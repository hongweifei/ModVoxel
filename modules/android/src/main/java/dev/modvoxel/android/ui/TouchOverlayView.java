package dev.modvoxel.android.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;

import dev.modvoxel.android.input.TouchControls;

/**
 * 虚拟操纵杆、操作按钮和顶级 UI 按钮的透明覆盖主机。绘图委托给 {@link TouchOverlayRenderer}；原始多点触摸路由被委托给 {@link TouchOverlayInputHandler}。
 */
public final class TouchOverlayView extends View {

    private final TouchControls controls;
    private final OverlayActions actions;
    private final TouchOverlayRenderer renderer;
    private final TouchOverlayInputHandler input;

    public TouchOverlayView(Context context, TouchControls controls) {
        this(context, controls, null);
    }

    public TouchOverlayView(Context context, TouchControls controls, OverlayActions actions) {
        super(context);
        this.controls = controls;
        this.actions = actions;
        this.renderer = new TouchOverlayRenderer(
                context.getResources().getDisplayMetrics().density);
        this.input = new TouchOverlayInputHandler(controls, actions);
        setClickable(true);
        setFocusable(false);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (width != oldWidth || height != oldHeight) {
            input.reset();
            renderer.setDensity(getResources().getDisplayMetrics().density);
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        renderer.draw(canvas, getWidth(), getHeight(), controls, actions, input.menuPressed());
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (input.onTouchEvent(event, getWidth(), getHeight(), this::invalidate)) {
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
