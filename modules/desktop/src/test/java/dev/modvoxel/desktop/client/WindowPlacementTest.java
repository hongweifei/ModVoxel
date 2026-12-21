package dev.modvoxel.desktop.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class WindowPlacementTest {

    @Test
    void centersAndClampsWindowPositionsWithinVisibleWorkArea() {
        assertArrayEquals(new int[] {560, 220},
                WindowPlacement.centerInWorkArea(800, 600, 0, 0, 1920, 1040));
        assertArrayEquals(new int[] {-1360, 220},
                WindowPlacement.centerInWorkArea(800, 600, -1920, 0, 1920, 1040));
        assertArrayEquals(new int[] {0, 0},
                WindowPlacement.centerInWorkArea(3000, 2000, 0, 0, 1920, 1040));

        assertArrayEquals(new int[] {1120, 0},
                WindowPlacement.clampToWorkArea(5000, -500, 800, 600, 0, 0, 1920, 1040));
        assertArrayEquals(new int[] {0, 440},
                WindowPlacement.clampToWorkArea(-800, 2000, 800, 600, 0, 0, 1920, 1040));
        assertArrayEquals(new int[] {120, 80},
                WindowPlacement.clampToWorkArea(120, 80, 800, 600, 0, 0, 1920, 1040));
        assertArrayEquals(new int[] {0, 0},
                WindowPlacement.clampToWorkArea(100, -100, 3000, 2000, 0, 0, 1920, 1040));

        assertArrayEquals(new int[] {320, -40},
                WindowPlacement.clampToWorkArea(320, -40, 800, 600, 0, 0, 0, 0));
        assertArrayEquals(new int[] {0, 0},
                WindowPlacement.centerInWorkArea(800, 600, 0, 0, 0, 0));
    }
}
