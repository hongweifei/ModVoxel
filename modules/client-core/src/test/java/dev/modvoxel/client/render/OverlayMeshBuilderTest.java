package dev.modvoxel.client.render;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.client.scene.SceneCamera;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.scene.Camera;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class OverlayMeshBuilderTest {

    @Test
    void selectionOutlineDepthHasNoForwardBiasOverHiddenCorners() {
        TestWorld fixture = TestWorld.create();
        ProceduralAtlas atlas = ProceduralAtlas.generate(
                fixture.registries.registry(Registries.BLOCK),
                fixture.registries.registry(Registries.ENTITY_TYPE),
                fixture.registries.registry(Registries.ITEM));
        BlockVisuals visuals = new BlockVisuals(
                fixture.registries.registry(Registries.BLOCK),
                fixture.registries.registry(Registries.FLUID),
                atlas,
                ResourceLocation.of("test", "air"));
        SceneCamera sceneCamera = new SceneCamera(
                new Vec3(0.5, 0.5, 3.0), 0.0f, 0.0f, 70.0f, 0.1f);
        float aspect = 1280.0f / 720.0f;
        Camera camera = sceneCamera.toCamera(aspect, 120.0f);
        Mat4 viewProjection = camera.viewProjection(aspect);
        SceneOverlay.TargetOverlay target = new SceneOverlay.TargetOverlay(
                new BlockPos(0, 0, 0), visuals.shape(fixture.stone.defaultState()), 0.0f);
        OverlayMeshBuilder builder = new OverlayMeshBuilder();
        builder.update(1280, 720, viewProjection, target);
        assertTrue(builder.vertexCount() > 0, "selection outline must emit geometry");

        double expand = 0.004;
        double[] expectedDepths = new double[8];
        int expectedCount = 0;
        double frontDepth = Double.NEGATIVE_INFINITY;
        double backDepth = Double.POSITIVE_INFINITY;
        for (int index = 0; index < 8; index++) {
            double x = (index & 1) == 0 ? -expand : 1.0 + expand;
            double y = (index & 2) == 0 ? -expand : 1.0 + expand;
            double z = (index & 4) == 0 ? -expand : 1.0 + expand;
            double cx = viewProjection.get(0, 0) * x + viewProjection.get(0, 1) * y
                    + viewProjection.get(0, 2) * z + viewProjection.get(0, 3);
            double cy = viewProjection.get(1, 0) * x + viewProjection.get(1, 1) * y
                    + viewProjection.get(1, 2) * z + viewProjection.get(1, 3);
            double cz = viewProjection.get(2, 0) * x + viewProjection.get(2, 1) * y
                    + viewProjection.get(2, 2) * z + viewProjection.get(2, 3);
            double cw = viewProjection.get(3, 0) * x + viewProjection.get(3, 1) * y
                    + viewProjection.get(3, 2) * z + viewProjection.get(3, 3);
            if (cw <= 1.0e-4) {
                continue;
            }
            double depth = Math.max(-1.0, Math.min(1.0, cz / cw));
            expectedDepths[expectedCount++] = depth;
            if (z > 0.5) {
                frontDepth = Math.max(frontDepth, depth);
            } else {
                backDepth = Math.min(backDepth, depth);
            }
        }
        assertTrue(expectedCount == 8, "all expanded cube corners must project");
        assertTrue(backDepth > frontDepth, "hidden back corners must be farther than front corners");

        float[] vertices = builder.vertexDataUnsafe();
        boolean sawBackDepth = false;
        for (int vertex = 0; vertex < builder.vertexCount(); vertex++) {
            float actual = vertices[vertex * OverlayMeshBuilder.LAYOUT.floatsPerVertex() + 2];
            boolean matchesProjectedCorner = false;
            for (int index = 0; index < expectedCount; index++) {
                if (Math.abs(actual - expectedDepths[index]) <= 1.0e-4) {
                    matchesProjectedCorner = true;
                    break;
                }
            }
            assertTrue(matchesProjectedCorner,
                    "selection outline depth must equal projected geometry depth without a forward bias");
            sawBackDepth |= Math.abs(actual - backDepth) <= 1.0e-4;
        }
        assertTrue(sawBackDepth, "hidden back-edge vertices must retain their projected depth");
    }
}
