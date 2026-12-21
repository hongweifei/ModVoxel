package dev.modvoxel.android.game;

import dev.modvoxel.client.scene.EnvironmentState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DayNightClockTest {

    @Test
    void advancesAndWrapsWorldTicksAndRejectsInvalidBase() {
        advancesWithWorldTicksFromNoonDefault();
        supportsPersistedBaseTimeAndWraps();
        rejectsNonFiniteBaseTime();
    }

    void advancesWithWorldTicksFromNoonDefault() {
        DayNightClock clock = DayNightClock.noon();
        assertEquals(0.25f, clock.timeOfDay(0L), 1.0e-6f);
        assertEquals(0.25f, clock.environment(0L).timeOfDay(), 1.0e-6f);
        assertEquals(1.0f, clock.environment(0L).daylight(), 1.0e-6f);

        assertEquals(0.5f, clock.timeOfDay(6_000L), 1.0e-6f);
        assertEquals(0.75f, clock.timeOfDay(12_000L), 1.0e-6f);
        assertEquals(0.25f, clock.timeOfDay(24_000L), 1.0e-6f);
        // floorMod(-6000, 24000) = 18000；中午偏移 0.25 + 0.75 环绕到黎明 0.0。
        assertEquals(0.0f, clock.timeOfDay(-6_000L), 1.0e-6f);

        EnvironmentState night = clock.environment(12_000L);
        assertEquals(EnvironmentState.NIGHT.timeOfDay(), night.timeOfDay(), 1.0e-6f);
        assertTrue(night.daylight() < 0.2f);
    }

    void supportsPersistedBaseTimeAndWraps() {
        DayNightClock dusk = new DayNightClock(0.5f);
        assertEquals(0.5f, dusk.timeOfDay(0L), 1.0e-6f);
        assertEquals(0.75f, dusk.timeOfDay(6_000L), 1.0e-6f);

        DayNightClock wrapped = new DayNightClock(1.75f);
        assertEquals(0.75f, wrapped.baseTimeOfDay(), 1.0e-6f);
        assertEquals(0.75f, wrapped.timeOfDay(0L), 1.0e-6f);
    }

    void rejectsNonFiniteBaseTime() {
        assertThrows(IllegalArgumentException.class, () -> new DayNightClock(Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> new DayNightClock(Float.POSITIVE_INFINITY));
    }
}
