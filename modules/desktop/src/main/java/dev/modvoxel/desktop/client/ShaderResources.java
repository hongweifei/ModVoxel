package dev.modvoxel.desktop.client;

import dev.modvoxel.client.render.SceneShaders;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** 为每个后端加载着色器资源；Vulkan 着色器以十六进制形式预编译 SPIR-V。 */
public final class ShaderResources {

    private static final String[] VULKAN_ENTRY_POINTS = {"main"};

    private ShaderResources() {
    }

    public static ShaderSource terrainVertex(BackendKind kind) {
        return source(kind, ShaderStage.VERTEX, "terrain.vert");
    }

    public static ShaderSource terrainFragment(BackendKind kind) {
        return source(kind, ShaderStage.FRAGMENT, "terrain.frag");
    }

    public static ShaderSource hudVertex(BackendKind kind) {
        return source(kind, ShaderStage.VERTEX, "hud.vert");
    }

    public static ShaderSource hudFragment(BackendKind kind) {
        return source(kind, ShaderStage.FRAGMENT, "hud.frag");
    }

    public static ShaderSource overlayVertex(BackendKind kind) {
        return source(kind, ShaderStage.VERTEX, "overlay.vert");
    }

    public static ShaderSource overlayFragment(BackendKind kind) {
        return source(kind, ShaderStage.FRAGMENT, "overlay.frag");
    }

    public static ShaderSource textVertex(BackendKind kind) {
        return source(kind, ShaderStage.VERTEX, "text.vert");
    }

    public static ShaderSource textFragment(BackendKind kind) {
        return source(kind, ShaderStage.FRAGMENT, "text.frag");
    }

    /** 解析为桌面后端设置的完整地形/HUD/覆盖着色器。 */
    public static SceneShaders sceneShaders(BackendKind kind) {
        if (kind == BackendKind.OPENGL_ES) {
            return SceneShaders.glesFromClasspath();
        }
        return new SceneShaders(
                terrainVertex(kind),
                terrainFragment(kind),
                hudVertex(kind),
                hudFragment(kind),
                overlayVertex(kind),
                overlayFragment(kind),
                textVertex(kind),
                textFragment(kind));
    }

    private static ShaderSource source(BackendKind kind, ShaderStage stage, String file) {
        switch (kind) {
            case OPENGL -> {
                return new ShaderSource(stage, "main", loadText("shaders/gl/" + file));
            }
            case OPENGL_ES -> {
                return new ShaderSource(stage, "main", loadText("shaders/gles/" + file));
            }
            case VULKAN -> {
                byte[] spirv = loadBytes("shaders/vulkan/" + file + ".spv");
                return new ShaderSource(stage, VULKAN_ENTRY_POINTS[0], toHex(spirv));
            }
            default -> throw new RenderException("Unsupported backend kind " + kind);
        }
    }

    public static String loadText(String resource) {
        return new String(loadBytes(resource), StandardCharsets.UTF_8);
    }

    public static byte[] loadBytes(String resource) {
        try (InputStream stream = ShaderResources.class.getClassLoader().getResourceAsStream(resource)) {
            if (stream == null) {
                throw new RenderException("Missing shader resource '" + resource + "'");
            }
            return stream.readAllBytes();
        } catch (IOException failure) {
            throw new RenderException("Failed to read shader resource '" + resource + "'", failure);
        }
    }

    public static String toHex(byte[] bytes) {
        char[] digits = "0123456789abcdef".toCharArray();
        char[] out = new char[bytes.length * 2];
        for (int index = 0; index < bytes.length; index++) {
            int value = bytes[index] & 0xFF;
            out[index * 2] = digits[value >>> 4];
            out[index * 2 + 1] = digits[value & 0x0F];
        }
        return new String(out);
    }
}
