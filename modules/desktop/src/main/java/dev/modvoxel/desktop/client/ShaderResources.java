package dev.modvoxel.desktop.client;

import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.client.render.SceneShaders;
import dev.modvoxel.client.render.ShaderResourceLoader;
import dev.modvoxel.client.resource.ClientResources;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;

/**
 * 按桌面后端加载核心命名空间着色器资源。
 *
 * <p>OpenGL 与 OpenGL ES 着色器位于 {@code modvoxel:shaders/gl/*} 与
 * {@code modvoxel:shaders/gles/*}，Vulkan 着色器位于
 * {@code modvoxel:shaders/vulkan/*.spv}，统一通过 {@link ClientResources} 读取。缺失或损坏的
 * 资源立即以 {@link RenderException} 失败。</p>
 */
public final class ShaderResources {

    private static final String VULKAN_ENTRY_POINT = "main";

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

    /** 解析为桌面后端设置的完整地形、HUD、覆盖与文本着色器。 */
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
        return switch (kind) {
            case OPENGL -> new ShaderSource(stage, "main", loadText("modvoxel:shaders/gl/" + file));
            case OPENGL_ES -> new ShaderSource(stage, "main", loadText("modvoxel:shaders/gles/" + file));
            case VULKAN -> {
                byte[] spirv = loadBytes("modvoxel:shaders/vulkan/" + file + ".spv");
                yield new ShaderSource(stage, VULKAN_ENTRY_POINT, toHex(spirv));
            }
            default -> throw new RenderException("Unsupported backend kind " + kind);
        };
    }

    public static String loadText(String resourceId) {
        return ShaderResourceLoader.loadText(resourceId);
    }

    public static byte[] loadBytes(String resourceId) {
        try {
            return ClientResources.readBytes(resourceId);
        } catch (ResourceException failure) {
            throw new RenderException("Failed to load shader resource '" + resourceId + "'", failure);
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
