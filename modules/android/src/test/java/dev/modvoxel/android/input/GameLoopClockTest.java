package dev.modvoxel.android.input;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GameLoopClockTest {

    private static final long MS = 1_000_000L;

    @Test
    void accumulatesBoundsAndRejectsInvalidFrameClockInput() {
        accumulatesTwentyTicksPerSecondAndClampsFrameDelta();
        boundsCatchUpTicksAndDropsBacklog();
        ignoresBackwardsClockAndRejectsInvalidConfiguration();
    }

    void accumulatesTwentyTicksPerSecondAndClampsFrameDelta() {
        GameLoopClock clock = new GameLoopClock();

        GameLoopClock.FrameAdvance first = clock.advance(0L);
        assertEquals(0, first.ticks());
        assertEquals(0.0f, first.deltaSeconds(), 0.0f);

        assertEquals(0, clock.advance(30 * MS).ticks());
        GameLoopClock.FrameAdvance second = clock.advance(80 * MS);
        assertEquals(1, second.ticks());
        assertEquals(0.05f, second.deltaSeconds(), 1.0e-6f);

        // 一个巨大的失速被钳位到 MAX_FRAME_DELTA_SECONDS（0.1 s => 两个 50 ms 刻）。
        GameLoopClock.FrameAdvance stalled = clock.advance(80 * MS + 5000 * MS);
        assertEquals(0.1f, stalled.deltaSeconds(), 1.0e-6f);
        assertEquals(2, stalled.ticks());
    }

    void boundsCatchUpTicksAndDropsBacklog() {
        GameLoopClock clock = new GameLoopClock(20, 1.0, 5);

        clock.advance(0L);
        GameLoopClock.FrameAdvance stalled = clock.advance(1000 * MS);
        assertEquals(1.0f, stalled.deltaSeconds(), 1.0e-6f);
        assertEquals(5, stalled.ticks());
        assertEquals(true, clock.accumulatorNanos() < 50 * MS);

        // 剩余的积压已被删除，因此小的帧不会触发额外的弥补刻。
        assertEquals(0, clock.advance(1010 * MS).ticks());
    }

    void ignoresBackwardsClockAndRejectsInvalidConfiguration() {
        GameLoopClock clock = new GameLoopClock();
        clock.advance(1000 * MS);
        GameLoopClock.FrameAdvance backwards = clock.advance(900 * MS);
        assertEquals(0.0f, backwards.deltaSeconds(), 0.0f);
        assertEquals(0, backwards.ticks());

        assertThrows(IllegalArgumentException.class, () -> new GameLoopClock(0, 0.1, 5));
        assertThrows(IllegalArgumentException.class, () -> new GameLoopClock(20, 0.0, 5));
        assertThrows(IllegalArgumentException.class, () -> new GameLoopClock(20, 0.1, 0));
    }
}
