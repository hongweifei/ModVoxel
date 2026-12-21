package dev.modvoxel.client.render;

import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.client.resource.ClientResources;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;

/**
 * 为 client-core、桌面和 Android 前端共享 UTF-8 与二进制着色器资源加载器。
 *
 * <p>着色器资源使用核心命名空间 {@code modvoxel}，例如
 * {@code modvoxel:shaders/gles/terrain.vert}；资源在 {@code client-core} 的
 * {@code src/main/resources/modvoxel/shaders/gles/} 中维护，并统一经
 * {@link ClientResources} 读取。缺失或损坏资源立即以 {@link RenderException} 失败。</p>
 */
public final class ShaderResourceLoader {

    public static final String GLES_TERRAIN_VERTEX = "modvoxel:shaders/gles/terrain.vert";
    public static final String GLES_TERRAIN_FRAGMENT = "modvoxel:shaders/gles/terrain.frag";
    public static final String GLES_HUD_VERTEX = "modvoxel:shaders/gles/hud.vert";
    public static final String GLES_HUD_FRAGMENT = "modvoxel:shaders/gles/hud.frag";
    public static final String GLES_OVERLAY_VERTEX = "modvoxel:shaders/gles/overlay.vert";
    public static final String GLES_OVERLAY_FRAGMENT = "modvoxel:shaders/gles/overlay.frag";
    public static final String GLES_TEXT_VERTEX = "modvoxel:shaders/gles/text.vert";
    public static final String GLES_TEXT_FRAGMENT = "modvoxel:shaders/gles/text.frag";

    private ShaderResourceLoader() {
    }

    /** 通过核心资源管理器加载严格 UTF-8 着色器文本，缺失、I/O 失败或非法 UTF-8 时快速失败。 */
    public static String loadText(String resourceId) {
        try {
            return ClientResources.readUtf8(resourceId);
        } catch (ResourceException failure) {
            throw new RenderException("Failed to load shader resource '" + resourceId + "'", failure);
        }
    }

    /** 通过核心资源管理器加载原始着色器字节，资源缺失或损坏时快速失败。 */
    public static byte[] loadBytes(String resourceId) {
        try {
            return ClientResources.readBytes(resourceId);
        } catch (ResourceException failure) {
            throw new RenderException("Failed to load shader resource '" + resourceId + "'", failure);
        }
    }

    /** 十六进制 SPIR-V 编码由 {@link ShaderSource#source()} 理解为 Vulkan。 */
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

    /** 加载捆绑的 GLES 3.0 地形、HUD、覆盖与文本着色器集。 */
    public static SceneShaders glesSceneShaders() {
        return new SceneShaders(
                source(ShaderStage.VERTEX, GLES_TERRAIN_VERTEX),
                source(ShaderStage.FRAGMENT, GLES_TERRAIN_FRAGMENT),
                source(ShaderStage.VERTEX, GLES_HUD_VERTEX),
                source(ShaderStage.FRAGMENT, GLES_HUD_FRAGMENT),
                source(ShaderStage.VERTEX, GLES_OVERLAY_VERTEX),
                source(ShaderStage.FRAGMENT, GLES_OVERLAY_FRAGMENT),
                source(ShaderStage.VERTEX, GLES_TEXT_VERTEX),
                source(ShaderStage.FRAGMENT, GLES_TEXT_FRAGMENT));
    }

    private static ShaderSource source(ShaderStage stage, String resourceId) {
        return new ShaderSource(stage, "main", loadText(resourceId));
    }
}
