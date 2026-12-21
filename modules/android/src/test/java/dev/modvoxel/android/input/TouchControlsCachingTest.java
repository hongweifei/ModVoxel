package dev.modvoxel.android.input;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TouchControlsCachingTest {

    private static final int WIDTH = 1920;
    private static final int HEIGHT = 1080;

    @Test
    void touchSnapshotsAndVisualChangesReuseAndInvalidateCorrectly() {
        lookDragDoesNotRequestOverlayRedraw();
        idleSnapshotsReuseImmutableInstance();
        joystickChangesReportVisualUpdates();
    }

    void lookDragDoesNotRequestOverlayRedraw() {
        TouchControls controls = new TouchControls(0.1f);
        assertFalse(controls.pointerDown(7, 1500.0f, 300.0f, WIDTH, HEIGHT));
        assertFalse(controls.pointerMove(7, 1520.0f, 310.0f, WIDTH, HEIGHT));
        TouchSnapshot snapshot = controls.snapshot();
        assertEquals(-2.0f, snapshot.lookYawDegrees(), 1.0e-5f);
        assertEquals(-1.0f, snapshot.lookPitchDegrees(), 1.0e-5f);
        assertFalse(controls.pointerUp(7));
    }

    void idleSnapshotsReuseImmutableInstance() {
        TouchControls controls = new TouchControls(0.1f);
        TouchSnapshot first = controls.snapshot();
        TouchSnapshot second = controls.snapshot();
        assertSame(first, second);
        assertSame(TouchSnapshot.EMPTY, first);
    }

    void joystickChangesReportVisualUpdates() {
        TouchControls controls = new TouchControls(0.1f);
        float centerX = TouchLayout.joystickCenterX(WIDTH);
        float centerY = TouchLayout.joystickCenterY(HEIGHT);
        assertTrue(controls.pointerDown(3, centerX, centerY, WIDTH, HEIGHT));
        assertTrue(controls.pointerMove(3, centerX + 100.0f, centerY - 100.0f, WIDTH, HEIGHT));
        assertTrue(controls.pointerUp(3));
    }
}
