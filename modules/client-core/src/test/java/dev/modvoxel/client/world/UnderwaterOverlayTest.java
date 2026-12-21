package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.LiquidViewState;
import dev.modvoxel.client.scene.SceneCamera;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.render.scene.Camera;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 水下全屏遮罩覆盖范围与天空平滑过渡测试。 */
class UnderwaterOverlayTest {

    private static final LiquidAppearance WATER =
            LiquidAppearance.forBlockId(ResourceLocation.of("test", "water"));

    private static SceneState state() {
        SceneCamera camera = new SceneCamera(new Vec3(8.5, 70.0, 8.5), 0.0f, 0.0f, 70.0f, 0.1f);
        return new SceneState(camera, 0, List.of());
    }

    private static UnderwaterState underwater(float strength) {
        return UnderwaterState.of(EnvironmentState.DAY,
                LiquidViewState.submerged(WATER, strength));
    }

    @Test
    void underwaterTintStrictlyCoversWholeFramebufferAcrossViewportsAndDpiScales() {
        UnderwaterState full = underwater(1.0f);
        assertTrue(full.underwater());
        EnvironmentState.Color tint = full.hudTintColor();
        EnvironmentState.Color edge = full.hudEdgeColor();

        List<int[]> sizes = new ArrayList<>();
        sizes.add(new int[] {1310, 1058});
        sizes.add(new int[] {2561, 1441});
        sizes.add(new int[] {1, 1});
        int[][] logical = {{1280, 720}, {800, 600}, {640, 360}};
        float[] dpiScales = {1.0f, 1.25f, 1.5f, 1.75f, 2.0f};
        for (int[] viewport : logical) {
            for (float scale : dpiScales) {
                sizes.add(new int[] {
                        Math.round(viewport[0] * scale),
                        Math.round(viewport[1] * scale)
                });
            }
        }

        SceneState sceneState = state();
        for (int[] size : sizes) {
            int width = size[0];
            int height = size[1];
            HudBuilder.Frame frame = new HudBuilder.Frame();
            assertTrue(frame.updateHud(width, height, sceneState, full),
                    "underwater HUD must rebuild for " + width + "x" + height);
            float[] vertices = frame.vertexDataUnsafe();
            int[] indices = frame.indexDataUnsafe();
            int vertexCount = frame.vertexCount();
            int indexCount = frame.indexCount();
            assertTrue(vertexCount >= 4 && indexCount >= 6);

            // 前四个顶点是水下遮罩自身，必须精确位于裁剪空间的四个角。
            float[][] expected = {{-1.0f, 1.0f}, {-1.0f, -1.0f}, {1.0f, -1.0f}, {1.0f, 1.0f}};
            for (int vertex = 0; vertex < 4; vertex++) {
                assertEquals(expected[vertex][0], vertices[vertex * 6], 1.0e-6f,
                        "mask left/right must reach clip-space edge at " + width + "x" + height);
                assertEquals(expected[vertex][1], vertices[vertex * 6 + 1], 1.0e-6f,
                        "mask top/bottom must reach clip-space edge at " + width + "x" + height);
            }
            assertEquals(0, indices[0]);
            assertEquals(1, indices[1]);
            assertEquals(2, indices[2]);
            assertEquals(0, indices[3]);
            assertEquals(2, indices[4]);
            assertEquals(3, indices[5]);
            for (int vertex = 0; vertex < 4; vertex++) {
                int offset = vertex * 6;
                assertEquals(tint.red(), vertices[offset + 2], 1.0e-6f);
                assertEquals(tint.green(), vertices[offset + 3], 1.0e-6f);
                assertEquals(tint.blue(), vertices[offset + 4], 1.0e-6f);
                assertEquals(full.tintAlpha(), vertices[offset + 5], 1.0e-6f);
            }

            // 旧版四周硬边矩形色带不得再次出现。
            for (int vertex = 4; vertex < vertexCount; vertex++) {
                int offset = vertex * 6;
                boolean edgeColor = Math.abs(vertices[offset + 2] - edge.red()) < 1.0e-6f
                        && Math.abs(vertices[offset + 3] - edge.green()) < 1.0e-6f
                        && Math.abs(vertices[offset + 4] - edge.blue()) < 1.0e-6f;
                assertFalse(edgeColor, "no inset edge-bar geometry may remain at " + width + "x" + height);
            }
        }

        HudBuilder.Frame cached = new HudBuilder.Frame();
        assertTrue(cached.updateHud(1310, 1058, sceneState, full));
        assertFalse(cached.updateHud(1310, 1058, sceneState, full));
        assertTrue(cached.updateHud(2561, 1441, sceneState, full));
        assertNotEquals(cached.signature(), 0L);
    }

    @Test
    void underwaterSkyFadesSmoothlyInsteadOfPopping() {
        Camera camera = new SceneCamera(new Vec3(8.5, 2.0, 8.5), 180.0f, 74.0f, 70.0f, 0.1f)
                .toCamera(16.0f / 9.0f, 120.0f);
        HudBuilder.Frame baseline = new HudBuilder.Frame();
        assertTrue(baseline.updateSky(1280, 720, EnvironmentState.DAY, camera, UnderwaterState.NONE, null));
        int baselineVertices = baseline.skyVertexCount();
        assertTrue(baselineVertices > 0);
        float[] baselineData = baseline.skyVertexDataUnsafe();

        float[] previous = new float[baselineVertices * 6];
        System.arraycopy(baselineData, 0, previous, 0, previous.length);
        float strength = 0.5f;
        HudBuilder.Frame frame = new HudBuilder.Frame();
        assertTrue(frame.updateSky(1280, 720, EnvironmentState.DAY, camera, underwater(strength), null));
        assertEquals(baselineVertices, frame.skyVertexCount(),
                "partial immersion must keep sky geometry present for fading");
        float[] faded = frame.skyVertexDataUnsafe();
        for (int vertex = 0; vertex < baselineVertices; vertex++) {
            int offset = vertex * 6;
            assertEquals(previous[offset + 2], faded[offset + 2], 1.0e-6f);
            assertEquals(previous[offset + 3], faded[offset + 3], 1.0e-6f);
            assertEquals(previous[offset + 4], faded[offset + 4], 1.0e-6f);
            assertEquals(previous[offset + 5] * strength, faded[offset + 5], 1.0e-5f,
                    "sky alpha must scale with immersion strength");
        }
        assertTrue(frame.updateSky(1280, 720, EnvironmentState.DAY, camera, underwater(0.75f), null),
                "sky must rebuild as fade strength changes");
        HudBuilder.Frame hidden = new HudBuilder.Frame();
        assertTrue(hidden.updateSky(1280, 720, EnvironmentState.DAY, camera, underwater(1.0f), null));
        assertEquals(0, hidden.skyVertexCount(), "fully immersed sky is hidden");
    }
}
