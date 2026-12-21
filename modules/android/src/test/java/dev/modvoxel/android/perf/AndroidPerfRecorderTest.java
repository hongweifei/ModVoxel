package dev.modvoxel.android.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AndroidPerfRecorderTest {

    private static boolean record(AndroidPerfRecorder recorder, long intervalNanos, int ticks,
            long tickNanos, long engineTickNanos) {
        return recorder.record(
                intervalNanos, intervalNanos / 2,
                ticks, tickNanos, engineTickNanos,
                intervalNanos / 20, intervalNanos / 20,
                intervalNanos / 4, intervalNanos / 4, intervalNanos / 20,
                100, 1024, 200, 2048, 512, 300,
                12, 10, 1000, 0, 0);
    }

    @Test
    void skipsWarmupAndSummarizesMeasuredWindowOnce() {
        AndroidPerfRecorder recorder = new AndroidPerfRecorder(2, 3);
        assertFalse(record(recorder, 100_000_000L, 1, 20_000_000L, 19_000_000L));
        assertFalse(record(recorder, 100_000_000L, 1, 20_000_000L, 19_000_000L));
        assertEqualsZero(recorder.recordedFrames());
        assertFalse(record(recorder, 100_000_000L, 1, 20_000_000L, 19_000_000L));
        assertFalse(record(recorder, 100_000_000L, 1, 20_000_000L, 19_000_000L));
        assertTrue(record(recorder, 100_000_000L, 1, 20_000_000L, 19_000_000L));
        assertTrue(recorder.isComplete());
        assertFalse(record(recorder, 100_000_000L, 1, 20_000_000L, 19_000_000L));
        assertEqualsValue(3, recorder.recordedFrames());

        recorder.setStartupNanos(1_500_000_000L);
        String summary = recorder.summary(1280, 720, 6, 1.0f, "high", 2, 952, 1055, 959);
        assertTrue(summary.contains("frames=3"));
        assertTrue(summary.contains("startupMs=1500.00"));
        assertTrue(summary.contains("fps avg=10.00"));
        assertTrue(summary.contains("frameMs avg=100.00"));
        assertTrue(summary.contains("msPerTick=20.00"));
        assertTrue(summary.contains("engineMsPerTick=19.00"));
        assertTrue(summary.contains("wrapperMsPerFrame=1.00"));
        assertTrue(summary.contains("allocBreakdownBytesPerFrame"));
        assertTrue(summary.contains("tick=200.00"));
        assertTrue(summary.contains("render=512.00"));
        assertTrue(summary.contains("(uiBuild=300.00)"));
        assertTrue(summary.contains("counts chunks=12"));
        assertTrue(summary.contains("triangles=1000"));
        assertTrue(summary.contains("mods=2"));
    }

    private static void assertEqualsZero(int value) {
        assertEqualsValue(0, value);
    }

    private static void assertEqualsValue(int expected, int actual) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, actual);
    }
}
