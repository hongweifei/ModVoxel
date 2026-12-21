package dev.modvoxel.android.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import dev.modvoxel.android.input.TouchControls;
import dev.modvoxel.android.input.TouchLayout;

/** 将触摸操纵杆、操作按钮和左上角菜单按钮绘制到覆盖画布上。 */
final class TouchOverlayRenderer {

    private static final TouchControls.Role[] BUTTONS = {
            TouchControls.Role.BUTTON_BREAK,
            TouchControls.Role.BUTTON_PLACE,
            TouchControls.Role.BUTTON_UP,
            TouchControls.Role.BUTTON_DOWN,
            TouchControls.Role.BUTTON_NEXT,
            TouchControls.Role.BUTTON_FLY
    };

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

    TouchOverlayRenderer(float density) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2.0f * density);
        text.setColor(Color.WHITE);
        text.setTextAlign(Paint.Align.CENTER);
        text.setFakeBoldText(true);
    }

    void setDensity(float density) {
        stroke.setStrokeWidth(2.0f * Math.max(1.0f, density));
    }

    void draw(
            Canvas canvas,
            int width,
            int height,
            TouchControls controls,
            OverlayActions actions,
            OverlayActions.MenuButton menuPressed) {
        if (width <= 0 || height <= 0) {
            return;
        }
        if (actions != null && actions.isModalActive()) {
            return;
        }
        drawJoystick(canvas, width, height, controls);
        for (TouchControls.Role role : BUTTONS) {
            drawButton(canvas, role, width, height, controls);
        }
        for (OverlayActions.MenuButton button : OverlayMenuLayout.MENU_BUTTONS) {
            drawMenuButton(canvas, button, width, height, menuPressed);
        }
    }

    private void drawJoystick(
            Canvas canvas, int width, int height, TouchControls controls) {
        float centerX = TouchLayout.joystickCenterX(width);
        float centerY = TouchLayout.joystickCenterY(height);
        float radius = TouchLayout.joystickRadius(width, height);
        boolean active = controls.joystickActive();
        fill.setColor(Color.argb(active ? 70 : 40, 255, 255, 255));
        canvas.drawCircle(centerX, centerY, radius, fill);
        stroke.setColor(Color.argb(160, 255, 255, 255));
        canvas.drawCircle(centerX, centerY, radius, stroke);
        float knobX = centerX + controls.strafe() * radius;
        float knobY = centerY - controls.forward() * radius;
        fill.setColor(Color.argb(active ? 150 : 90, 255, 255, 255));
        canvas.drawCircle(knobX, knobY, radius * 0.38f, fill);
    }

    private void drawButton(
            Canvas canvas, TouchControls.Role role, int width, int height, TouchControls controls) {
        float centerX = TouchLayout.buttonCenterX(role, width, height);
        float centerY = TouchLayout.buttonCenterY(role, width, height);
        float radius = TouchLayout.buttonRadius(width, height);
        boolean held = controls.isHeld(role);
        fill.setColor(Color.argb(held ? 140 : 70, 40, 40, 40));
        canvas.drawCircle(centerX, centerY, radius, fill);
        stroke.setColor(Color.argb(held ? 230 : 150, 255, 255, 255));
        canvas.drawCircle(centerX, centerY, radius, stroke);
        text.setTextSize(radius * 0.52f);
        canvas.drawText(label(role), centerX, centerY + radius * 0.18f, text);
    }

    private void drawMenuButton(
            Canvas canvas,
            OverlayActions.MenuButton button,
            int width,
            int height,
            OverlayActions.MenuButton menuPressed) {
        float radius = OverlayMenuLayout.radius(width, height);
        float centerX = OverlayMenuLayout.centerX(button, width, radius);
        float centerY = OverlayMenuLayout.centerY(height, radius);
        boolean pressed = menuPressed == button;
        fill.setColor(Color.argb(pressed ? 170 : 85, 35, 35, 40));
        canvas.drawRect(centerX - radius, centerY - radius, centerX + radius, centerY + radius, fill);
        stroke.setColor(Color.argb(pressed ? 255 : 170, 255, 255, 255));
        canvas.drawRect(centerX - radius, centerY - radius, centerX + radius, centerY + radius, stroke);
        text.setTextSize(radius * 0.66f);
        canvas.drawText(button.label(), centerX, centerY + radius * 0.34f, text);
    }

    private static String label(TouchControls.Role role) {
        return switch (role) {
            case BUTTON_BREAK -> "BREAK";
            case BUTTON_PLACE -> "PLACE";
            case BUTTON_UP -> "UP";
            case BUTTON_DOWN -> "DOWN";
            case BUTTON_NEXT -> "NEXT";
            case BUTTON_FLY -> "FLY";
            default -> "";
        };
    }
}
