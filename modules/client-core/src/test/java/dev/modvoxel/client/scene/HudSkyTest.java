package dev.modvoxel.client.scene;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.world.HudBuilder;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.scene.Camera;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudSkyTest {

    private static SceneState state() {
        SceneCamera camera = new SceneCamera(new Vec3(8.5, 80.0, 8.5), 0.0f, 0.0f, 70.0f, 0.1f);
        return new SceneState(camera, 0, List.of());
    }

    private static MeshData hudMesh(HudBuilder.Frame frame) {
        return mesh(frame.vertexDataUnsafe(), frame.vertexCount(), frame.indexDataUnsafe(), frame.indexCount());
    }

    private static MeshData skyMesh(HudBuilder.Frame frame) {
        return mesh(frame.skyVertexDataUnsafe(), frame.skyVertexCount(), frame.skyIndexDataUnsafe(),
                frame.skyIndexCount());
    }

    private static MeshData mesh(float[] vertices, int vertexCount, int[] indices, int indexCount) {
        return new MeshData(HudBuilder.LAYOUT,
                Arrays.copyOf(vertices, vertexCount * HudBuilder.LAYOUT.floatsPerVertex()),
                Arrays.copyOf(indices, indexCount),
                PrimitiveTopology.TRIANGLES);
    }

    @Test
    void skyProjectionAndFrameCachingRemainConsistentWithCombinedHud() {
        environmentUpdateProjectsSunMoonAndStarsWhileHudOnlyUpdateStaysQuadOnly();
        frameSplitsPreTerrainSkyFromHudWithoutChangingCombinedMesh();
    }

    private void environmentUpdateProjectsSunMoonAndStarsWhileHudOnlyUpdateStaysQuadOnly() {
        SceneState state = state();
        Camera dayCamera = new SceneCamera(new Vec3(8.5, 80.0, 8.5), 180.0f, 45.0f, 70.0f, 0.1f)
                .toCamera(16.0f / 9.0f, 120.0f);
        Camera nightCamera = new SceneCamera(new Vec3(8.5, 80.0, 8.5), 0.0f, 45.0f, 70.0f, 0.1f)
                .toCamera(16.0f / 9.0f, 120.0f);

        HudBuilder.Frame hudFrame = new HudBuilder.Frame();
        assertTrue(hudFrame.updateHud(960, 540, state, UnderwaterState.NONE));
        MeshData hudOnly = hudMesh(hudFrame);

        HudBuilder.Frame dayFrame = new HudBuilder.Frame();
        assertTrue(dayFrame.update(960, 540, state, EnvironmentState.DAY, dayCamera, UnderwaterState.NONE));
        MeshData day = hudMesh(dayFrame);

        HudBuilder.Frame nightFrame = new HudBuilder.Frame();
        assertTrue(nightFrame.update(960, 540, state, EnvironmentState.NIGHT, nightCamera, UnderwaterState.NONE));
        MeshData night = hudMesh(nightFrame);

        assertTrue(hudOnly.vertexCount() > 0);
        assertEquals(0, hudOnly.vertexCount() % 4, "HUD-only geometry remains quad-only");
        assertEquals(0, hudOnly.indexCount() % 6);

        assertTrue(day.vertexCount() > hudOnly.vertexCount(), "noon sun disc should add geometry");
        assertTrue(night.vertexCount() > hudOnly.vertexCount(), "night moon/stars should add geometry");
        assertTrue(day.indexCount() > hudOnly.indexCount());
        assertTrue(night.indexCount() > hudOnly.indexCount());
        assertNotEquals(day.vertexCount(), night.vertexCount());
        assertFalse(Arrays.equals(day.vertexData(), night.vertexData()));
        assertEquals(HudBuilder.LAYOUT, day.layout());
        assertEquals(0, day.indexCount() % 3);

        HudBuilder.Frame zeroFrame = new HudBuilder.Frame();
        assertTrue(zeroFrame.update(0, 0, state, EnvironmentState.DAY, dayCamera, UnderwaterState.NONE));
        assertEquals(0, hudMesh(zeroFrame).vertexCount());
    }

    private void frameSplitsPreTerrainSkyFromHudWithoutChangingCombinedMesh() {
        SceneState state = state();
        Camera dayCamera = new SceneCamera(new Vec3(8.5, 2.0, 8.5), 180.0f, 74.0f, 70.0f, 0.1f)
                .toCamera(16.0f / 9.0f, 120.0f);
        HudBuilder.Frame frame = new HudBuilder.Frame();
        assertTrue(frame.updateHud(1280, 720, state, UnderwaterState.NONE));
        assertTrue(frame.updateSky(1280, 720, EnvironmentState.DAY, dayCamera, UnderwaterState.NONE, null));
        assertTrue(frame.skyVertexCount() > 0, "noon sky pass must emit celestial geometry");
        assertTrue(frame.vertexCount() > 0, "HUD pass must emit crosshair/hotbar geometry");

        HudBuilder.Frame combinedFrame = new HudBuilder.Frame();
        assertTrue(combinedFrame.update(1280, 720, state, EnvironmentState.DAY, dayCamera,
                UnderwaterState.NONE));
        assertEquals(combinedFrame.vertexCount(), frame.vertexCount() + frame.skyVertexCount());
        assertEquals(combinedFrame.indexCount(), frame.indexCount() + frame.skyIndexCount());
        HudBuilder.Frame skyFrame = new HudBuilder.Frame();
        assertTrue(skyFrame.updateSky(1280, 720, EnvironmentState.DAY, dayCamera,
                UnderwaterState.NONE, null));
        assertEquals(skyFrame.skyVertexCount(), frame.skyVertexCount());
        assertEquals(skyFrame.skyIndexCount(), frame.skyIndexCount());
        assertEquals(skyMesh(skyFrame).vertexCount(), skyMesh(frame).vertexCount());

        assertFalse(frame.updateHud(1280, 720, state, UnderwaterState.NONE));
        assertFalse(frame.updateSky(1280, 720, EnvironmentState.DAY, dayCamera,
                UnderwaterState.NONE, null));
        assertTrue(frame.updateSky(1280, 720, EnvironmentState.NIGHT, dayCamera,
                UnderwaterState.NONE, null), "sky cache must invalidate on environment change");
        assertFalse(frame.updateHud(1280, 720, state, UnderwaterState.NONE),
                "sky-only changes must not rebuild the HUD mesh");
    }
}
