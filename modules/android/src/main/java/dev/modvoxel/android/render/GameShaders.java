package dev.modvoxel.android.render;

import android.content.res.AssetManager;

import dev.modvoxel.client.render.SceneShaders;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** 加载从 {@code client-core} 复制的共享 GLES 3.0 GLSL ES 300 着色器资源。 */
public final class GameShaders {

    private static final String ROOT = "shaders/gles/";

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

    private static String read(AssetManager assets, String resource) {
        String name = resource.startsWith(ROOT) ? resource.substring(ROOT.length()) : resource;
        try (InputStream stream = assets.open(ROOT + name)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new RenderException("Missing or unreadable shader asset '" + ROOT + name + "'", failure);
        }
    }
}
