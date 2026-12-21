package dev.modvoxel.android.render;

import android.content.res.AssetManager;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.render.SceneShaders;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * 从 Android 资源目录加载共享的 GLES 3.0 GLSL ES 300 着色器。
 *
 * <p>构建任务将 {@code client-core} 的核心资源
 * {@code modvoxel:shaders/gles/*} 复制到 APK 的
 * {@code assets/modvoxel/shaders/gles/}；这里按完整的资源标识解析并加载，
 * 缺失或不可读时立即以 {@link RenderException} 失败。</p>
 */
public final class GameShaders {

    private static final String ASSET_ROOT = "modvoxel/";

    private GameShaders() {
    }

    public static SceneShaders load(AssetManager assets) {
        return new SceneShaders(
                new ShaderSource(ShaderStage.VERTEX, "main", read(assets, SceneShaders.GLES_TERRAIN_VERTEX)),
                new ShaderSource(ShaderStage.FRAGMENT, "main", read(assets, SceneShaders.GLES_TERRAIN_FRAGMENT)),
                new ShaderSource(ShaderStage.VERTEX, "main", read(assets, SceneShaders.GLES_HUD_VERTEX)),
                new ShaderSource(ShaderStage.FRAGMENT, "main", read(assets, SceneShaders.GLES_HUD_FRAGMENT)),
                new ShaderSource(ShaderStage.VERTEX, "main", read(assets, SceneShaders.GLES_OVERLAY_VERTEX)),
                new ShaderSource(ShaderStage.FRAGMENT, "main", read(assets, SceneShaders.GLES_OVERLAY_FRAGMENT)),
                new ShaderSource(ShaderStage.VERTEX, "main", read(assets, SceneShaders.GLES_TEXT_VERTEX)),
                new ShaderSource(ShaderStage.FRAGMENT, "main", read(assets, SceneShaders.GLES_TEXT_FRAGMENT)));
    }

    private static String read(AssetManager assets, String resourceId) {
        ResourceLocation location;
        try {
            location = ResourceLocation.parse(resourceId);
        } catch (IllegalArgumentException invalid) {
            throw new RenderException("Invalid shader resource id '" + resourceId + "'", invalid);
        }
        if (!ResourceLocation.DEFAULT_NAMESPACE.equals(location.namespace())) {
            throw new RenderException(
                    "Unsupported shader resource namespace '" + location.namespace()
                            + "' in '" + resourceId + "'; expected modvoxel");
        }
        String name = ASSET_ROOT + location.path();
        byte[] bytes;
        try (InputStream stream = assets.open(name)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            bytes = output.toByteArray();
        } catch (IOException failure) {
            throw new RenderException("Missing or unreadable shader asset '" + name + "'", failure);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException failure) {
            throw new RenderException("Shader asset '" + name + "' is not valid UTF-8", failure);
        }
    }
}
