package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.effect.ParticleSystem;
import dev.modvoxel.client.scene.HotbarSlot;
import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.text.FakeGlyphSource;
import dev.modvoxel.client.text.GlyphAtlas;
import dev.modvoxel.client.render.OverlayMeshBuilder;
import dev.modvoxel.client.render.ParticleMeshBuilder;
import dev.modvoxel.client.render.SceneOverlay;
import dev.modvoxel.client.render.TargetOverlayMeshBuilder;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.world.VoxelMesher;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.scene.Camera;
import dev.modvoxel.render.texture.AtlasSprite;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiOverlayTest {

    @Test
    void pauseMenuDebugInfoAndUiStateComposeOverlayMeshes() {
        pauseMenuButtonsHitTestAndRender();
        debugInfoLinesCoverRequiredFields();
        combinedOverlayHostAndToastRenderHudGeometry();
        overlayComposerComposesHudDebugAndToastTextMeshes();
    }

    @Test
    void crackOverlayAndWorldOverlayMeshesUseExpectedSpritesAndDepth() {
        targetCrackOverlayUsesStagedAtlasSpritesAndShapeFaces();
        overlayMeshProjectsSelectionAndParticleMeshesKeepDepth();
    }

    private void pauseMenuButtonsHitTestAndRender() {
        PauseMenu menu = new PauseMenu(false);
        assertEquals(4, menu.buttons().size());
        assertEquals(List.of(PauseMenu.Action.RESUME, PauseMenu.Action.TOGGLE_FLY,
                PauseMenu.Action.SCREENSHOT, PauseMenu.Action.QUIT),
                menu.buttons().stream().map(PauseMenu.Button::action).toList());
        assertEquals("FLY: OFF", menu.buttons().get(1).label());
        menu.setFlying(true);
        assertEquals("FLY: ON", menu.buttons().get(1).label());

        for (int index = 0; index < PauseMenu.BUTTON_COUNT; index++) {
            InventoryLayout.Rect rect = menu.buttonRect(index, 960, 540);
            assertTrue(rect.x0() >= 0 && rect.x1() <= 960);
            assertTrue(rect.y0() >= 0 && rect.y1() <= 540);
            assertEquals(menu.buttons().get(index).action(),
                    menu.buttonAt(rect.centerX(), rect.centerY(), 960, 540));
        }
        assertNull(menu.buttonAt(0, 0, 960, 540));
        assertThrows(IndexOutOfBoundsException.class, () -> PauseMenu.buttonY(4, 540));
        assertThrows(IndexOutOfBoundsException.class, () -> menu.buttonRect(-1, 960, 540));

        TextRenderer pauseText = new TextRenderer(
                FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
        UiHost host = new UiHost(UiTheme.DARK, UiViewport.of(960, 540, 1.0f), UiStrings.english());
        host.setReducedMotion(true);
        host.setTextRenderer(pauseText);
        host.pointerMove(480, 270, false, false, false);
        host.pushImmediate(new PauseScreen(
                () -> new PauseScreen.PauseInfo("Test", 42L, 1, 2, 3, 60L, "overworld", 10, false),
                null, null, null, null, null, null));
        UiCanvas canvas = new UiCanvas(960, 540);
        host.draw(canvas, pauseText);
        UiMesh mesh = UiMesh.of(canvas);
        assertEquals(UiCanvas.LAYOUT, mesh.solid().layout());
        assertTrue(mesh.solid().vertexCount() > 20);
        assertEquals(0, mesh.solid().indexCount() % 3);
        assertTrue(mesh.solid().triangleCount() > 0);
        assertFalse(mesh.textPages().isEmpty());

        UiHost zeroHost = new UiHost(UiTheme.DARK, UiViewport.of(0, 0, 1.0f), UiStrings.english());
        zeroHost.pushImmediate(new PauseScreen(
                () -> new PauseScreen.PauseInfo("Test", 42L, 1, 2, 3, 60L, "overworld", 10, false),
                null, null, null, null, null, null));
        UiCanvas zeroCanvas = new UiCanvas(0, 0);
        zeroHost.draw(zeroCanvas, pauseText);
        assertTrue(UiMesh.of(zeroCanvas).isEmpty());
    }

    private void debugInfoLinesCoverRequiredFields() {
        DebugInfo info = new DebugInfo(59.5, 16.8f, "OPENGL", "Test Renderer",
                8.5, 67.6, 8.5, 0, 0, "modvoxel.deepfreeze:cold_peaks",
                "modvoxel.stone:stone @ 1,2,3 {lit=true}", 4, 169, 145, 318468,
                0.3f, 128, 512, 42L, 30);
        var lines = info.lines();
        String joined = String.join("\n", lines);
        for (String expected : new String[] {"FPS", "FRAME", "BACKEND OPENGL", "RENDERER Test Renderer",
                "POS", "CHUNK", "BIOME", "TARGET", "ENTITIES", "VISIBLE", "TRIS", "TIME", "SEED",
                "MEMORY", "42"}) {
            assertTrue(joined.contains(expected), "missing debug field " + expected);
        }
        TextRenderer debugRenderer = new TextRenderer(
                FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
        UiHost debugHost = new UiHost(UiTheme.DARK, UiViewport.of(960, 540, 1.0f), UiStrings.english());
        debugHost.setReducedMotion(true);
        debugHost.setTextRenderer(debugRenderer);
        DebugHistory history = new DebugHistory();
        for (int sample = 0; sample < 12; sample++) {
            history.record(55.0 + sample, 16.0f + sample * 0.2f);
        }
        UiCanvas debugCanvas = new UiCanvas(960, 540);
        UiOverlayComposer.paint(debugCanvas, debugHost, debugRenderer, null, info, history);
        UiMesh mesh = UiMesh.of(debugCanvas);
        assertTrue(mesh.solid().vertexCount() > 0);
        assertEquals(UiCanvas.LAYOUT, mesh.solid().layout());
        assertTrue(mesh.textPages().size() > 0);
        UiCanvas zeroCanvas = new UiCanvas(0, 0);
        UiOverlayComposer.paint(zeroCanvas, debugHost, debugRenderer, null, info, history);
        assertTrue(UiMesh.of(zeroCanvas).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> new DebugInfo(-1.0, 0, "GL", "R", 0, 0, 0, 0, 0, "", "", 0, 0, 0, 0, 0, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new DebugInfo(1.0, 0, "GL", "R", Double.NaN, 0, 0, 0, 0, "", "", 0, 0, 0, 0, 0, 0, 0, 0, 0));
    }

    private void combinedOverlayHostAndToastRenderHudGeometry() {
        TextRenderer renderer = new TextRenderer(
                FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
        UiHost host = new UiHost(UiTheme.DARK, UiViewport.of(960, 540, 1.0f), UiStrings.english());
        host.setReducedMotion(true);
        host.setTextRenderer(renderer);

        UiCanvas emptyCanvas = new UiCanvas(960, 540);
        UiOverlayComposer.paint(emptyCanvas, host, renderer, null, null, null);
        assertTrue(UiMesh.of(emptyCanvas).isEmpty());

        PauseScreen pause = new PauseScreen(
                () -> new PauseScreen.PauseInfo("Test", 42L, 1, 2, 3, 60L, "overworld", 10, true),
                null, null, null, null, null, null);
        host.pushImmediate(pause);
        UiCanvas pausedCanvas = new UiCanvas(960, 540);
        UiOverlayComposer.paint(pausedCanvas, host, renderer, null, null, null);
        UiMesh pausedMesh = UiMesh.of(pausedCanvas);
        assertTrue(pausedMesh.solid().vertexCount() > 10);
        assertEquals(0, pausedMesh.solid().indexCount() % 3);
        assertFalse(pausedMesh.textPages().isEmpty());

        UiHost toastHost = new UiHost(UiTheme.DARK, UiViewport.of(960, 540, 1.0f), UiStrings.english());
        toastHost.setReducedMotion(true);
        toastHost.setTextRenderer(renderer);
        toastHost.toast("modvoxel.stone:stone", UiTheme.Status.INFO, 3000);
        UiCanvas toastCanvas = new UiCanvas(960, 540);
        UiOverlayComposer.paint(toastCanvas, toastHost, renderer, null, null, null);
        UiMesh toastMesh = UiMesh.of(toastCanvas);
        assertTrue(toastMesh.solid().vertexCount() > 10);
        assertEquals(0, toastMesh.solid().indexCount() % 3);
        assertFalse(toastMesh.textPages().isEmpty());

        UiCanvas zeroCanvas = new UiCanvas(0, 0);
        UiOverlayComposer.paint(zeroCanvas, toastHost, renderer, null, null, null);
        assertTrue(UiMesh.of(zeroCanvas).isEmpty());
    }

    private void overlayComposerComposesHudDebugAndToastTextMeshes() {
        TextRenderer renderer = new TextRenderer(
                FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
        DebugInfo debug = new DebugInfo(60, 16, "VULKAN", "GPU", 1, 2, 3, 0, 0,
                "biome", "none", 0, 1, 1, 10, 0.25f, 10, 100, 1, 1);
        DebugHistory history = new DebugHistory();
        history.record(60.0, 16.0f);
        UiHost host = new UiHost(UiTheme.DARK, UiViewport.of(960, 540, 1.0f), UiStrings.english());
        host.setReducedMotion(true);
        host.setTextRenderer(renderer);
        host.toast("Toast", UiTheme.Status.INFO, 3000);
        HudState hud = new HudState(0, List.of(HotbarSlot.EMPTY), List.of(), HotbarSlot.EMPTY,
                new HudState.Bars(10.0f, 10.0f, null, null, 1, 0.5f), null, "",
                HudState.CrosshairStyle.DEFAULT, false, List.of(), null, 0.0f, 0.0f);

        UiCanvas canvas = new UiCanvas(960, 540);
        UiOverlayComposer.paint(canvas, host, renderer, hud, debug, history);
        UiMesh mesh = UiMesh.of(canvas);
        assertFalse(mesh.isEmpty());
        assertTrue(mesh.solid().vertexCount() > 50);
        assertTrue(mesh.solid().indexCount() > 0);
        assertFalse(mesh.textPages().isEmpty());
        assertEquals(0, mesh.textPages().get(0).mesh().indexCount() % 6);
        assertEquals(UiCanvas.LAYOUT, mesh.solid().layout());

        UiCanvas hudCanvas = new UiCanvas(960, 540);
        UiOverlayComposer.paint(hudCanvas, host, renderer, hud, null, null);
        assertTrue(UiMesh.of(hudCanvas).solid().vertexCount() > 50);
    }

    private void targetCrackOverlayUsesStagedAtlasSpritesAndShapeFaces() {
        GameRegistry registry = new GameRegistry();
        Block snow = new Block(BlockSettings.builder().fullCube(false)
                .property(dev.modvoxel.api.content.BlockProperty.integer("layers", 1, 8, 1)).build());
        registry.register(Registries.BLOCK, ResourceLocation.of("test", "snow"), snow);
        ProceduralAtlas snowAtlas = ProceduralAtlas.generate(registry.registry(Registries.BLOCK));
        BlockVisuals snowVisuals = new BlockVisuals(
                registry.registry(Registries.BLOCK), snowAtlas, ResourceLocation.of("test", "air"));
        BlockVisuals.VisualShape snowShape = snowVisuals.shape(snow.states().get(3));
        assertEquals(1, snowShape.boxes().size());
        assertEquals(0, TargetOverlayMeshBuilder.buildCrack(snowAtlas,
                new SceneOverlay.TargetOverlay(new BlockPos(1, 2, 3), snowShape, 0.0f)).indexCount());
        for (float progress : new float[] {0.1f, 0.5f, 0.9f}) {
            int stage = TargetOverlayMeshBuilder.crackStage(progress);
            assertTrue(stage >= 1 && stage <= 3);
            MeshData crack = TargetOverlayMeshBuilder.buildCrack(snowAtlas,
                    new SceneOverlay.TargetOverlay(new BlockPos(1, 2, 3), snowShape, progress));
            assertTrue(crack.vertexCount() > 0);
            AtlasSprite sprite = snowAtlas.spriteForCrack(stage);
            float[] vertices = crack.vertexData();
            for (int index = 0; index < crack.vertexCount(); index++) {
                float u = vertices[index * 12 + 6];
                float v = vertices[index * 12 + 7];
                assertTrue(u >= sprite.u0() - 1.0e-5f && u <= sprite.u1() + 1.0e-5f);
                assertTrue(v >= sprite.v0() - 1.0e-5f && v <= sprite.v1() + 1.0e-5f);
                assertEquals(1.0f, vertices[index * 12 + 10], 1.0e-6f);
                assertEquals(1.0f, vertices[index * 12 + 11], 1.0e-6f);
            }
        }
        assertEquals(1, TargetOverlayMeshBuilder.crackStage(0.2f));
        assertEquals(2, TargetOverlayMeshBuilder.crackStage(0.5f));
        assertEquals(3, TargetOverlayMeshBuilder.crackStage(0.9f));
        assertEquals(0, TargetOverlayMeshBuilder.crackStage(-1.0f));
        assertThrows(IllegalArgumentException.class, () -> snowAtlas.spriteForCrack(0));
    }

    private void overlayMeshProjectsSelectionAndParticleMeshesKeepDepth() {
        GameRegistry registry = new GameRegistry();
        Block stone = new Block(BlockSettings.builder().build());
        registry.register(Registries.BLOCK, ResourceLocation.of("test", "stone"), stone);
        ProceduralAtlas realAtlas = ProceduralAtlas.generate(registry.registry(Registries.BLOCK));
        BlockVisuals realVisuals = new BlockVisuals(
                registry.registry(Registries.BLOCK), realAtlas, ResourceLocation.of("test", "air"));
        BlockVisuals.VisualShape shape = realVisuals.shape(stone.defaultState());
        Camera camera = new Camera(new Vec3(8.5, 70.0, 8.5), 0.0f, 0.0f, 70.0f, 0.1f, 120.0f);
        SceneOverlay.TargetOverlay target = new SceneOverlay.TargetOverlay(
                new BlockPos(8, 69, 5), shape, 0.5f);
        OverlayMeshBuilder builder = new OverlayMeshBuilder();
        var viewProjection = camera.viewProjection(960.0f / 540.0f);
        builder.update(960, 540, viewProjection, target);
        assertTrue(builder.vertexCount() >= 12 * 2 * 4);
        assertEquals(0, builder.indexCount() % 6);
        float[] vertices = builder.vertexDataUnsafe();
        int stride = OverlayMeshBuilder.LAYOUT.floatsPerVertex();
        for (int index = 0; index < builder.vertexCount(); index++) {
            float z = vertices[index * stride + 2];
            assertTrue(z >= -1.0f && z <= 1.0f, "overlay depth must be NDC: " + z);
        }
        int selectionVertexCount = builder.vertexCount();
        builder.update(960, 540, viewProjection, null);
        assertEquals(0, builder.vertexCount());
        assertEquals(0, builder.indexCount());
        builder.update(0, 0, viewProjection, target);
        assertEquals(0, builder.vertexCount());
        builder.update(960, 540, viewProjection, target);
        assertEquals(selectionVertexCount, builder.vertexCount());

        ParticleSystem particles = new ParticleSystem(4L);
        particles.spawnTyped(new Vec3(8.5, 70.0, 7.0), new Vec3(0, 0, 0),
                1.0f, 0.2f, 0xFFAA33, 0.0f, 0.0f,
                ParticleSystem.ParticleType.DUST, null, false, 0.0f, 1.0f);
        particles.update(0.05f, null);
        ParticleMeshBuilder particleBuilder = new ParticleMeshBuilder();
        MeshData particleMesh = particleBuilder.build(camera, particles, realAtlas);
        assertTrue(particleMesh.vertexCount() == 4);
        assertEquals(VoxelMesher.LAYOUT, particleMesh.layout());

        ParticleSystem behind = new ParticleSystem(5L);
        behind.spawnTyped(new Vec3(8.5, 70.0, 20.0), Vec3.ZERO, 1.0f, 0.2f, 0xFFFFFF, 0, 0,
                ParticleSystem.ParticleType.DUST, null, false, 0.0f, 1.0f);
        behind.update(0.05f, null);
        assertEquals(4, particleBuilder.build(camera, behind, realAtlas).vertexCount(),
                "world-space particle batching includes points behind the camera");
    }
}
