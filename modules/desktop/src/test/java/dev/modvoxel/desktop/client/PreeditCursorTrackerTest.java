package dev.modvoxel.desktop.client;

import dev.modvoxel.desktop.input.PreeditCursorTracker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreeditCursorTrackerTest {

    @Test
    void tracksClampsResetsAndConvertsCandidateRectangles() {
        PreeditCursorTracker tracker = new PreeditCursorTracker();
        assertFalse(tracker.update(10, 20, 0, 15));
        assertFalse(tracker.update(10, 20, 12, -1));
        assertFalse(tracker.valid());

        assertTrue(tracker.update(10, 20, 12, 18));
        assertTrue(tracker.valid());
        assertEquals(1, tracker.updates());
        assertEquals(10, tracker.x());
        assertEquals(20, tracker.y());
        assertEquals(12, tracker.width());
        assertEquals(18, tracker.height());
        assertFalse(tracker.update(10, 20, 12, 18), "identical rectangle is deduplicated");
        assertEquals(1, tracker.updates());
        assertTrue(tracker.update(11, 20, 12, 18));
        assertEquals(2, tracker.updates());

        PreeditCursorTracker clamped = new PreeditCursorTracker();
        assertTrue(clamped.update(-5, -9, 4, 6));
        assertEquals(0, clamped.x());
        assertEquals(0, clamped.y());
        assertEquals(4, clamped.width());
        assertEquals(6, clamped.height());
        clamped.reset();
        assertFalse(clamped.valid());
        assertTrue(clamped.update(0, 0, 4, 6), "same rectangle after reset is sent again");
        assertEquals(2, clamped.updates());

        // 2x HiDPI：1920x1080 帧缓冲区映射到 960x540 内容区域。
        assertArrayEquals(new int[] {50, 100, 10, 15},
                PreeditCursorTracker.fromFramebuffer(100, 200, 20, 30, 1920, 1080, 960, 540));
        // 1.5 倍逻辑缩放舍入到最近的窗口像素。
        assertArrayEquals(new int[] {67, 133, 13, 7},
                PreeditCursorTracker.fromFramebuffer(100, 200, 20, 10, 1920, 1080, 1280, 720));
        // 窗口之外的原点被固定到最后一个有效像素。
        assertArrayEquals(new int[] {959, 539, 2, 2},
                PreeditCursorTracker.fromFramebuffer(5000, 5000, 4, 4, 1920, 1080, 960, 540));
        assertNull(PreeditCursorTracker.fromFramebuffer(0, 0, 0, 10, 1920, 1080, 960, 540));
        assertNull(PreeditCursorTracker.fromFramebuffer(0, 0, 10, 10, 0, 1080, 960, 540));
        assertNull(PreeditCursorTracker.fromFramebuffer(0, 0, 10, 10, 1920, 1080, 0, 540));
    }
}
