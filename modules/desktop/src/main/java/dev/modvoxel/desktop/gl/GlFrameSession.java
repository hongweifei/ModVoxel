package dev.modvoxel.desktop.gl;

import dev.modvoxel.client.render.ClientRenderDevice;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.desktop.render.Screenshot;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.RenderFrame;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.pipeline.BlendMode;
import dev.modvoxel.render.pipeline.CullMode;
import dev.modvoxel.render.pipeline.DepthMode;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.texture.Texture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.file.Path;

/** OpenGL 和 OpenGL ES 的即时模式抽奖会话。 */
final class GlFrameSession implements ClientRenderDevice.FrameSession {

    private final GlApi api;
    private final int width;
    private final int height;
    private GlPipeline opaquePipeline;
    private GlPipeline translucentPipeline;
    private GlPipeline hudPipeline;
    private GlPipeline textPipeline;
    private GlPipeline boundPipeline;
    private float fogRed = 0.62f;
    private float fogGreen = 0.78f;
    private float fogBlue = 0.92f;
    private float daylight = 1.0f;
    private float waterTime;
    private float waterOriginU;
    private float waterOriginV;
    private float waterTileU;
    private float waterTileV;
    private int waterFrames;
    private float underwater;
    private LiquidMaterialTable liquidMaterials = LiquidMaterialTable.empty();

    GlFrameSession(GlApi api, int width, int height) {
        this.api = api;
        this.width = width;
        this.height = height;
    }

    @Override
    public void clear(float red, float green, float blue) {
        boundPipeline = null;
        api.viewport(0, 0, width, height);
        api.enable(GL11.GL_DEPTH_TEST);
        api.depthMask(true);
        api.depthFunc(GL11.GL_LEQUAL);
        api.disable(GL11.GL_BLEND);
        api.disable(GL11.GL_CULL_FACE);
        api.clearColor(red, green, blue, 1.0f);
        api.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
    }

    @Override
    public void setEnvironment(EnvironmentState environment) {
        if (environment == null) {
            return;
        }
        EnvironmentState.Color fog = environment.fogColor();
        fogRed = fog.red();
        fogGreen = fog.green();
        fogBlue = fog.blue();
        daylight = environment.daylight();
    }

    @Override
    public void setUnderwater(UnderwaterState state) {
        if (state == null || !state.underwater()) {
            underwater = 0.0f;
            return;
        }
        underwater = Math.max(0.0f, Math.min(1.0f, state.strength()));
        fogRed = state.fogColor().red();
        fogGreen = state.fogColor().green();
        fogBlue = state.fogColor().blue();
    }

    @Override
    public void setLiquidMaterials(LiquidMaterialTable materials) {
        liquidMaterials = materials == null ? LiquidMaterialTable.empty() : materials;
    }

    @Override
    public void setWaterAnimation(
            float timeSeconds,
            float originU,
            float originV,
            float tileU,
            float tileV,
            int frameCount) {
        waterTime = timeSeconds;
        waterOriginU = originU;
        waterOriginV = originV;
        waterTileU = tileU;
        waterTileV = tileV;
        waterFrames = frameCount;
    }

    @Override
    public void beginTerrain(
            Mat4 viewProjection,
            float eyeX,
            float eyeY,
            float eyeZ,
            float fogStart,
            float fogEnd,
            RenderPipeline opaque,
            RenderPipeline translucent,
            Texture atlas) {
        this.opaquePipeline = requireGlPipeline(opaque);
        this.translucentPipeline = requireGlPipeline(translucent);
        if (!(atlas instanceof GlTexture texture)) {
            throw new RenderException("Atlas texture was not created by an OpenGL device");
        }
        opaquePipeline.setTerrainUniforms(
                viewProjection, eyeX, eyeY, eyeZ, fogStart, fogEnd, fogRed, fogGreen, fogBlue, daylight,
                waterTime, waterOriginU, waterOriginV, waterTileU, waterTileV, waterFrames, underwater);
        opaquePipeline.setLiquidMaterials(liquidMaterials);
        translucentPipeline.setTerrainUniforms(
                viewProjection, eyeX, eyeY, eyeZ, fogStart, fogEnd, fogRed, fogGreen, fogBlue, daylight,
                waterTime, waterOriginU, waterOriginV, waterTileU, waterTileV, waterFrames, underwater);
        translucentPipeline.setLiquidMaterials(liquidMaterials);
        api.activeTexture(GL13.GL_TEXTURE0);
        api.bindTexture(GL11.GL_TEXTURE_2D, texture.id());
    }

    @Override
    public void drawOpaque(MeshBuffer mesh) {
        draw(opaquePipeline, mesh);
    }

    @Override
    public void drawTranslucent(MeshBuffer mesh) {
        draw(translucentPipeline, mesh);
    }

    @Override
    public void drawWorldPass(
            MeshBuffer mesh,
            RenderPipeline pipeline,
            RenderPipeline translucentTerrain,
            Texture atlas,
            Mat4 viewProjection,
            float eyeX,
            float eyeY,
            float eyeZ,
            float fogStart,
            float fogEnd) {
        beginTerrain(viewProjection, eyeX, eyeY, eyeZ, fogStart, fogEnd,
                pipeline, translucentTerrain, atlas);
        drawOpaque(mesh);
    }

    @Override
    public void beginHud(RenderPipeline hud) {
        this.hudPipeline = requireGlPipeline(hud);
    }

    @Override
    public void drawHud(MeshBuffer hudMesh) {
        draw(hudPipeline, hudMesh);
    }

    @Override
    public void beginText(RenderPipeline pipeline, Texture fontAtlas) {
        this.textPipeline = requireGlPipeline(pipeline);
        if (!(fontAtlas instanceof GlTexture texture)) {
            throw new RenderException("Font atlas texture was not created by an OpenGL device");
        }
        api.activeTexture(GL13.GL_TEXTURE0);
        api.bindTexture(GL11.GL_TEXTURE_2D, texture.id());
    }

    @Override
    public void drawText(MeshBuffer textMesh) {
        draw(textPipeline, textMesh);
    }

    private void draw(GlPipeline pipeline, MeshBuffer mesh) {
        if (pipeline == null) {
            throw new IllegalStateException("No pipeline bound for draw call");
        }
        if (!(mesh instanceof GlMeshBuffer glMesh)) {
            throw new RenderException("Mesh buffer was not created by an OpenGL device");
        }
        if (mesh.indexCount() == 0) {
            return;
        }
        if (boundPipeline != pipeline) {
            api.useProgram(pipeline.program());
            applyState(pipeline.descriptor());
            boundPipeline = pipeline;
        }
        glMesh.bind(api);
        api.drawElements(topologyPrimitive(pipeline.descriptor()), mesh.indexCount(), GL11.GL_UNSIGNED_INT, 0L);
    }

    private void applyState(PipelineDescriptor descriptor) {
        switch (descriptor.cullMode()) {
            case NONE -> api.disable(GL11.GL_CULL_FACE);
            case BACK -> {
                api.enable(GL11.GL_CULL_FACE);
                api.cullFace(GL11.GL_BACK);
            }
            case FRONT -> {
                api.enable(GL11.GL_CULL_FACE);
                api.cullFace(GL11.GL_FRONT);
            }
        }
        switch (descriptor.depthMode()) {
            case DISABLED -> api.disable(GL11.GL_DEPTH_TEST);
            case LESS -> {
                api.enable(GL11.GL_DEPTH_TEST);
                api.depthFunc(GL11.GL_LESS);
            }
            case LESS_OR_EQUAL -> {
                api.enable(GL11.GL_DEPTH_TEST);
                api.depthFunc(GL11.GL_LEQUAL);
            }
            case EQUAL -> {
                api.enable(GL11.GL_DEPTH_TEST);
                api.depthFunc(GL11.GL_EQUAL);
            }
        }
        api.depthMask(descriptor.depthWrite());
        switch (descriptor.blendMode()) {
            case OPAQUE -> api.disable(GL11.GL_BLEND);
            case ALPHA -> {
                api.enable(GL11.GL_BLEND);
                api.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            }
            case ADDITIVE -> {
                api.enable(GL11.GL_BLEND);
                api.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            }
        }
    }

    private static int topologyPrimitive(PipelineDescriptor descriptor) {
        return switch (descriptor.topology()) {
            case TRIANGLES -> GL11.GL_TRIANGLES;
            case TRIANGLE_STRIP -> GL11.GL_TRIANGLE_STRIP;
            case LINES -> GL11.GL_LINES;
        };
    }

    private static GlPipeline requireGlPipeline(RenderPipeline pipeline) {
        if (pipeline instanceof GlPipeline glPipeline) {
            return glPipeline;
        }
        throw new RenderException("Pipeline was not created by an OpenGL device");
    }

    @Override
    public void captureScreenshot(Path file) {
        if (file == null || width <= 0 || height <= 0) {
            return;
        }
        int byteCount = Math.multiplyExact(width, height) * 4;
        ByteBuffer buffer = MemoryUtil.memAlloc(byteCount);
        try {
            api.pixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
            api.readBuffer(GL11.GL_BACK);
            api.readPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
            int error = api.getError();
            if (error != GL11.GL_NO_ERROR) {
                throw new RenderException(
                        "OpenGL error 0x" + Integer.toHexString(error) + " reading frame for screenshot");
            }
            byte[] pixels = new byte[byteCount];
            buffer.get(pixels);
            Screenshot.write(file, width, height, pixels, true, false);
        } finally {
            MemoryUtil.memFree(buffer);
        }
    }

}
