package dev.modvoxel.android.render;

import android.opengl.GLES20;

import dev.modvoxel.client.render.ClientRenderDevice;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.texture.Texture;

import java.nio.file.Path;

/** 共享 {@code SceneRenderer} 命令流的立即模式 GLES 3.0 绘制会话。 */
final class AndroidGlesFrameSession implements ClientRenderDevice.FrameSession {

    private static final float DEFAULT_FOG_RED = 0.62f;
    private static final float DEFAULT_FOG_GREEN = 0.78f;
    private static final float DEFAULT_FOG_BLUE = 0.92f;

    private int width;
    private int height;
    private AndroidGlesPipeline opaquePipeline;
    private AndroidGlesPipeline translucentPipeline;
    private AndroidGlesPipeline hudPipeline;
    private AndroidGlesPipeline textPipeline;
    private float fogRed = DEFAULT_FOG_RED;
    private float fogGreen = DEFAULT_FOG_GREEN;
    private float fogBlue = DEFAULT_FOG_BLUE;
    private float daylight = 1.0f;
    private float waterTimeSeconds = 0.0f;
    private float waterOriginU = 0.0f;
    private float waterOriginV = 0.0f;
    private float waterTileU = 0.0f;
    private float waterTileV = 0.0f;
    private int waterFrames = 0;
    private float underwater = 0.0f;
    private LiquidMaterialTable liquidMaterials = LiquidMaterialTable.empty();
    private AndroidGlesPipeline boundPipeline;
    private int currentProgram = -1;

    AndroidGlesFrameSession() {
        reset(0, 0);
    }

    void reset(int newWidth, int newHeight) {
        this.width = newWidth;
        this.height = newHeight;
        this.opaquePipeline = null;
        this.translucentPipeline = null;
        this.hudPipeline = null;
        this.textPipeline = null;
        this.fogRed = DEFAULT_FOG_RED;
        this.fogGreen = DEFAULT_FOG_GREEN;
        this.fogBlue = DEFAULT_FOG_BLUE;
        this.daylight = 1.0f;
        this.waterTimeSeconds = 0.0f;
        this.waterOriginU = 0.0f;
        this.waterOriginV = 0.0f;
        this.waterTileU = 0.0f;
        this.waterTileV = 0.0f;
        this.waterFrames = 0;
        this.underwater = 0.0f;
        this.liquidMaterials = LiquidMaterialTable.empty();
        this.boundPipeline = null;
        this.currentProgram = -1;
    }

    @Override
    public void clear(float red, float green, float blue) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        GLES20.glViewport(0, 0, width, height);
        boundPipeline = null;
        currentProgram = -1;
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthMask(true);
        GLES20.glDepthFunc(GLES20.GL_LEQUAL);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glDisable(GLES20.GL_CULL_FACE);
        GLES20.glClearColor(red, green, blue, 1.0f);
        GLES20.glClearDepthf(1.0f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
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
        waterTimeSeconds = timeSeconds;
        waterOriginU = originU;
        waterOriginV = originV;
        waterTileU = tileU;
        waterTileV = tileV;
        waterFrames = Math.max(0, frameCount);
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
        this.opaquePipeline = GlesPipelineState.requirePipeline(opaque);
        this.translucentPipeline = GlesPipelineState.requirePipeline(translucent);
        if (!(atlas instanceof AndroidGlesTexture texture)) {
            throw new RenderException("Atlas texture was not created by the Android GLES device");
        }
        float[] viewProjectionColumnMajor = viewProjection.toColumnMajorUnsafe();
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture.id());
        opaquePipeline.use();
        opaquePipeline.setTerrainUniforms(
                viewProjectionColumnMajor, eyeX, eyeY, eyeZ, fogStart, fogEnd,
                fogRed, fogGreen, fogBlue, daylight,
                waterTimeSeconds, waterOriginU, waterOriginV, waterTileU, waterTileV,
                waterFrames, underwater);
        opaquePipeline.setLiquidMaterials(liquidMaterials);
        currentProgram = opaquePipeline.program();
        translucentPipeline.use();
        translucentPipeline.setTerrainUniforms(
                viewProjectionColumnMajor, eyeX, eyeY, eyeZ, fogStart, fogEnd,
                fogRed, fogGreen, fogBlue, daylight,
                waterTimeSeconds, waterOriginU, waterOriginV, waterTileU, waterTileV,
                waterFrames, underwater);
        translucentPipeline.setLiquidMaterials(liquidMaterials);
        currentProgram = translucentPipeline.program();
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
        this.hudPipeline = GlesPipelineState.requirePipeline(hud);
    }

    @Override
    public void drawHud(MeshBuffer hudMesh) {
        draw(hudPipeline, hudMesh);
    }

    @Override
    public void beginText(RenderPipeline pipeline, Texture fontAtlas) {
        this.textPipeline = GlesPipelineState.requirePipeline(pipeline);
        if (!(fontAtlas instanceof AndroidGlesTexture texture)) {
            throw new RenderException("Font atlas texture was not created by the Android GLES device");
        }
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture.id());
        textPipeline.use();
        currentProgram = textPipeline.program();
        textPipeline.setFontSampler();
    }

    @Override
    public void drawText(MeshBuffer textMesh) {
        draw(textPipeline, textMesh);
    }

    private void draw(AndroidGlesPipeline pipeline, MeshBuffer mesh) {
        if (pipeline == null) {
            throw new IllegalStateException("No pipeline bound for draw call");
        }
        if (!(mesh instanceof AndroidGlesMeshBuffer glMesh)) {
            throw new RenderException("Mesh buffer was not created by the Android GLES device");
        }
        if (mesh.indexCount() == 0) {
            return;
        }
        if (currentProgram != pipeline.program()) {
            GLES20.glUseProgram(pipeline.program());
            currentProgram = pipeline.program();
        }
        if (boundPipeline != pipeline) {
            GlesPipelineState.apply(pipeline.descriptor());
            boundPipeline = pipeline;
        }
        glMesh.bind();
        GLES20.glDrawElements(
                GlesPipelineState.topologyPrimitive(pipeline.descriptor()),
                mesh.indexCount(),
                GLES20.GL_UNSIGNED_INT,
                0);
    }

    @Override
    public void captureScreenshot(Path file) {
        if (file == null) {
            return;
        }
        GlScreenshotWriter.capture(width, height, file);
    }
}
