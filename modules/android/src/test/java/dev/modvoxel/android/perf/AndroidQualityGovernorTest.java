package dev.modvoxel.android.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AndroidQualityGovernorTest {

    private static AndroidQualityGovernor governor() {
        return new AndroidQualityGovernor(
                1.0f, 0.5f, 1.0f,
                2, 20.0, 10.0,
                2, 2, 1, 0,
                6, 4, 6);
    }

    private static void feed(AndroidQualityGovernor governor, double frameMs, int frames) {
        for (int index = 0; index < frames; index++) {
            governor.observe(frameMs);
        }
    }

    @Test
    void governorHonorsThresholdsCooldownsGraceAndMinimumBounds() {
        hoversBetweenThresholdsWithoutChanging();
        requiresConsecutiveSlowWindowsAndHonorsCooldown();
        scaleStopsAtMinimumThenDistanceAdaptsWithHysteresis();
        autoPresetStartsAtNativeAndKeepsMinimumDistanceOfFour();
        graceFramesIgnoreStartupSpikes();
    }

    void hoversBetweenThresholdsWithoutChanging() {
        AndroidQualityGovernor governor = governor();
        feed(governor, 15.0, 20);
        assertEquals(1.0f, governor.scale());
        assertEquals(6, governor.distance());
        assertFalse(governor.consumeScaleChanged());
        assertFalse(governor.consumeDistanceChanged());
    }

    void requiresConsecutiveSlowWindowsAndHonorsCooldown() {
        AndroidQualityGovernor governor = governor();
        feed(governor, 25.0, 2);
        assertEquals(1.0f, governor.scale(), "one slow window must not change scale");
        feed(governor, 25.0, 2);
        assertEquals(0.875f, governor.scale());
        assertTrue(governor.consumeScaleChanged());
        assertFalse(governor.consumeScaleChanged());
        // 冷却窗口方块立即第二次更改。
        feed(governor, 25.0, 2);
        assertEquals(0.875f, governor.scale());
        // 接下来的两个慢速窗口再次降低比例。
        feed(governor, 25.0, 4);
        assertTrue(governor.scale() < 0.875f);
    }

    void scaleStopsAtMinimumThenDistanceAdaptsWithHysteresis() {
        AndroidQualityGovernor governor = governor();
        feed(governor, 30.0, 200);
        assertEquals(0.5f, governor.scale());
        assertEquals(4, governor.distance());
        assertTrue(governor.consumeDistanceChanged());
        assertFalse(governor.consumeDistanceChanged());
        feed(governor, 30.0, 200);
        assertEquals(0.5f, governor.scale());
        assertEquals(4, governor.distance(), "distance must not drop below minimum");

        // 持续快速帧恢复规模和最终距离，具有滞后性。
        feed(governor, 5.0, 400);
        assertEquals(1.0f, governor.scale());
        assertEquals(6, governor.distance());
    }

    void autoPresetStartsAtNativeAndKeepsMinimumDistanceOfFour() {
        AndroidQualityGovernor governor = AndroidQualityGovernor.forAuto(6, 4);
        assertEquals(1.0f, governor.scale());
        assertEquals(6, governor.distance());
        for (int index = 0; index < 400; index++) {
            governor.observe(30.0);
        }
        assertEquals(0.5f, governor.scale());
        assertEquals(4, governor.distance(), "Auto must not shrink below four chunks");
        assertTrue(governor.consumeScaleChanged());
        assertTrue(governor.consumeDistanceChanged());
    }

    void graceFramesIgnoreStartupSpikes() {
        AndroidQualityGovernor governor = new AndroidQualityGovernor(
                1.0f, 0.5f, 1.0f,
                2, 20.0, 10.0,
                1, 1, 0, 4,
                6, 4, 6);
        feed(governor, 500.0, 4);
        assertEquals(1.0f, governor.scale());
        assertEquals(6, governor.distance());
        assertFalse(governor.consumeScaleChanged());
        feed(governor, 500.0, 2);
        assertEquals(0.875f, governor.scale());
    }
}
