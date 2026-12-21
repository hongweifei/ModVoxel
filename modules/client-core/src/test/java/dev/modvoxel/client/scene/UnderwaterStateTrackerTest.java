package dev.modvoxel.client.scene;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.world.LiquidAppearance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 水下状态在水面附近的滞回锁存与平滑过渡。 */
class UnderwaterStateTrackerTest {

    private static final LiquidAppearance WATER =
            LiquidAppearance.forBlockId(ResourceLocation.of("test", "water"));

    @Test
    void hysteresisPreventsSurfaceFlickerAndSmoothsExit() {
        UnderwaterStateTracker tracker = new UnderwaterStateTracker();
        assertEquals(UnderwaterState.NONE, tracker.update(EnvironmentState.DAY, LiquidViewState.NONE, Float.NaN));

        UnderwaterState shallow = tracker.update(
                EnvironmentState.DAY, LiquidViewState.submerged(WATER, 0.1f), 0.0f);
        assertFalse(shallow.underwater(), "shallow dip below enter threshold must not activate");

        UnderwaterState entering = tracker.update(
                EnvironmentState.DAY, LiquidViewState.submerged(WATER, 1.0f), 0.0f);
        assertTrue(entering.underwater());
        assertTrue(tracker.latched());
        assertEquals(UnderwaterStateTracker.STRENGTH_STEP, entering.strength(), 1.0e-6f,
                "entry strength must ramp instead of jumping to full");

        float strength = entering.strength();
        for (int frame = 0; frame < 16; frame++) {
            UnderwaterState current = tracker.update(
                    EnvironmentState.DAY, LiquidViewState.submerged(WATER, 1.0f), 0.0f);
            assertTrue(current.underwater());
            assertTrue(current.strength() >= strength - 1.0e-6f);
            strength = current.strength();
        }
        assertEquals(1.0f, strength, 1.0e-6f);

        // 在水面附近上下浮动：表面以上仍处于退出滞回区间，状态不能逐帧翻转。
        for (int frame = 0; frame < 8; frame++) {
            boolean above = (frame & 1) == 1;
            LiquidViewState raw = above
                    ? LiquidViewState.NONE
                    : LiquidViewState.submerged(WATER, 0.4f);
            float offset = above ? -0.5f * UnderwaterStateTracker.EXIT_ABOVE_MARGIN : 0.0f;
            UnderwaterState current = tracker.update(EnvironmentState.DAY, raw, offset);
            assertTrue(current.underwater(), "hysteresis must keep state latched near the surface");
            assertTrue(Math.abs(current.strength() - strength) <= UnderwaterStateTracker.STRENGTH_STEP + 1.0e-6f,
                    "strength must change only by one slew step per frame");
            strength = current.strength();
        }

        UnderwaterState fading = tracker.update(EnvironmentState.DAY, LiquidViewState.NONE, -2.0f);
        assertFalse(tracker.latched(), "leaving the exit hysteresis band releases the latch");
        assertTrue(fading.underwater(), "exit must fade rather than cut off in one frame");
        float previous = fading.strength();
        assertTrue(previous > 0.0f && previous <= strength);
        int fadeFrames = 0;
        while (fading.underwater() && fadeFrames < 32) {
            assertTrue(fading.strength() <= previous + 1.0e-6f);
            assertTrue(previous - fading.strength() <= UnderwaterStateTracker.STRENGTH_STEP + 1.0e-6f);
            previous = fading.strength();
            fadeFrames++;
            fading = tracker.update(EnvironmentState.DAY, LiquidViewState.NONE, -2.0f);
        }
        assertTrue(fadeFrames > 1, "fade-out must span multiple frames");
        assertEquals(UnderwaterState.NONE, fading);
        assertFalse(tracker.latched());

        assertFalse(tracker.update(
                EnvironmentState.DAY, LiquidViewState.submerged(WATER, 0.1f), 0.0f).underwater(),
                "after exit, shallow dips stay above the enter threshold");
        assertTrue(tracker.update(
                EnvironmentState.DAY, LiquidViewState.submerged(WATER, 1.0f), 0.0f).underwater());
    }

    @Test
    void firstSubmergedSampleSnapsForImmediateFrames() {
        UnderwaterStateTracker tracker = new UnderwaterStateTracker();
        UnderwaterState state = tracker.update(
                EnvironmentState.DAY, LiquidViewState.submerged(WATER, 1.0f), 0.0f);
        assertTrue(state.underwater());
        assertEquals(1.0f, state.strength(), 1.0e-6f);
        assertTrue(state.hideSky());
        assertTrue(state.tintAlpha() > 0.0f);
    }
}
