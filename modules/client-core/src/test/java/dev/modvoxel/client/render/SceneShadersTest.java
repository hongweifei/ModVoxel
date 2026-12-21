package dev.modvoxel.client.render;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SceneShadersTest {

    @Test
    void bundledShadersLoadWithValidStagesAndRejectInvalidResources() {
        bundledGlesShadersAreValidClasspathResources();
        sceneShadersRejectWrongStagesAndMissingResources();
    }

    private void bundledGlesShadersAreValidClasspathResources() {
        SceneShaders shaders = SceneShaders.glesFromClasspath();
        assertEquals(ShaderStage.VERTEX, shaders.terrainVertex().stage());
        assertEquals(ShaderStage.FRAGMENT, shaders.terrainFragment().stage());
        assertEquals(ShaderStage.VERTEX, shaders.hudVertex().stage());
        assertEquals(ShaderStage.FRAGMENT, shaders.hudFragment().stage());
        for (ShaderSource source : new ShaderSource[] {
                shaders.terrainVertex(), shaders.terrainFragment(),
                shaders.hudVertex(), shaders.hudFragment()
        }) {
            assertEquals("main", source.entryPoint());
            assertTrue(source.source().startsWith("#version 300 es\n"), "GLES shader header");
        }
        assertTrue(shaders.hasOverlayShaders());
        assertTrue(shaders.hasTextShaders());
        assertEquals(ShaderStage.VERTEX, shaders.overlayVertex().stage());
        assertEquals(ShaderStage.FRAGMENT, shaders.overlayFragment().stage());
        assertTrue(shaders.overlayVertex().source().startsWith("#version 300 es\n"));
        assertTrue(shaders.overlayFragment().source().startsWith("#version 300 es\n"));
        assertTrue(shaders.overlayVertex().source().contains("aColor"));
        assertTrue(shaders.textVertex().source().contains("aUv"));
        assertTrue(shaders.textFragment().source().contains("uFont"));
        assertTrue(shaders.terrainVertex().source().contains("uViewProjection"));
        assertTrue(shaders.terrainFragment().source().contains("sampler2D uAtlas"));
        assertTrue(SceneShaders.loadText(SceneShaders.GLES_HUD_FRAGMENT).contains("fragColor"));
        assertTrue(SceneShaders.loadText(SceneShaders.GLES_OVERLAY_FRAGMENT).contains("fragColor"));
        assertThrows(RenderException.class, () -> SceneShaders.loadText("modvoxel:shaders/gles/missing.vert"));
    }

    private void sceneShadersRejectWrongStagesAndMissingResources() {
        ShaderSource vertex = new ShaderSource(ShaderStage.VERTEX, "main", "#version 300 es\n");
        ShaderSource fragment = new ShaderSource(ShaderStage.FRAGMENT, "main", "#version 300 es\n");
        SceneShaders valid = new SceneShaders(vertex, fragment, vertex, fragment);
        assertEquals(vertex, valid.terrainVertex());
        assertTrue(!valid.hasOverlayShaders());
        SceneShaders withOverlay = new SceneShaders(vertex, fragment, vertex, fragment, vertex, fragment);
        assertTrue(withOverlay.hasOverlayShaders());
        assertFalse(withOverlay.hasTextShaders());
        SceneShaders withText = new SceneShaders(vertex, fragment, vertex, fragment, null, null, vertex, fragment);
        assertTrue(withText.hasTextShaders());
        assertThrows(IllegalArgumentException.class,
                () -> new SceneShaders(vertex, fragment, vertex, fragment, null, null, vertex, null));
        assertThrows(IllegalArgumentException.class,
                () -> new SceneShaders(vertex, fragment, vertex, fragment, vertex, null));
        assertThrows(IllegalArgumentException.class,
                () -> new SceneShaders(vertex, fragment, vertex, fragment, fragment, vertex));

        assertThrows(IllegalArgumentException.class,
                () -> new SceneShaders(fragment, fragment, vertex, fragment));
        assertThrows(IllegalArgumentException.class,
                () -> new SceneShaders(vertex, vertex, vertex, fragment));
        assertThrows(NullPointerException.class,
                () -> new SceneShaders(null, fragment, vertex, fragment));
        assertThrows(RenderException.class, () -> SceneShaders.loadText("modvoxel:shaders/gles/does-not-exist"));
    }
}
