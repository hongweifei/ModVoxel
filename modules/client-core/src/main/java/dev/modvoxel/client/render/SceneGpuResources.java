package dev.modvoxel.client.render;

import dev.modvoxel.client.text.GlyphAtlas;
import dev.modvoxel.client.text.TextMeshBuilder;
import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.client.world.HudBuilder;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.world.VoxelMesher;
import dev.modvoxel.render.RenderCapabilities;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.pipeline.BlendMode;
import dev.modvoxel.render.pipeline.CullMode;
import dev.modvoxel.render.pipeline.DepthMode;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureAtlas;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import dev.modvoxel.render.texture.TextureFilter;
import dev.modvoxel.render.texture.TextureFormat;
import dev.modvoxel.render.texture.TextureWrap;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 拥有已上传的图集、管线、着色器模块和延迟上传的字体图集页面。 */
final class SceneGpuResources implements AutoCloseable {

    private final RenderDevice device;
    private final GlyphAtlas glyphAtlas;
    private final List<ShaderModule> shaderModules = new ArrayList<>();
    private TextureAtlas atlas;
    private Texture atlasTexture;
    private RenderPipeline terrainOpaque;
    private RenderPipeline terrainTranslucent;
    private RenderPipeline hudPipeline;
    private RenderPipeline overlayPipeline;
    private RenderPipeline textPipeline;
    private Texture[] fontTextures;
    private int[] fontDirtyScratch;
    private byte[] fontRegionScratch = new byte[0];

    SceneGpuResources(
            RenderDevice device,
            ProceduralAtlas atlas,
            SceneShaders shaders,
            TextRenderer textRenderer) {
        this.device = Objects.requireNonNull(device, "device");
        Objects.requireNonNull(atlas, "atlas");
        Objects.requireNonNull(shaders, "shaders");
        this.glyphAtlas = textRenderer == null ? null : textRenderer.atlas();
        Texture uploaded = null;
        TextureAtlas bound = null;
        try {
            uploaded = device.createTexture(atlas.textureDescriptor(), atlas.textureData());
            bound = atlas.bind(uploaded);
            ShaderModule terrainVertex = compile(shaders.terrainVertex());
            ShaderModule terrainFragment = compile(shaders.terrainFragment());
            ShaderModule hudVertex = compile(shaders.hudVertex());
            ShaderModule hudFragment = compile(shaders.hudFragment());
            if (shaders.hasTextShaders() && textRenderer != null) {
                ShaderModule textVertex = compile(shaders.textVertex());
                ShaderModule textFragment = compile(shaders.textFragment());
                PipelineDescriptor textDescriptor = new PipelineDescriptor(
                        "text",
                        TextMeshBuilder.LAYOUT,
                        PrimitiveTopology.TRIANGLES,
                        CullMode.NONE,
                        DepthMode.DISABLED,
                        false,
                        BlendMode.ALPHA);
                textPipeline = device.createPipeline(textDescriptor, List.of(textVertex, textFragment));
            }
            PipelineDescriptor opaqueDescriptor =
                    PipelineDescriptor.opaque("terrain-opaque", VoxelMesher.LAYOUT);
            PipelineDescriptor translucentDescriptor = SceneRenderer.translucentTerrainDescriptor();
            PipelineDescriptor hudDescriptor = new PipelineDescriptor(
                    "hud",
                    HudBuilder.LAYOUT,
                    PrimitiveTopology.TRIANGLES,
                    CullMode.NONE,
                    DepthMode.DISABLED,
                    false,
                    BlendMode.ALPHA);
            terrainOpaque = device.createPipeline(opaqueDescriptor, List.of(terrainVertex, terrainFragment));
            terrainTranslucent = device.createPipeline(
                    translucentDescriptor, List.of(terrainVertex, terrainFragment));
            hudPipeline = device.createPipeline(hudDescriptor, List.of(hudVertex, hudFragment));
            if (shaders.hasOverlayShaders()) {
                ShaderModule overlayVertex = compile(shaders.overlayVertex());
                ShaderModule overlayFragment = compile(shaders.overlayFragment());
                PipelineDescriptor overlayDescriptor = new PipelineDescriptor(
                        "overlay",
                        OverlayMeshBuilder.LAYOUT,
                        PrimitiveTopology.TRIANGLES,
                        CullMode.NONE,
                        DepthMode.LESS_OR_EQUAL,
                        false,
                        BlendMode.ALPHA);
                overlayPipeline = device.createPipeline(
                        overlayDescriptor, List.of(overlayVertex, overlayFragment));
            }
            RenderCapabilities capabilities = device.capabilities();
            int maxTextPages = glyphAtlas == null ? 0 : glyphAtlas.maxPages();
            this.fontTextures = new Texture[maxTextPages];
            this.fontDirtyScratch = new int[maxTextPages * 5];
            this.atlasTexture = uploaded;
            this.atlas = bound;
            // 保持功能读取，以便不支持的设备在分配缓冲区之前发生故障。
            if (capabilities.maxFramesInFlight() < 1) {
                throw new RenderException("Render device reports no frames in flight");
            }
        } catch (RuntimeException | Error failure) {
            if (bound != null) {
                closeSuppressing(bound, failure);
            } else if (uploaded != null) {
                closeSuppressing(uploaded, failure);
            }
            closePipelinesSuppressing(failure);
            for (ShaderModule module : shaderModules) {
                closeSuppressing(module, failure);
            }
            throw failure;
        }
    }

    private ShaderModule compile(dev.modvoxel.render.pipeline.ShaderSource source) {
        ShaderModule module = device.compileShader(source);
        shaderModules.add(module);
        return module;
    }

    TextureAtlas atlas() {
        return atlas;
    }

    Texture atlasTexture() {
        return atlasTexture;
    }

    RenderPipeline terrainOpaque() {
        return terrainOpaque;
    }

    RenderPipeline terrainTranslucent() {
        return terrainTranslucent;
    }

    RenderPipeline hudPipeline() {
        return hudPipeline;
    }

    RenderPipeline overlayPipeline() {
        return overlayPipeline;
    }

    RenderPipeline textPipeline() {
        return textPipeline;
    }

    Texture fontTexture(int page) {
        return page >= 0 && page < fontTextures.length ? fontTextures[page] : null;
    }

    int fontTextureCount() {
        return fontTextures.length;
    }

    void syncFontAtlas() {
        int pages = glyphAtlas.pageCount();
        for (int page = 0; page < pages && page < fontTextures.length; page++) {
            if (fontTextures[page] == null) {
                TextureDescriptor descriptor = new TextureDescriptor(
                        "font-atlas-" + page,
                        TextureFormat.R8,
                        TextureFilter.NEAREST,
                        TextureFilter.NEAREST,
                        TextureWrap.CLAMP_TO_EDGE,
                        false);
                int size = glyphAtlas.pageSize();
                TextureData data = TextureData.owned(
                        size, size, TextureFormat.R8, glyphAtlas.pagePixelsUnsafe(page));
                fontTextures[page] = device.createTexture(descriptor, data);
            }
        }
        int dirtyCount = glyphAtlas.consumeDirtyInto(fontDirtyScratch);
        for (int index = 0; index < dirtyCount; index++) {
            int offset = index * 5;
            int page = fontDirtyScratch[offset];
            int x = fontDirtyScratch[offset + 1];
            int y = fontDirtyScratch[offset + 2];
            int width = fontDirtyScratch[offset + 3];
            int height = fontDirtyScratch[offset + 4];
            if (page >= fontTextures.length || fontTextures[page] == null) {
                continue;
            }
            int bytes = width * height;
            if (fontRegionScratch.length < bytes) {
                fontRegionScratch = new byte[bytes];
            }
            glyphAtlas.copyRegionInto(page, x, y, width, height, fontRegionScratch);
            device.updateTextureRaw(
                    fontTextures[page], x, y, width, height, TextureFormat.R8,
                    fontRegionScratch, 0, bytes);
        }
    }

    @Override
    public void close() {
        RuntimeException failure = null;
        failure = closeResource(terrainOpaque, failure);
        failure = closeResource(terrainTranslucent, failure);
        failure = closeResource(hudPipeline, failure);
        failure = closeResource(overlayPipeline, failure);
        failure = closeResource(textPipeline, failure);
        failure = closeTextures(failure);
        for (ShaderModule module : shaderModules) {
            failure = closeResource(module, failure);
        }
        if (atlas != null) {
            failure = closeResource(atlas, failure);
        }
        if (failure != null) {
            throw failure;
        }
    }

    private void closePipelinesSuppressing(Throwable failure) {
        closeSuppressing(terrainOpaque, failure);
        closeSuppressing(terrainTranslucent, failure);
        closeSuppressing(hudPipeline, failure);
        closeSuppressing(overlayPipeline, failure);
        closeSuppressing(textPipeline, failure);
    }

    private RuntimeException closeTextures(RuntimeException failure) {
        if (fontTextures != null) {
            for (Texture texture : fontTextures) {
                if (texture != null) {
                    failure = closeResource(texture, failure);
                }
            }
        }
        return failure;
    }

    private static void closeSuppressing(AutoCloseable resource, Throwable failure) {
        if (resource == null) {
            return;
        }
        try {
            resource.close();
        } catch (Exception closeError) {
            failure.addSuppressed(closeError);
        }
    }

    private static RuntimeException closeResource(AutoCloseable resource, RuntimeException failure) {
        if (resource == null) {
            return failure;
        }
        try {
            resource.close();
        } catch (Exception error) {
            return accumulate(failure, error);
        }
        return failure;
    }

    private static RuntimeException accumulate(RuntimeException failure, Throwable error) {
        RuntimeException wrapped = error instanceof RuntimeException runtime
                ? runtime
                : new RenderException("Failed to close scene resource", error);
        if (failure == null) {
            return wrapped;
        }
        failure.addSuppressed(wrapped);
        return failure;
    }
}
