package dev.modvoxel.desktop;

import dev.modvoxel.desktop.client.ShaderResources;
import dev.modvoxel.render.BackendKind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShaderResourcesTest {

    private static final int SPIRV_MAGIC = 0x07230203;

    @Test
    void shaderResourcesSatisfyGlGlesVulkanAndBackendContracts() {
        glAndGlesSourcesHaveExpectedVersionHeaders();
        vulkanSpirvResourcesHaveValidHeaderMagicAndLength();
        shaderSourcesResolveForEveryBackend();
    }

    private void glAndGlesSourcesHaveExpectedVersionHeaders() {
        String[] files = {"terrain.vert", "terrain.frag", "hud.vert", "hud.frag",
                "overlay.vert", "overlay.frag", "text.vert", "text.frag"};
        for (String file : files) {
            String gl = ShaderResources.loadText("modvoxel:shaders/gl/" + file);
            assertTrue(gl.startsWith("#version 330 core\n"), "GL shader " + file + " header");
            String gles = ShaderResources.loadText("modvoxel:shaders/gles/" + file);
            assertTrue(gles.startsWith("#version 300 es\n"), "GLES shader " + file + " header");
        }
        String terrainVertex = ShaderResources.loadText("modvoxel:shaders/gl/terrain.vert");
        assertTrue(terrainVertex.contains("layout(location = 0) in vec3 aPosition"));
        assertTrue(terrainVertex.contains("uViewProjection"));
        String terrainFragment = ShaderResources.loadText("modvoxel:shaders/gl/terrain.frag");
        assertTrue(terrainFragment.contains("sampler2D uAtlas"));
        assertTrue(terrainFragment.contains("uFogColor"));
        assertTrue(ShaderResources.loadText("modvoxel:shaders/gl/overlay.vert").contains("aColor"));
        assertTrue(ShaderResources.loadText("modvoxel:shaders/gles/overlay.vert").contains("aPosition"));
    }

    private void vulkanSpirvResourcesHaveValidHeaderMagicAndLength() {
        String[] files = {
                "modvoxel:shaders/vulkan/terrain.vert.spv",
                "modvoxel:shaders/vulkan/terrain.frag.spv",
                "modvoxel:shaders/vulkan/hud.vert.spv",
                "modvoxel:shaders/vulkan/hud.frag.spv",
                "modvoxel:shaders/vulkan/overlay.vert.spv",
                "modvoxel:shaders/vulkan/overlay.frag.spv",
                "modvoxel:shaders/vulkan/text.vert.spv",
                "modvoxel:shaders/vulkan/text.frag.spv"
        };
        for (String file : files) {
            byte[] bytes = ShaderResources.loadBytes(file);
            assertTrue(bytes.length > 20, file + " too short");
            assertEquals(0, bytes.length % 4, file + " must be 32-bit word aligned");
            int magic = (bytes[0] & 0xFF) | ((bytes[1] & 0xFF) << 8)
                    | ((bytes[2] & 0xFF) << 16) | ((bytes[3] & 0xFF) << 24);
            assertEquals(SPIRV_MAGIC, magic, file + " SPIR-V magic");
        }
    }

    private void shaderSourcesResolveForEveryBackend() {
        for (BackendKind kind : BackendKind.values()) {
            String vertex = ShaderResources.terrainVertex(kind).source();
            String fragment = ShaderResources.terrainFragment(kind).source();
            String hudVertex = ShaderResources.hudVertex(kind).source();
            String hudFragment = ShaderResources.hudFragment(kind).source();
            String overlayVertex = ShaderResources.overlayVertex(kind).source();
            String overlayFragment = ShaderResources.overlayFragment(kind).source();
            String textVertex = ShaderResources.textVertex(kind).source();
            String textFragment = ShaderResources.textFragment(kind).source();
            assertTrue(!vertex.isBlank() && !fragment.isBlank() && !hudVertex.isBlank() && !hudFragment.isBlank());
            assertTrue(!overlayVertex.isBlank() && !overlayFragment.isBlank());
            assertTrue(!textVertex.isBlank() && !textFragment.isBlank());
            assertTrue(ShaderResources.sceneShaders(kind).hasOverlayShaders());
            assertTrue(ShaderResources.sceneShaders(kind).hasTextShaders());
            if (kind != BackendKind.VULKAN) {
                assertTrue(overlayVertex.startsWith("#version"), "GLSL overlay source must have #version header");
            } else {
                assertTrue(overlayVertex.matches("[0-9a-f]+"), "Vulkan overlay source must be hex SPIR-V");
            }
            if (kind == BackendKind.VULKAN) {
                assertTrue(vertex.matches("[0-9a-f]+"), "Vulkan source must be hex SPIR-V");
                assertEquals("main", ShaderResources.terrainVertex(kind).entryPoint());
            } else {
                assertTrue(vertex.startsWith("#version"), "GLSL source must have #version header");
            }
        }
    }
}
