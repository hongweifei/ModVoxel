package dev.modvoxel.android;

import dev.modvoxel.android.ui.AndroidViewportMetrics;

import dev.modvoxel.client.ui.UiRect;
import dev.modvoxel.client.ui.UiViewport;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AndroidViewportMetricsTest {

    @Test
    void viewportLayoutsTrackConfigurationAndRejectInvalidInput() {
        autoViewportTracksLandscapePortraitAndDpiChanges();
        safeAreaInsetsReduceInteractiveCanvasInVirtualUnits();
        explicitScaleIsIndependentOfDensityButClampedToMinimumCanvas();
        invalidDimensionsAndScalesFailFast();
    }

    void autoViewportTracksLandscapePortraitAndDpiChanges() {
        UiViewport tablet = AndroidViewportMetrics.viewport(
                2560, 1600, UiViewport.AUTO_SCALE, 2.0f, 0, 0, 0, 0);
        assertEquals(2.0f, tablet.scale(), 1.0e-4f);
        assertEquals(1280.0f, tablet.virtualWidth(), 1.0e-4f);
        assertEquals(800.0f, tablet.virtualHeight(), 1.0e-4f);
        assertEquals(UiViewport.Breakpoint.EXPANDED, tablet.breakpoint());

        UiViewport compact = AndroidViewportMetrics.viewport(
                1280, 720, UiViewport.AUTO_SCALE, 2.0f, 0, 0, 0, 0);
        assertEquals(2.0f, compact.scale(), 1.0e-4f);
        assertEquals(640.0f, compact.virtualWidth(), 1.0e-4f);
        assertEquals(360.0f, compact.virtualHeight(), 1.0e-4f);
        assertEquals(UiViewport.Breakpoint.COMPACT, compact.breakpoint());

        UiViewport portrait = AndroidViewportMetrics.viewport(
                1600, 2560, UiViewport.AUTO_SCALE, 2.0f, 0, 0, 0, 0);
        assertEquals(2.0f, portrait.scale(), 1.0e-4f);
        assertEquals(800.0f, portrait.virtualWidth(), 1.0e-4f);
        assertEquals(1280.0f, portrait.virtualHeight(), 1.0e-4f);
        assertEquals(UiViewport.Breakpoint.REGULAR, portrait.breakpoint());
    }

    void safeAreaInsetsReduceInteractiveCanvasInVirtualUnits() {
        UiViewport viewport = AndroidViewportMetrics.viewport(
                1600, 2560, UiViewport.AUTO_SCALE, 2.0f, 80, 40, 80, 0);
        UiRect safe = viewport.safeRect();
        assertEquals(40.0f, safe.x(), 1.0e-4f);
        assertEquals(20.0f, safe.y(), 1.0e-4f);
        assertEquals(720.0f, safe.width(), 1.0e-4f);
        assertEquals(1260.0f, safe.height(), 1.0e-4f);

        UiViewport sanitized = AndroidViewportMetrics.viewport(
                960, 540, UiViewport.AUTO_SCALE, 0.0f, -20, 0, 0, 0);
        assertEquals(1.0f, sanitized.scale(), 1.0e-4f);
        assertEquals(0.0f, sanitized.safeLeft(), 1.0e-4f);
    }

    @Test
    void viewCoordinatesMapThroughSurfaceAndUiScaleConsistently() {
        UiViewport viewport = AndroidViewportMetrics.viewport(
                1920, 1080, UiViewport.AUTO_SCALE, 2.0f, 0, 0, 0, 0);
        assertEquals(0.5f, AndroidViewportMetrics.normalizeCoordinate(480, 960), 1.0e-6f);
        assertEquals(0.0f, AndroidViewportMetrics.normalizeCoordinate(10, 0), 0.0f);
        assertEquals(480.0f,
                AndroidViewportMetrics.mapViewToVirtual(480, 960, 1920, viewport.scale()),
                1.0e-4f);
        assertEquals(270.0f,
                AndroidViewportMetrics.mapViewToVirtual(270, 540, 1080, viewport.scale()),
                1.0e-4f);

        // 纵向命中测试使用相同的标准化视图 -> 帧缓冲区 -> 虚拟路径。
        UiViewport portrait = AndroidViewportMetrics.viewport(
                1280, 1920, 1.5f, 2.0f, 0, 0, 0, 0);
        assertEquals(1.5f, portrait.scale(), 1.0e-4f);
        assertEquals(480.0f,
                AndroidViewportMetrics.mapViewToVirtual(640, 1280, 1440, portrait.scale()),
                1.0e-4f);
        assertEquals(640.0f,
                AndroidViewportMetrics.mapViewToVirtual(960, 1920, 1920, portrait.scale()),
                1.0e-4f);
    }

    void explicitScaleIsIndependentOfDensityButClampedToMinimumCanvas() {
        UiViewport explicit = AndroidViewportMetrics.viewport(
                960, 540, 1.5f, 3.0f, 0, 0, 0, 0);
        assertEquals(1.5f, explicit.scale(), 1.0e-4f);
        assertEquals(640.0f, explicit.virtualWidth(), 1.0e-4f);

        UiViewport tiny = AndroidViewportMetrics.viewport(
                640, 360, 2.0f, 1.0f, 0, 0, 0, 0);
        assertEquals(1.0f, tiny.scale(), 1.0e-4f);
        assertEquals(640.0f, tiny.virtualWidth(), 1.0e-4f);
        assertEquals(360.0f, tiny.virtualHeight(), 1.0e-4f);
    }

    void invalidDimensionsAndScalesFailFast() {
        assertThrows(IllegalArgumentException.class,
                () -> AndroidViewportMetrics.viewport(-1, 720, 1.0f, 2.0f, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> AndroidViewportMetrics.viewport(1280, -1, 1.0f, 2.0f, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> AndroidViewportMetrics.viewport(1280, 720, -1.0f, 2.0f, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> AndroidViewportMetrics.mapViewToVirtual(100, 200, 400, 0.0f));
    }
}
