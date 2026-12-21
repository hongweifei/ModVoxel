package dev.modvoxel.android.render;

import dev.modvoxel.render.RenderDeviceConfig;
import dev.modvoxel.render.RenderFrame;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.SurfaceDescriptor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AndroidGlesSurfaceTest {

    private static AndroidGlesDevice newDevice() {
        return new AndroidGlesDevice(
                RenderDeviceConfig.defaults("ModVoxelTest"), "OpenGL ES 3.0", "test", 4096);
    }

    @Test
    void resizeAcceptsZeroAndFramesFollowSurfaceExtent() {
        AndroidGlesDevice device = newDevice();
        try {
            RenderSurface surface = device.createSurface(SurfaceDescriptor.window("test", 2560, 1600));
            assertEquals(2560, surface.width());
            assertEquals(1600, surface.height());

            surface.resize(0, 0);
            assertEquals(0, surface.width());
            assertEquals(0, surface.height());
            try (RenderFrame zero = surface.acquireFrame()) {
                assertEquals(0, zero.width());
                assertEquals(0, zero.height());
            }

            surface.resize(1280, 720);
            try (RenderFrame frame = surface.acquireFrame()) {
                assertEquals(1280, frame.width());
                assertEquals(720, frame.height());
            }

            surface.resize(720, 1280);
            assertEquals(720, surface.width());
            assertEquals(1280, surface.height());
            assertThrows(IllegalArgumentException.class, () -> surface.resize(-1, 720));
            assertThrows(IllegalArgumentException.class, () -> surface.resize(720, -1));
        } finally {
            device.close();
        }
    }
}
