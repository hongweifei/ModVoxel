package dev.modvoxel.android.input;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TouchControlsTest {

    private static final float WIDTH = 1600.0f;
    private static final float HEIGHT = 720.0f;
    private static final TouchControls.Role[] BUTTON_ROLES = {
            TouchControls.Role.BUTTON_BREAK,
            TouchControls.Role.BUTTON_PLACE,
            TouchControls.Role.BUTTON_UP,
            TouchControls.Role.BUTTON_DOWN,
            TouchControls.Role.BUTTON_NEXT,
            TouchControls.Role.BUTTON_FLY
    };

    @Test
    void joystickAndLookPointersClampResetAndCancel() {
        joystickMapsVectorClampsAndResetsOnRelease();
        supportsJoystickAndLookPointersSimultaneously();
        cancelResetsPointersButtonsAndPendingEdges();
    }

    void joystickMapsVectorClampsAndResetsOnRelease() {
        TouchControls controls = new TouchControls(0.1f);
        float cx = TouchLayout.joystickCenterX(WIDTH);
        float cy = TouchLayout.joystickCenterY(HEIGHT);
        float radius = TouchLayout.joystickRadius(WIDTH, HEIGHT);

        controls.pointerDown(1, cx + radius * 0.5f, cy - radius * 0.25f, WIDTH, HEIGHT);
        assertTrue(controls.joystickActive());
        assertEquals(0.5f, controls.strafe(), 1.0e-4f);
        assertEquals(0.25f, controls.forward(), 1.0e-4f);

        // 移动到半径之外会将矢量限制在单位圆内。
        controls.pointerMove(1, cx + radius * 3.0f, cy - radius * 4.0f, WIDTH, HEIGHT);
        float length = (float) Math.sqrt(
                controls.strafe() * controls.strafe() + controls.forward() * controls.forward());
        assertEquals(1.0f, length, 1.0e-4f);

        TouchSnapshot snapshot = controls.snapshot();
        assertEquals(0.6f, snapshot.strafe(), 1.0e-4f);
        assertEquals(0.8f, snapshot.forward(), 1.0e-4f);

        controls.pointerUp(1);
        assertFalse(controls.joystickActive());
        TouchSnapshot released = controls.snapshot();
        assertEquals(0.0f, released.forward(), 0.0f);
        assertEquals(0.0f, released.strafe(), 0.0f);
    }

    void supportsJoystickAndLookPointersSimultaneously() {
        TouchControls controls = new TouchControls(0.1f);
        float cx = TouchLayout.joystickCenterX(WIDTH);
        float cy = TouchLayout.joystickCenterY(HEIGHT);
        float radius = TouchLayout.joystickRadius(WIDTH, HEIGHT);

        controls.pointerDown(1, cx + radius * 0.2f, cy, WIDTH, HEIGHT);
        controls.pointerDown(2, 1000.0f, 400.0f, WIDTH, HEIGHT);
        controls.pointerMove(2, 1020.0f, 380.0f, WIDTH, HEIGHT);

        TouchSnapshot snapshot = controls.snapshot();
        assertEquals(0.2f, snapshot.strafe(), 1.0e-4f);
        assertEquals(0.0f, snapshot.forward(), 1.0e-4f);
        // 向右拖动向右转（负偏航）；向上拖动查找向上（正音高）。
        assertEquals(-2.0f, snapshot.lookYawDegrees(), 1.0e-4f);
        assertEquals(2.0f, snapshot.lookPitchDegrees(), 1.0e-4f);

        TouchSnapshot next = controls.snapshot();
        assertEquals(0.0f, next.lookYawDegrees(), 0.0f);
        assertEquals(0.0f, next.lookPitchDegrees(), 0.0f);
        assertEquals(0.2f, next.strafe(), 1.0e-4f);

        controls.pointerUp(2);
        TouchSnapshot afterLookRelease = controls.snapshot();
        assertEquals(0.2f, afterLookRelease.strafe(), 1.0e-4f);
    }

    @Test
    void actionButtonsFlightAndHotbarEmitOneShotEdgesAndMapScaledHits() {
        breakAndPlaceAreOneShotEdgesAndButtonsTrackHeldState();
        flyButtonAndDoubleTapUpToggleFlight();
        quickTapsOnUpAndDownAreVisibleForOneSnapshot();
        hotbarTapSelectsSlotAndNextButtonQueuesCycle();
        hotbarHitTestingMapsScaledBufferCoordinatesBackToViewPixels();
    }

    void breakAndPlaceAreOneShotEdgesAndButtonsTrackHeldState() {
        TouchControls controls = new TouchControls(0.1f);
        float breakX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_BREAK, WIDTH, HEIGHT);
        float breakY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_BREAK, WIDTH, HEIGHT);
        float upX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_UP, WIDTH, HEIGHT);
        float upY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_UP, WIDTH, HEIGHT);
        float placeX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_PLACE, WIDTH, HEIGHT);
        float placeY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_PLACE, WIDTH, HEIGHT);
        float downX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_DOWN, WIDTH, HEIGHT);
        float downY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_DOWN, WIDTH, HEIGHT);

        controls.pointerDown(5, breakX, breakY, WIDTH, HEIGHT);
        controls.pointerDown(6, placeX, placeY, WIDTH, HEIGHT);
        controls.pointerDown(7, upX, upY, WIDTH, HEIGHT);
        controls.pointerDown(8, downX, downY, WIDTH, HEIGHT);

        TouchSnapshot first = controls.snapshot();
        assertTrue(first.breakPressed());
        assertTrue(first.placePressed());
        assertTrue(first.upHeld());
        assertTrue(first.downHeld());
        assertFalse(first.flyToggled());

        TouchSnapshot second = controls.snapshot();
        assertFalse(second.breakPressed());
        assertFalse(second.placePressed());
        assertTrue(second.upHeld());
        assertTrue(second.downHeld());

        controls.pointerUp(7);
        controls.pointerUp(8);
        TouchSnapshot released = controls.snapshot();
        assertFalse(released.upHeld());
        assertFalse(released.downHeld());
    }

    void flyButtonAndDoubleTapUpToggleFlight() {
        long[] now = {1_000_000_000L};
        TouchControls controls = new TouchControls(0.1f, () -> now[0]);
        float flyX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_FLY, WIDTH, HEIGHT);
        float flyY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_FLY, WIDTH, HEIGHT);
        float upX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_UP, WIDTH, HEIGHT);
        float upY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_UP, WIDTH, HEIGHT);

        controls.pointerDown(1, flyX, flyY, WIDTH, HEIGHT);
        assertTrue(controls.snapshot().flyToggled());
        assertFalse(controls.snapshot().flyToggled());
        controls.pointerUp(1);

        // 单击 UP 不会切换。
        controls.pointerDown(2, upX, upY, WIDTH, HEIGHT);
        assertFalse(controls.snapshot().flyToggled());
        controls.pointerUp(2);

        // 300 毫秒内第二次 UP 点击可切换飞行并消耗一次。
        now[0] += 150_000_000L;
        controls.pointerDown(3, upX, upY, WIDTH, HEIGHT);
        assertTrue(controls.snapshot().flyToggled());
        assertFalse(controls.snapshot().flyToggled());
        controls.pointerUp(3);

        // 缓慢的第二次点击不会切换。
        now[0] += 1_000_000_000L;
        controls.pointerDown(4, upX, upY, WIDTH, HEIGHT);
        assertFalse(controls.snapshot().flyToggled());
        controls.pointerUp(4);
        now[0] += 400_000_000L;
        controls.pointerDown(5, upX, upY, WIDTH, HEIGHT);
        assertFalse(controls.snapshot().flyToggled());
        controls.pointerUp(5);
    }

    void quickTapsOnUpAndDownAreVisibleForOneSnapshot() {
        TouchControls controls = new TouchControls(0.1f);
        float upX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_UP, WIDTH, HEIGHT);
        float upY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_UP, WIDTH, HEIGHT);
        float downX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_DOWN, WIDTH, HEIGHT);
        float downY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_DOWN, WIDTH, HEIGHT);

        controls.pointerDown(1, upX, upY, WIDTH, HEIGHT);
        controls.pointerUp(1);
        TouchSnapshot up = controls.snapshot();
        assertTrue(up.upHeld());
        assertFalse(up.downHeld());
        assertFalse(controls.snapshot().upHeld());

        controls.pointerDown(2, downX, downY, WIDTH, HEIGHT);
        controls.pointerUp(2);
        TouchSnapshot down = controls.snapshot();
        assertTrue(down.downHeld());
        assertFalse(down.upHeld());
        assertFalse(controls.snapshot().downHeld());
    }

    @Test
    void layoutsAvoidOverlapAndStayReachableAcrossOrientationAndDensity() {
        buttonLayoutDoesNotOverlapAcrossLandscapeSizes();
        sensitivityUpdatesForDensityChangesAndPortraitTargetsStayReachable();
    }

    void buttonLayoutDoesNotOverlapAcrossLandscapeSizes() {
        float[][] sizes = {
                {2560.0f, 1600.0f},
                {2400.0f, 1080.0f},
                {2340.0f, 1080.0f},
                {1920.0f, 1080.0f},
                {1600.0f, 720.0f}
        };
        for (float[] size : sizes) {
            float width = size[0];
            float height = size[1];
            float radius = TouchLayout.buttonRadius(width, height);
            float hitRadius = radius * 1.15f;
            for (int i = 0; i < BUTTON_ROLES.length; i++) {
                float xi = TouchLayout.buttonCenterX(BUTTON_ROLES[i], width, height);
                float yi = TouchLayout.buttonCenterY(BUTTON_ROLES[i], width, height);
                assertTrue(xi - hitRadius >= 0.0f, "button outside left at " + width + "x" + height);
                assertTrue(xi + hitRadius <= width, "button outside right at " + width + "x" + height);
                assertTrue(yi - hitRadius >= 0.0f, "button outside top at " + width + "x" + height);
                assertTrue(yi + hitRadius <= height, "button outside bottom at " + width + "x" + height);
                for (int j = i + 1; j < BUTTON_ROLES.length; j++) {
                    float xj = TouchLayout.buttonCenterX(BUTTON_ROLES[j], width, height);
                    float yj = TouchLayout.buttonCenterY(BUTTON_ROLES[j], width, height);
                    float dx = xi - xj;
                    float dy = yi - yj;
                    assertTrue(Math.hypot(dx, dy) >= 2.0f * hitRadius,
                            "buttons overlap at " + width + "x" + height);
                }
            }
        }
    }

    void sensitivityUpdatesForDensityChangesAndPortraitTargetsStayReachable() {
        TouchControls controls = new TouchControls(0.1f);
        controls.setSensitivityDegreesPerPixel(0.2f);
        assertEquals(0.2f, controls.sensitivityDegreesPerPixel(), 1.0e-6f);
        controls.pointerDown(1, 1000.0f, 400.0f, WIDTH, HEIGHT);
        controls.pointerMove(1, 1020.0f, 380.0f, WIDTH, HEIGHT);
        TouchSnapshot look = controls.snapshot();
        assertEquals(-4.0f, look.lookYawDegrees(), 1.0e-4f);
        assertEquals(4.0f, look.lookPitchDegrees(), 1.0e-4f);
        controls.pointerUp(1);

        float[][] portraitSizes = {
                {720.0f, 1280.0f},
                {1080.0f, 1920.0f},
                {1600.0f, 2560.0f}
        };
        for (float[] size : portraitSizes) {
            float width = size[0];
            float height = size[1];
            float radius = TouchLayout.buttonRadius(width, height);
            float hitRadius = radius * 1.15f;
            for (TouchControls.Role role : BUTTON_ROLES) {
                float x = TouchLayout.buttonCenterX(role, width, height);
                float y = TouchLayout.buttonCenterY(role, width, height);
                assertTrue(x - hitRadius >= 0.0f, "portrait button outside left at " + width + "x" + height);
                assertTrue(x + hitRadius <= width, "portrait button outside right at " + width + "x" + height);
                assertTrue(y - hitRadius >= 0.0f, "portrait button outside top at " + width + "x" + height);
                assertTrue(y + hitRadius <= height, "portrait button outside bottom at " + width + "x" + height);
            }
            float slot = TouchLayout.hotbarSlotSize(height);
            float total = 9 * slot + 8 * TouchLayout.hotbarGap(height);
            float hotbarLeft = TouchLayout.hotbarStartX(width, height);
            float hotbarTop = TouchLayout.hotbarTop(height);
            assertTrue(hotbarLeft >= 0.0f,
                    "portrait hotbar outside left at " + width + "x" + height);
            assertTrue(total <= width, "portrait hotbar wider than screen at " + width + "x" + height);
            for (TouchControls.Role role : BUTTON_ROLES) {
                float x = TouchLayout.buttonCenterX(role, width, height);
                float y = TouchLayout.buttonCenterY(role, width, height);
                boolean overlapsHotbar = x + hitRadius > hotbarLeft
                        && x - hitRadius < hotbarLeft + total
                        && y + hitRadius > hotbarTop
                        && y - hitRadius < hotbarTop + slot;
                assertFalse(overlapsHotbar,
                        "portrait " + role + " overlaps hotbar at " + width + "x" + height);
            }
            TouchControls portraitControls = new TouchControls(0.1f);
            float tapX = hotbarLeft + slot * 0.5f;
            float tapY = hotbarTop + slot * 0.5f;
            portraitControls.pointerDown(4, tapX, tapY, width, height);
            assertEquals(0, portraitControls.snapshot().selectedSlot());
            portraitControls.cancel();
        }
    }

    void hotbarTapSelectsSlotAndNextButtonQueuesCycle() {
        TouchControls controls = new TouchControls(0.1f);
        float slot = TouchLayout.hotbarSlotSize(HEIGHT);
        float gap = TouchLayout.hotbarGap(HEIGHT);
        float startX = TouchLayout.hotbarStartX(WIDTH, HEIGHT);
        float top = TouchLayout.hotbarTop(HEIGHT);
        int index = 4;
        float tapX = startX + index * (slot + gap) + slot * 0.5f;
        float tapY = top + slot * 0.5f;

        controls.pointerDown(9, tapX, tapY, WIDTH, HEIGHT);
        TouchSnapshot tapped = controls.snapshot();
        assertEquals(4, tapped.selectedSlot());
        assertEquals(-1, controls.snapshot().selectedSlot());
        // 热键栏指针不会移动相机。
        controls.pointerMove(9, tapX + 50.0f, tapY - 30.0f, WIDTH, HEIGHT);
        assertEquals(0.0f, controls.snapshot().lookYawDegrees(), 0.0f);
        controls.pointerUp(9);

        float nextX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_NEXT, WIDTH, HEIGHT);
        float nextY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_NEXT, WIDTH, HEIGHT);
        controls.pointerDown(10, nextX, nextY, WIDTH, HEIGHT);
        assertTrue(controls.snapshot().cycleHotbar());
        assertFalse(controls.snapshot().cycleHotbar());
        controls.pointerUp(10);
    }

    void hotbarHitTestingMapsScaledBufferCoordinatesBackToViewPixels() {
        TouchControls controls = new TouchControls(0.1f);
        controls.setHudScale(0.75f);
        float width = 2560.0f;
        float height = 1600.0f;
        float bufferWidth = width * 0.75f;
        float bufferHeight = height * 0.75f;
        float slot = TouchLayout.hotbarSlotSize(bufferHeight) / 0.75f;
        float gap = TouchLayout.hotbarGap(bufferHeight) / 0.75f;
        float startX = TouchLayout.hotbarStartX(bufferWidth, bufferHeight) / 0.75f;
        float top = TouchLayout.hotbarTop(bufferHeight) / 0.75f;
        float tapX = startX + 7 * (slot + gap) + slot * 0.5f;
        float tapY = top + slot * 0.5f;
        controls.pointerDown(11, tapX, tapY, width, height);
        assertEquals(7, controls.snapshot().selectedSlot());
        controls.pointerMove(11, tapX + 60.0f, tapY - 20.0f, width, height);
        assertEquals(0.0f, controls.snapshot().lookYawDegrees(), 0.0f);
        controls.pointerUp(11);
        controls.pointerDown(12, tapX, top - 40.0f, width, height);
        assertEquals(-1, controls.snapshot().selectedSlot());
    }

    void cancelResetsPointersButtonsAndPendingEdges() {
        TouchControls controls = new TouchControls(0.1f);
        float cx = TouchLayout.joystickCenterX(WIDTH);
        float cy = TouchLayout.joystickCenterY(HEIGHT);
        float breakX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_BREAK, WIDTH, HEIGHT);
        float breakY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_BREAK, WIDTH, HEIGHT);
        float flyX = TouchLayout.buttonCenterX(TouchControls.Role.BUTTON_FLY, WIDTH, HEIGHT);
        float flyY = TouchLayout.buttonCenterY(TouchControls.Role.BUTTON_FLY, WIDTH, HEIGHT);

        controls.pointerDown(1, cx + 40.0f, cy, WIDTH, HEIGHT);
        controls.pointerDown(2, 1000.0f, 400.0f, WIDTH, HEIGHT);
        controls.pointerMove(2, 1040.0f, 380.0f, WIDTH, HEIGHT);
        controls.pointerDown(3, breakX, breakY, WIDTH, HEIGHT);
        controls.pointerDown(4, flyX, flyY, WIDTH, HEIGHT);
        controls.cancel();

        TouchSnapshot snapshot = controls.snapshot();
        assertEquals(TouchSnapshot.EMPTY, snapshot);
        assertFalse(controls.joystickActive());
        assertFalse(controls.isHeld(TouchControls.Role.BUTTON_BREAK));
    }
}
