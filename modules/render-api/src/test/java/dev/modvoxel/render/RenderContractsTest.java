package dev.modvoxel.render;

import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.mesh.VertexLayout;
import dev.modvoxel.render.scene.Camera;
import dev.modvoxel.render.scene.Frustum;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureFormat;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenderContractsTest {

    @Test
    void cameraFrustumAndMeshContracts() {
        cameraViewMatrixLooksDownNegativeZ();
        frustumAcceptsVisibleBoxesAndRejectsBehindSideAndFarBoxes();
        meshDataValidatesLayoutAndIndices();
    }

    @Test
    void textureSurfaceAndFrameStatsContracts() {
        textureDataIsDefensivelyCopiedAndValidated();
        renderSurfaceResizeDefaultValidatesDimensionsAndAllowsZero();
        frameStatsTrackerAveragesRollingWindow();
    }

    private void cameraViewMatrixLooksDownNegativeZ() {
        Camera camera = Camera.defaults(new Vec3(0.0, 0.0, 0.0));
        Mat4 view = camera.viewMatrix();

        Vec3 forwardPoint = view.transformPoint(new Vec3(0.0, 0.0, -10.0));
        assertEquals(0.0, forwardPoint.x(), 1.0e-5);
        assertEquals(0.0, forwardPoint.y(), 1.0e-5);
        assertEquals(-10.0, forwardPoint.z(), 1.0e-5);
        assertEquals(new Vec3(0.0, 0.0, -1.0), camera.forward());

        Camera yawed = camera.withRotation(90.0f, 0.0f);
        assertEquals(-1.0, yawed.forward().x(), 1.0e-6);
        assertEquals(0.0, yawed.forward().z(), 1.0e-6);
    }

    private void frustumAcceptsVisibleBoxesAndRejectsBehindSideAndFarBoxes() {
        Camera camera = Camera.defaults(new Vec3(0.0, 0.0, 0.0));
        Frustum frustum = camera.frustum(16.0f / 9.0f);

        assertEquals(6, frustum.planes().size());
        assertTrue(frustum.intersects(new Aabb(-1.0, -1.0, -6.0, 0.0, 0.0, -5.0)));
        assertFalse(frustum.intersects(new Aabb(-1.0, -1.0, 2.0, 0.0, 0.0, 5.0)));
        assertFalse(frustum.intersects(new Aabb(-1.0, -1.0, -3000.0, 0.0, 0.0, -2500.0)));
        assertFalse(frustum.intersects(new Aabb(500.0, -1.0, -6.0, 501.0, 0.0, -5.0)));
    }

    private void meshDataValidatesLayoutAndIndices() {
        assertEquals(0, MeshData.EMPTY.vertexCount());
        assertEquals(0, MeshData.EMPTY.indexCount());

        float[] vertices = {
                0, 0, 0, 1, 1, 1, 1, 0, 0,
                1, 0, 0, 1, 1, 1, 1, 1, 0,
                0, 1, 0, 1, 1, 1, 1, 0, 1
        };
        MeshData mesh = new MeshData(VertexLayout.POSITION_COLOR_UV, vertices, new int[] {0, 1, 2},
                PrimitiveTopology.TRIANGLES);
        assertEquals(3, mesh.vertexCount());
        assertEquals(3, mesh.indexCount());
        assertEquals(1, mesh.triangleCount());

        assertThrows(IllegalArgumentException.class, () -> new MeshData(
                VertexLayout.POSITION_COLOR_UV, new float[] {1, 2, 3}, new int[0], PrimitiveTopology.TRIANGLES));
        assertThrows(IllegalArgumentException.class, () -> new MeshData(
                VertexLayout.POSITION_COLOR_UV, vertices.clone(), new int[] {0, 1, 99}, PrimitiveTopology.TRIANGLES));
        assertThrows(IllegalArgumentException.class, () -> new MeshData(
                VertexLayout.POSITION_COLOR_UV, vertices.clone(), new int[] {0, 1}, PrimitiveTopology.TRIANGLES));
    }

    private void textureDataIsDefensivelyCopiedAndValidated() {
        byte[] pixels = new byte[] {1, 2, 3, 4};
        TextureData data = new TextureData(1, 1, TextureFormat.RGBA8, pixels);
        pixels[0] = 99;
        assertEquals(1, data.pixels()[0]);
        byte[] copy = data.pixels();
        copy[0] = 77;
        assertEquals(1, data.pixels()[0]);

        assertThrows(IllegalArgumentException.class, () -> new TextureData(2, 2, TextureFormat.RGBA8, new byte[4]));
        assertThrows(IllegalArgumentException.class, () -> new TextureData(0, 1, TextureFormat.R8, new byte[0]));
    }

    private void renderSurfaceResizeDefaultValidatesDimensionsAndAllowsZero() {
        RenderSurface surface = new RenderSurface() {
            @Override
            public SurfaceDescriptor descriptor() {
                return SurfaceDescriptor.offscreen(320, 200);
            }

            @Override
            public int width() {
                return 320;
            }

            @Override
            public int height() {
                return 200;
            }

            @Override
            public boolean isClosed() {
                return false;
            }

            @Override
            public RenderFrame acquireFrame() {
                throw new UnsupportedOperationException("not needed");
            }

            @Override
            public void close() {
            }
        };
        surface.resize(0, 0);
        surface.resize(640, 360);
        assertEquals(320, surface.width(), "default resize is a no-op for fixed-size surfaces");
        assertEquals(200, surface.height());
        assertThrows(IllegalArgumentException.class, () -> surface.resize(-1, 100));
        assertThrows(IllegalArgumentException.class, () -> surface.resize(100, -1));
    }

    private void frameStatsTrackerAveragesRollingWindow() {
        FrameStatsTracker tracker = new FrameStatsTracker(2);
        assertEquals(0, tracker.sampleCount());
        assertTrue(tracker.last().isEmpty());

        tracker.add(new FrameStats(0, 100, 1000, 1, 10, 1));
        tracker.add(new FrameStats(1, 200, 2000, 2, 20, 2));
        tracker.add(new FrameStats(2, 300, 3000, 3, 30, 3));

        assertEquals(2, tracker.sampleCount());
        assertEquals(2L, tracker.last().orElseThrow().frameIndex());
        assertEquals(250.0, tracker.averageCpuNanos(), 1.0e-9);
        assertEquals(2500.0, tracker.averageGpuNanos(), 1.0e-9);

        tracker.reset();
        assertEquals(0, tracker.sampleCount());
        assertEquals(0.0, tracker.averageCpuNanos(), 1.0e-9);
        assertThrows(IllegalArgumentException.class, () -> new FrameStats(-1, 0, 0, 0, 0, 0));
    }
}
