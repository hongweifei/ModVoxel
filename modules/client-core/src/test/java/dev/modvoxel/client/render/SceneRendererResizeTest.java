package dev.modvoxel.client.render;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.SceneCamera;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.text.FakeGlyphSource;
import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.text.GlyphAtlas;
import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextMeshBuilder;
import dev.modvoxel.client.text.TextStyle;
import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.client.ui.UiCanvas;
import dev.modvoxel.client.ui.UiMesh;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.HudBuilder;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderCapabilities;
import dev.modvoxel.render.RenderFrame;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.SurfaceDescriptor;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.mesh.VertexLayout;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import dev.modvoxel.render.texture.TextureFormat;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SceneRendererResizeTest {

    private static final TextStyle OVERLAY_TEXT_STYLE =
            new TextStyle(12, 0xFFFFFF, 1.0f, false, false, false, 1.0f, 0.0f);

    @Test
    void handlesResizeScreenshotsHudRebuildsAndDrawOrder() {
        handlesResizeSequenceZeroSizeScreenshotsAndHudTextBufferRebuilds();
        celestialSkyIsDrawnBeforeTerrainAndSelectionOverlayStaysDepthTested();
    }

    private void handlesResizeSequenceZeroSizeScreenshotsAndHudTextBufferRebuilds() {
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
        RecordingDevice device = new RecordingDevice();
        RecordingSurface surface = new RecordingSurface(1568, 1056);
        TextRenderer textRenderer = new TextRenderer(
                FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
        int[] overlayCanvasSize = new int[2];
        HudOverlaySource overlaySource = new HudOverlaySource() {
            @Override
            public UiMesh buildUi(int width, int height, ProceduralAtlas currentAtlas, TextRenderer text) {
                return UiMesh.EMPTY;
            }

            @Override
            public boolean paintInto(UiCanvas canvas, ProceduralAtlas currentAtlas, TextRenderer text) {
                overlayCanvasSize[0] = (int) canvas.width();
                overlayCanvasSize[1] = (int) canvas.height();
                canvas.fillRect(2.0f, 2.0f, Math.max(8.0f, canvas.width() / 4.0f),
                        Math.max(4.0f, canvas.height() / 8.0f), 0x203040, 0.8f);
                if (text != null) {
                    text.draw(canvas, "resize", 8.0f, 8.0f, OVERLAY_TEXT_STYLE, TextAlignment.LEFT);
                }
                return true;
            }
        };
        SceneOverlay overlay = new SceneOverlay(null, null, overlaySource, false);
        SceneState state = new SceneState(
                new SceneCamera(new Vec3(8.5, 66.0, 8.5), 0.0f, 0.0f, 70.0f, 0.1f), 0, List.of());

        SceneRenderer renderer = new SceneRenderer(device, surface, atlas, dummyShaders(), textRenderer);
        ChunkRenderer chunks = new ChunkRenderer(
                device, fixture.newWorld(), visuals, 1, false, 1, 2, 0L);
        try {
            int[][] sizes = {
                    {1568, 1056},
                    {960, 540},
                    {1920, 1080},
                    {640, 360},
                    {1568, 1056}
            };
            float[] firstProjection = null;
            float[] previousProjection = null;
            int previousWidth = -1;
            int previousHeight = -1;
            float[] previousHudSample = null;
            int hudUpdatesSeen = 0;
            for (int index = 0; index < sizes.length; index++) {
                int width = sizes[index][0];
                int height = sizes[index][1];
                surface.resize(width, height);
                device.meshUpdates.clear();
                Path screenshot = index == 1 || index == 3
                        ? Path.of(".work/resize-test-" + width + "x" + height + ".png")
                        : null;
                renderer.render(state, chunks, screenshot != null, screenshot,
                        EnvironmentState.DAY, overlay);
                RecordingSession session = device.lastSession;
                assertNotNull(session, "positive resize frame must begin a frame session");
                assertEquals(width, session.width);
                assertEquals(height, session.height);
                assertTrue(surface.lastFrame.isPresented(), "positive resize frame must be presented");
                assertEquals(width, surface.width());
                assertEquals(height, surface.height());
                assertTrue(session.hudDraws > 0, "HUD must draw after resize");
                assertTrue(session.textDraws > 0, "text overlay must draw after resize");
                assertEquals(width, overlayCanvasSize[0], "overlay canvas width must follow framebuffer");
                assertEquals(height, overlayCanvasSize[1], "overlay canvas height must follow framebuffer");

                if (screenshot != null) {
                    assertNotNull(session.screenshot);
                    assertEquals(screenshot, session.screenshot.path());
                    assertEquals(width, session.screenshot.width());
                    assertEquals(height, session.screenshot.height());
                }

                if (firstProjection == null) {
                    firstProjection = session.viewProjection;
                } else if (width * previousHeight != previousWidth * height) {
                    assertFalse(Arrays.equals(previousProjection, session.viewProjection),
                            "projection must update when aspect changes");
                } else {
                    assertArrayEquals(previousProjection, session.viewProjection,
                            "same aspect must reuse equivalent projection");
                }
                if (index == sizes.length - 1) {
                    assertArrayEquals(firstProjection, session.viewProjection,
                            "returning to the original size must restore the original projection");
                }
                previousProjection = session.viewProjection;
                previousWidth = width;
                previousHeight = height;

                MeshUpdate hudUpdate = lastHudUpdate(device);
                assertNotNull(hudUpdate, "each positive resize frame must update HUD geometry");
                hudUpdatesSeen++;
                if (previousHudSample != null) {
                    assertFalse(Arrays.equals(previousHudSample, hudUpdate.sample),
                            "HUD vertex data must change with framebuffer dimensions");
                    assertFalse(hudUpdate.sample.length == 0);
                }
                previousHudSample = hudUpdate.sample;
                assertTrue(hasTextUpdate(device), "text overlay mesh must be rebuilt after resize");
            }
            assertEquals(sizes.length, hudUpdatesSeen);

            // 最小化/零可绘制：获取返回零大小帧，渲染跳过工作，不存在。
            int sessionsBeforeZero = device.sessions.size();
            surface.resize(0, 0);
            device.meshUpdates.clear();
            renderer.render(state, chunks, false, null, EnvironmentState.DAY, overlay);
            assertEquals(sessionsBeforeZero, device.sessions.size(),
                    "zero-size frame must not begin a render session");
            RecordingFrame zeroFrame = surface.lastFrame;
            assertNotNull(zeroFrame);
            assertEquals(0, zeroFrame.width());
            assertEquals(0, zeroFrame.height());
            assertFalse(zeroFrame.isPresented());
            assertTrue(zeroFrame.isClosed());

            // 最小化后恢复正尺寸再次使用当前尺寸渲染。
            surface.resize(960, 540);
            renderer.render(state, chunks, false, null, EnvironmentState.DAY, overlay);
            RecordingSession restored = device.lastSession;
            assertNotNull(restored);
            assertEquals(960, restored.width);
            assertEquals(540, restored.height);
            assertTrue(surface.lastFrame.isPresented());
            assertNotNull(lastHudUpdate(device));
            assertTrue(hasTextUpdate(device));
        } finally {
            chunks.close();
            renderer.close();
            device.close();
            surface.close();
        }
    }

    @Test
    void selectionOverlayAndCracksAreSubmittedBeforeTranslucentWater() throws InterruptedException {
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
        RecordingDevice device = new RecordingDevice();
        RecordingSurface surface = new RecordingSurface(1280, 720);
        SceneRenderer renderer = new SceneRenderer(device, surface, atlas, dummyShaders(), null);
        var world = fixture.newWorld();
        world.setBlockState(8, 1, 8, fixture.stone.defaultState());
        world.setBlockState(8, 2, 8, fixture.water.defaultState());
        ChunkRenderer chunks = new ChunkRenderer(device, world, visuals, 1, false, 1, 64, 0L);
        SceneState state = new SceneState(
                new SceneCamera(new Vec3(8.5, 4.0, 11.5), 0.0f, -35.0f, 70.0f, 0.1f),
                0, List.of());
        BlockPos targetPosition = new BlockPos(8, 1, 8);
        var targetShape = visuals.shape(fixture.stone.defaultState());
        String translucentDraw = "drawTranslucent:terrain-translucent:LESS_OR_EQUAL:false";
        String overlayDraw = "drawOpaque:overlay:LESS_OR_EQUAL:false";
        try {
            SceneOverlay plainOverlay = new SceneOverlay(
                    new SceneOverlay.TargetOverlay(targetPosition, targetShape, 0.0f),
                    null, HudOverlaySource.NONE, false);
            RecordingSession session = null;
            boolean drewWater = false;
            for (int attempt = 0; attempt < 300 && !drewWater; attempt++) {
                renderer.render(state, chunks, false, null, EnvironmentState.DAY, plainOverlay);
                session = device.lastSession;
                drewWater = session != null && session.events.contains(translucentDraw);
                if (!drewWater) {
                    Thread.sleep(2L);
                }
            }
            assertTrue(drewWater, "water chunk must upload before checking translucent ordering");

            SceneOverlay crackOverlay = new SceneOverlay(
                    new SceneOverlay.TargetOverlay(targetPosition, targetShape, 0.5f),
                    null, HudOverlaySource.NONE, false);
            renderer.render(state, chunks, false, null, EnvironmentState.DAY, crackOverlay);
            session = device.lastSession;
            assertNotNull(session);
            int overlayIndex = session.events.indexOf(overlayDraw);
            int firstLiquidPipelineDraw = -1;
            int lastLiquidPipelineDraw = -1;
            for (int index = 0; index < session.events.size(); index++) {
                if (translucentDraw.equals(session.events.get(index))) {
                    if (firstLiquidPipelineDraw < 0) {
                        firstLiquidPipelineDraw = index;
                    }
                    lastLiquidPipelineDraw = index;
                }
            }
            assertTrue(overlayIndex >= 0, "selection overlay must be submitted");
            assertTrue(firstLiquidPipelineDraw >= 0 && firstLiquidPipelineDraw < overlayIndex,
                    "crack overlay must be submitted before translucent water");
            assertTrue(lastLiquidPipelineDraw > overlayIndex,
                    "water must be submitted after the selection overlay so it cannot look detached");
        } finally {
            chunks.close();
            renderer.close();
            device.close();
            surface.close();
        }
    }

    private void celestialSkyIsDrawnBeforeTerrainAndSelectionOverlayStaysDepthTested() {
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
        RecordingDevice device = new RecordingDevice();
        RecordingSurface surface = new RecordingSurface(1280, 720);
        SceneRenderer renderer = new SceneRenderer(device, surface, atlas, dummyShaders(), null);
        var world = fixture.newWorld();
        // 坚固的悬垂物直接位于相机上方，正午的阳光在其后面。
        for (int x = 6; x <= 10; x++) {
            for (int z = 8; z <= 12; z++) {
                world.setBlockState(x, 6, z, fixture.stone.defaultState());
            }
        }
        ChunkRenderer chunks = new ChunkRenderer(device, world, visuals, 1, false, 1, 2, 0L);
        SceneState state = new SceneState(
                new SceneCamera(new Vec3(8.5, 2.0, 8.5), 180.0f, 74.0f, 70.0f, 0.1f),
                0, List.of());
        SceneOverlay.TargetOverlay target = new SceneOverlay.TargetOverlay(
                new BlockPos(8, 6, 9), visuals.shape(fixture.stone.defaultState()), 0.0f);
        SceneOverlay overlay = new SceneOverlay(target, null, HudOverlaySource.NONE, false);
        try {
            renderer.render(state, chunks, false, null, EnvironmentState.DAY, overlay);
            RecordingSession session = device.lastSession;
            assertNotNull(session);
            int skyBegin = session.events.indexOf("beginTerrain:hud:DISABLED:false");
            int skyDraw = session.events.indexOf("drawOpaque:hud:DISABLED:false");
            int terrainBegin = session.events.indexOf("beginTerrain:terrain-opaque:LESS_OR_EQUAL:true");
            int overlayBegin = session.events.indexOf("beginTerrain:overlay:LESS_OR_EQUAL:false");
            int overlayDraw = session.events.indexOf("drawOpaque:overlay:LESS_OR_EQUAL:false");
            int hudBegin = session.events.indexOf("beginHud:hud:DISABLED:false");
            int hudDraw = session.events.indexOf("drawHud:hud:DISABLED:false");
            assertTrue(skyBegin >= 0 && skyDraw > skyBegin,
                    "celestial sky pass must be submitted before terrain");
            assertTrue(terrainBegin > skyDraw,
                    "opaque terrain must begin after the celestial sky pass");
            assertTrue(overlayBegin > terrainBegin && overlayDraw > overlayBegin,
                    "selection overlay must use the depth-tested world pass after terrain");
            assertTrue(hudBegin > overlayDraw && hudDraw > hudBegin,
                    "HUD must draw after the world-space selection overlay");
        } finally {
            chunks.close();
            renderer.close();
            device.close();
            surface.close();
        }
    }

    @Test
    void underwaterStateHysteresisAndFullScreenTintSurviveBobbingResizeAndExit() {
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
        RecordingDevice device = new RecordingDevice();
        RecordingSurface surface = new RecordingSurface(1310, 1058);
        SceneRenderer renderer = new SceneRenderer(device, surface, atlas, dummyShaders(), null);
        var world = fixture.newWorld();
        world.setBlockState(5, 10, 5, fixture.water.defaultState());
        ChunkRenderer chunks = new ChunkRenderer(device, world, visuals, 1, false, 1, 4, 0L);
        float surfaceY = 10.0f + 8.0f / 9.0f;
        try {
            SceneState above = new SceneState(
                    new SceneCamera(new Vec3(5.5, surfaceY + 0.8, 5.5), 0.0f, 0.0f, 70.0f, 0.1f),
                    0, List.of());
            renderer.render(above, chunks, false, null, EnvironmentState.DAY);
            assertFalse(device.lastSession.underwater.underwater(),
                    "clear air above the water must start with no underwater effect");

            SceneState shallow = new SceneState(
                    new SceneCamera(new Vec3(5.5, surfaceY - 0.02, 5.5), 0.0f, 0.0f, 70.0f, 0.1f),
                    0, List.of());
            for (int frame = 0; frame < 3; frame++) {
                renderer.render(shallow, chunks, false, null, EnvironmentState.DAY);
                assertFalse(device.lastSession.underwater.underwater(),
                        "shallow dips below the enter threshold must not flip underwater state");
            }

            SceneState deep = new SceneState(
                    new SceneCamera(new Vec3(5.5, surfaceY - 0.5, 5.5), 0.0f, 0.0f, 70.0f, 0.1f),
                    0, List.of());
            float previousStrength = 0.0f;
            for (int frame = 0; frame < 16; frame++) {
                renderer.render(deep, chunks, false, null, EnvironmentState.DAY);
                RecordingSession session = device.lastSession;
                assertTrue(session.underwater.underwater());
                assertTrue(session.underwater.strength() >= previousStrength - 1.0e-6f);
                assertTrue(session.underwater.strength() <= 1.0f);
                previousStrength = session.underwater.strength();
            }
            assertEquals(1.0f, previousStrength, 1.0e-6f);

            SceneState farAbove = new SceneState(
                    new SceneCamera(new Vec3(5.5, surfaceY + 2.0, 5.5), 0.0f, 0.0f, 70.0f, 0.1f),
                    0, List.of());
            renderer.render(farAbove, chunks, false, null, EnvironmentState.DAY);
            assertTrue(device.lastSession.underwater.underwater(),
                    "first frame after leaving the hysteresis band fades out instead of cutting");
            assertTrue(previousStrength - device.lastSession.underwater.strength()
                    <= 0.125f + 1.0e-6f);
            previousStrength = device.lastSession.underwater.strength();
            int fadeFrames = 1;
            while (device.lastSession.underwater.underwater() && fadeFrames < 32) {
                renderer.render(farAbove, chunks, false, null, EnvironmentState.DAY);
                assertTrue(device.lastSession.underwater.strength() <= previousStrength + 1.0e-6f);
                assertTrue(previousStrength - device.lastSession.underwater.strength()
                        <= 0.125f + 1.0e-6f);
                previousStrength = device.lastSession.underwater.strength();
                fadeFrames++;
            }
            assertTrue(fadeFrames > 1, "exit must smooth over multiple frames");
            assertSame(dev.modvoxel.client.scene.UnderwaterState.NONE, device.lastSession.underwater);

            // 重新进入水下，然后在水面上下小幅浮动：状态保持锁存，强度只能逐帧平滑变化。
            for (int frame = 0; frame < 12; frame++) {
                renderer.render(deep, chunks, false, null, EnvironmentState.DAY);
            }
            previousStrength = device.lastSession.underwater.strength();
            assertEquals(1.0f, previousStrength, 1.0e-6f);
            SceneState belowSurface = new SceneState(
                    new SceneCamera(new Vec3(5.5, surfaceY - 0.03, 5.5), 0.0f, 0.0f, 70.0f, 0.1f),
                    0, List.of());
            SceneState justAboveSurface = new SceneState(
                    new SceneCamera(new Vec3(5.5, surfaceY + 0.05, 5.5), 0.0f, 0.0f, 70.0f, 0.1f),
                    0, List.of());
            for (int frame = 0; frame < 8; frame++) {
                renderer.render((frame & 1) == 0 ? belowSurface : justAboveSurface,
                        chunks, false, null, EnvironmentState.DAY);
                RecordingSession session = device.lastSession;
                assertTrue(session.underwater.underwater(),
                        "hysteresis must keep the underwater state stable while bobbing at the surface");
                assertTrue(Math.abs(session.underwater.strength() - previousStrength)
                                <= 0.125f + 1.0e-6f,
                        "strength must slew instead of flipping");
                previousStrength = session.underwater.strength();
            }

            // 在不同分辨率下检查遮罩仍严格覆盖整个帧缓冲。
            for (int frame = 0; frame < 12; frame++) {
                renderer.render(deep, chunks, false, null, EnvironmentState.DAY);
            }
            assertTrue(device.lastSession.underwater.underwater());
            int[][] sizes = {{1310, 1058}, {2560, 1440}, {960, 540}};
            for (int[] size : sizes) {
                surface.resize(size[0], size[1]);
                renderer.render(deep, chunks, false, null, EnvironmentState.DAY);
                RecordingSession session = device.lastSession;
                assertEquals(size[0], session.width);
                assertEquals(size[1], session.height);
                assertTrue(session.underwater.underwater());
                MeshUpdate hud = lastHudUpdate(device);
                assertNotNull(hud, "underwater HUD must be rebuilt after resize");
                assertFullScreenQuad(hud.sample, session.underwater);
            }
        } finally {
            chunks.close();
            renderer.close();
            device.close();
            surface.close();
        }
    }

    private static void assertFullScreenQuad(float[] vertices, dev.modvoxel.client.scene.UnderwaterState underwater) {
        float[][] expected = {{-1.0f, 1.0f}, {-1.0f, -1.0f}, {1.0f, -1.0f}, {1.0f, 1.0f}};
        for (int vertex = 0; vertex < 4; vertex++) {
            assertEquals(expected[vertex][0], vertices[vertex * 6], 1.0e-6f);
            assertEquals(expected[vertex][1], vertices[vertex * 6 + 1], 1.0e-6f);
            assertEquals(underwater.hudTintColor().red(), vertices[vertex * 6 + 2], 1.0e-6f);
            assertEquals(underwater.hudTintColor().green(), vertices[vertex * 6 + 3], 1.0e-6f);
            assertEquals(underwater.hudTintColor().blue(), vertices[vertex * 6 + 4], 1.0e-6f);
            assertEquals(underwater.tintAlpha(), vertices[vertex * 6 + 5], 1.0e-6f);
        }
    }

    private static MeshUpdate lastHudUpdate(RecordingDevice device) {
        for (int index = device.meshUpdates.size() - 1; index >= 0; index--) {
            MeshUpdate update = device.meshUpdates.get(index);
            if ((update.bufferId == 0 || update.bufferId == 1)
                    && update.layout.equals(HudBuilder.LAYOUT)) {
                return update;
            }
        }
        return null;
    }

    private static boolean hasTextUpdate(RecordingDevice device) {
        for (MeshUpdate update : device.meshUpdates) {
            if (update.layout.equals(TextMeshBuilder.LAYOUT)) {
                return true;
            }
        }
        return false;
    }

    private static SceneShaders dummyShaders() {
        ShaderSource vertex = new ShaderSource(ShaderStage.VERTEX, "main", "void main() {}");
        ShaderSource fragment = new ShaderSource(ShaderStage.FRAGMENT, "main", "void main() {}");
        return new SceneShaders(vertex, fragment, vertex, fragment, vertex, fragment, vertex, fragment);
    }

    private record ScreenshotRequest(Path path, int width, int height) {
    }

    private record MeshUpdate(int bufferId, VertexLayout layout, int vertexCount, int indexCount, float[] sample) {
    }

    private static final class RecordingDevice implements ClientRenderDevice {
        final List<RecordingSession> sessions = new ArrayList<>();
        final List<MeshUpdate> meshUpdates = new ArrayList<>();
        final List<FakeTexture> textures = new ArrayList<>();
        RecordingSession lastSession;
        int nextBufferId;

        @Override
        public BackendKind backendKind() {
            return BackendKind.OPENGL_ES;
        }

        @Override
        public RenderCapabilities capabilities() {
            return new RenderCapabilities(BackendKind.OPENGL_ES, "resize-test", 1024, 2, false, false);
        }

        @Override
        public RenderSurface createSurface(SurfaceDescriptor descriptor) {
            throw new UnsupportedOperationException("Surface supplied directly by the test");
        }

        @Override
        public MeshBuffer createMeshBuffer(MeshData data, MeshUsage usage) {
            return new FakeMeshBuffer(this, nextBufferId++, data.layout(), usage);
        }

        @Override
        public Texture createTexture(TextureDescriptor descriptor, TextureData data) {
            FakeTexture texture = new FakeTexture(descriptor, data.width(), data.height());
            textures.add(texture);
            return texture;
        }

        @Override
        public void updateTexture(
                Texture texture, int x, int y, int width, int height, TextureData data) {
            throw new AssertionError("Expected raw texture updates for font regions");
        }

        @Override
        public void updateTextureRaw(
                Texture texture,
                int x,
                int y,
                int width,
                int height,
                TextureFormat format,
                byte[] pixels,
                int offset,
                int length) {
            assertNotNull(texture);
            assertNotNull(format);
            assertEquals((long) width * height * format.bytesPerPixel(), length);
            assertTrue(offset >= 0 && (long) offset + length <= pixels.length);
        }

        @Override
        public ShaderModule compileShader(ShaderSource source) {
            return new FakeShaderModule(source.stage());
        }

        @Override
        public RenderPipeline createPipeline(PipelineDescriptor descriptor, List<ShaderModule> shaders) {
            return new FakePipeline(descriptor);
        }

        @Override
        public FrameSession beginFrame(RenderFrame frame, int width, int height) {
            RecordingSession session = new RecordingSession(frame, width, height);
            lastSession = session;
            sessions.add(session);
            return session;
        }

        void recordMeshUpdate(
                int bufferId, VertexLayout layout, float[] vertices, int vertexCount, int indexCount) {
            int sampleFloats = Math.min(vertexCount * layout.floatsPerVertex(), 256);
            meshUpdates.add(new MeshUpdate(
                    bufferId, layout, vertexCount, indexCount,
                    Arrays.copyOf(vertices, sampleFloats)));
        }

        @Override
        public void close() {
        }
    }

    private static final class RecordingSession implements ClientRenderDevice.FrameSession {
        final int width;
        final int height;
        final List<String> events = new ArrayList<>();
        float[] viewProjection;
        dev.modvoxel.client.scene.UnderwaterState underwater;
        int hudDraws;
        int textDraws;
        ScreenshotRequest screenshot;
        private String activeOpaque = "none";
        private String activeTranslucent = "none";
        private String activeHud = "none";

        RecordingSession(RenderFrame frame, int width, int height) {
            this.width = width;
            this.height = height;
        }

        private static String describe(RenderPipeline pipeline) {
            PipelineDescriptor descriptor = pipeline.descriptor();
            return descriptor.name() + ":" + descriptor.depthMode() + ":" + descriptor.depthWrite();
        }

        @Override
        public void clear(float red, float green, float blue) {
        }

        @Override
        public void setEnvironment(dev.modvoxel.client.scene.EnvironmentState environment) {
        }

        @Override
        public void setUnderwater(dev.modvoxel.client.scene.UnderwaterState underwater) {
            this.underwater = underwater;
        }

        @Override
        public void setWaterAnimation(
                float timeSeconds,
                float originU,
                float originV,
                float tileU,
                float tileV,
                int frameCount) {
        }

        @Override
        public void setLiquidMaterials(dev.modvoxel.client.scene.LiquidMaterialTable materials) {
        }

        @Override
        public void beginTerrain(
                Mat4 viewProjection,
                float eyeX,
                float eyeY,
                float eyeZ,
                float fogStart,
                float fogEnd,
                RenderPipeline opaquePipeline,
                RenderPipeline translucentPipeline,
                Texture atlas) {
            this.viewProjection = viewProjection.toColumnMajor();
            activeOpaque = describe(opaquePipeline);
            activeTranslucent = describe(translucentPipeline);
            events.add("beginTerrain:" + activeOpaque);
        }

        @Override
        public void drawOpaque(MeshBuffer mesh) {
            events.add("drawOpaque:" + activeOpaque);
        }

        @Override
        public void drawTranslucent(MeshBuffer mesh) {
            events.add("drawTranslucent:" + activeTranslucent);
        }

        @Override
        public void drawWorldPass(
                MeshBuffer mesh,
                RenderPipeline pipeline,
                RenderPipeline translucentTerrain,
                Texture atlas,
                Mat4 viewProjection,
                float eyeX,
                float eyeY,
                float eyeZ,
                float fogStart,
                float fogEnd) {
            beginTerrain(viewProjection, eyeX, eyeY, eyeZ, fogStart, fogEnd,
                    pipeline, translucentTerrain, atlas);
            drawOpaque(mesh);
        }

        @Override
        public void beginHud(RenderPipeline hudPipeline) {
            activeHud = describe(hudPipeline);
            events.add("beginHud:" + activeHud);
        }

        @Override
        public void drawHud(MeshBuffer hudMesh) {
            hudDraws++;
            events.add("drawHud:" + activeHud);
        }

        @Override
        public void beginText(RenderPipeline textPipeline, Texture fontAtlas) {
        }

        @Override
        public void drawText(MeshBuffer textMesh) {
            textDraws++;
        }

        @Override
        public void captureScreenshot(Path file) {
            screenshot = new ScreenshotRequest(file, width, height);
        }
    }

    private static final class FakeMeshBuffer implements MeshBuffer {
        private final RecordingDevice device;
        private final int id;
        private final VertexLayout layout;
        private final MeshUsage usage;
        private int vertexCount;
        private int indexCount;

        FakeMeshBuffer(RecordingDevice device, int id, VertexLayout layout, MeshUsage usage) {
            this.device = device;
            this.id = id;
            this.layout = layout;
            this.usage = usage;
        }

        @Override
        public MeshUsage usage() {
            return usage;
        }

        @Override
        public int vertexCount() {
            return vertexCount;
        }

        @Override
        public int indexCount() {
            return indexCount;
        }

        @Override
        public void update(MeshData data) {
            vertexCount = data.vertexCount();
            indexCount = data.indexCount();
            device.recordMeshUpdate(id, data.layout(), data.vertexDataUnsafe(), vertexCount, indexCount);
        }

        @Override
        public void updateRaw(
                VertexLayout newLayout,
                float[] vertices,
                int newVertexCount,
                int[] indices,
                int newIndexCount) {
            vertexCount = newVertexCount;
            indexCount = newIndexCount;
            device.recordMeshUpdate(id, newLayout, vertices, newVertexCount, newIndexCount);
        }

        @Override
        public void close() {
        }
    }

    private static final class FakeTexture implements Texture {
        private final TextureDescriptor descriptor;
        private final int width;
        private final int height;

        FakeTexture(TextureDescriptor descriptor, int width, int height) {
            this.descriptor = descriptor;
            this.width = width;
            this.height = height;
        }

        @Override
        public TextureDescriptor descriptor() {
            return descriptor;
        }

        @Override
        public int width() {
            return width;
        }

        @Override
        public int height() {
            return height;
        }

        @Override
        public void close() {
        }
    }

    private static final class FakeShaderModule implements ShaderModule {
        private final ShaderStage stage;

        FakeShaderModule(ShaderStage stage) {
            this.stage = stage;
        }

        @Override
        public ShaderStage stage() {
            return stage;
        }

        @Override
        public String entryPoint() {
            return "main";
        }

        @Override
        public void close() {
        }
    }

    private static final class FakePipeline implements RenderPipeline {
        private final PipelineDescriptor descriptor;

        FakePipeline(PipelineDescriptor descriptor) {
            this.descriptor = Objects.requireNonNull(descriptor, "descriptor");
        }

        @Override
        public PipelineDescriptor descriptor() {
            return descriptor;
        }

        @Override
        public void close() {
        }
    }

    private static final class RecordingFrame implements RenderFrame {
        private final int index;
        private final int width;
        private final int height;
        private boolean presented;
        private boolean closed;

        RecordingFrame(int index, int width, int height) {
            this.index = index;
            this.width = width;
            this.height = height;
        }

        @Override
        public int index() {
            return index;
        }

        @Override
        public int width() {
            return width;
        }

        @Override
        public int height() {
            return height;
        }

        @Override
        public boolean isPresented() {
            return presented;
        }

        @Override
        public void present() {
            if (closed) {
                throw new IllegalStateException("Frame is closed");
            }
            if (presented) {
                throw new IllegalStateException("Frame already presented");
            }
            presented = true;
        }

        @Override
        public void close() {
            closed = true;
        }

        boolean isClosed() {
            return closed;
        }
    }

    private static final class RecordingSurface implements RenderSurface {
        private final SurfaceDescriptor descriptor = SurfaceDescriptor.offscreen(1568, 1056);
        private int width;
        private int height;
        private int nextFrameIndex;
        private RecordingFrame lastFrame;
        private boolean closed;

        RecordingSurface(int width, int height) {
            this.width = width;
            this.height = height;
        }

        @Override
        public void resize(int width, int height) {
            if (width < 0 || height < 0) {
                throw new IllegalArgumentException("negative resize");
            }
            this.width = width;
            this.height = height;
        }

        @Override
        public SurfaceDescriptor descriptor() {
            return descriptor;
        }

        @Override
        public int width() {
            return width;
        }

        @Override
        public int height() {
            return height;
        }

        @Override
        public boolean isClosed() {
            return closed;
        }

        @Override
        public RenderFrame acquireFrame() {
            RecordingFrame frame = new RecordingFrame(nextFrameIndex++, width, height);
            lastFrame = frame;
            return frame;
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
