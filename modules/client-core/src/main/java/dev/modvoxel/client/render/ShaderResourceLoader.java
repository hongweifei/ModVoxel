package dev.modvoxel.client.render;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 为 client-core、桌面和 Android 前端共享 UTF-8/binary 着色器资源加载器。后端资源目录可以使用 {@link #loadText(String)}、{@link #loadBytes(String)} 和 {@link #toHex(byte[])}，而无需重复类路径 I/O 或 SPIR-V 编码。
 */
public final class ShaderResourceLoader {

    public static final String GLES_TERRAIN_VERTEX = "shaders/gles/terrain.vert";
    public static final String GLES_TERRAIN_FRAGMENT = "shaders/gles/terrain.frag";
    public static final String GLES_HUD_VERTEX = "shaders/gles/hud.vert";
    public static final String GLES_HUD_FRAGMENT = "shaders/gles/hud.frag";
    public static final String GLES_OVERLAY_VERTEX = "shaders/gles/overlay.vert";
    public static final String GLES_OVERLAY_FRAGMENT = "shaders/gles/overlay.frag";
    public static final String GLES_TEXT_VERTEX = "shaders/gles/text.vert";
    public static final String GLES_TEXT_FRAGMENT = "shaders/gles/text.frag";

    private ShaderResourceLoader() {
    }

    /** 加载相对于 client-core 类加载器的 UTF-8 类路径资源。 */
    public static String loadText(String resource) {
        return new String(loadBytes(resource), StandardCharsets.UTF_8);
    }

    /** 加载原始类路径字节，当资源不存在时会快速失败。 */
    public static byte[] loadBytes(String resource) {
        ClassLoader loader = ShaderResourceLoader.class.getClassLoader();
        try (InputStream stream = loader.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new RenderException("Missing shader resource '" + resource + "'");
            }
            return stream.readAllBytes();
        } catch (IOException failure) {
            throw new RenderException("Failed to read shader resource '" + resource + "'", failure);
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

    /** 加载捆绑的 GLES 3.0 地形/HUD/overlay/text 着色器集。 */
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

    private static ShaderSource source(ShaderStage stage, String resource) {
        return new ShaderSource(stage, "main", loadText(resource));
    }
}
