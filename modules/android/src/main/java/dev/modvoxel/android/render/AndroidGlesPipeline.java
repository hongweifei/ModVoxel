package dev.modvoxel.android.render;

import android.opengl.GLES20;

import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderStage;

import java.util.List;

/** 实现 {@link PipelineDescriptor} 的链接 GLES 程序。 */
public final class AndroidGlesPipeline implements RenderPipeline {

    private final PipelineDescriptor descriptor;
    private final int program;
    private final GlesTerrainUniformCache terrainUniforms;
    private final int liquidMaterialCountLocation;
    private final int liquidALocation;
    private final int liquidBLocation;
    private final int liquidCLocation;
    private final int fontLocation;
    private LiquidMaterialTable uploadedLiquidMaterials;
    private boolean fontSamplerSet;
    private boolean closed;

    AndroidGlesPipeline(PipelineDescriptor descriptor, List<ShaderModule> shaders) {
        this.descriptor = descriptor;
        boolean hasVertex = false;
        boolean hasFragment = false;
        for (ShaderModule shader : shaders) {
            if (!(shader instanceof AndroidGlesShaderModule)) {
                throw new RenderException("Shader module was not created by the Android GLES device");
            }
            if (shader.stage() == ShaderStage.VERTEX) {
                hasVertex = true;
            } else if (shader.stage() == ShaderStage.FRAGMENT) {
                hasFragment = true;
            }
        }
        if (!hasVertex || !hasFragment) {
            throw new RenderException(
                    "Pipeline '" + descriptor.name() + "' requires one vertex and one fragment shader");
        }
        int linkedProgram = GLES20.glCreateProgram();
        if (linkedProgram == 0) {
            throw new RenderException(
                    "OpenGL ES failed to create program for pipeline '" + descriptor.name() + "': "
                            + GlesObjects.glErrorName(GLES20.glGetError()));
        }
        try {
            for (ShaderModule shader : shaders) {
                GLES20.glAttachShader(linkedProgram, ((AndroidGlesShaderModule) shader).shaderId());
            }
            GLES20.glLinkProgram(linkedProgram);
            int[] status = new int[1];
            GLES20.glGetProgramiv(linkedProgram, GLES20.GL_LINK_STATUS, status, 0);
            if (status[0] != GLES20.GL_TRUE) {
                String log = GLES20.glGetProgramInfoLog(linkedProgram);
                throw new RenderException(
                        "Failed to link pipeline '" + descriptor.name() + "': "
                                + (log == null ? "" : log.trim()));
            }
        } catch (RuntimeException failure) {
            GLES20.glDeleteProgram(linkedProgram);
            throw failure;
        }
        this.program = linkedProgram;
        this.terrainUniforms = new GlesTerrainUniformCache(program);
        this.liquidMaterialCountLocation = GLES20.glGetUniformLocation(program, "uLiquidMaterialCount");
        this.liquidALocation = GLES20.glGetUniformLocation(program, "uLiquidA[0]");
        this.liquidBLocation = GLES20.glGetUniformLocation(program, "uLiquidB[0]");
        this.liquidCLocation = GLES20.glGetUniformLocation(program, "uLiquidC[0]");
        this.fontLocation = GLES20.glGetUniformLocation(program, "uFont");
    }

    int program() {
        return program;
    }

    void use() {
        requireOpen();
        GLES20.glUseProgram(program);
    }

    void setTerrainUniforms(
            float[] viewProjectionColumnMajor,
            float eyeX,
            float eyeY,
            float eyeZ,
            float fogStart,
            float fogEnd,
            float fogRed,
            float fogGreen,
            float fogBlue,
            float daylight,
            float timeSeconds,
            float originU,
            float originV,
            float tileU,
            float tileV,
            int frames,
            float underwater) {
        requireOpen();
        terrainUniforms.apply(
                viewProjectionColumnMajor, eyeX, eyeY, eyeZ, fogStart, fogEnd,
                fogRed, fogGreen, fogBlue, daylight, timeSeconds,
                originU, originV, tileU, tileV, frames, underwater);
    }

    void setLiquidMaterials(LiquidMaterialTable materials) {
        requireOpen();
        if (liquidMaterialCountLocation < 0 && liquidALocation < 0
                && liquidBLocation < 0 && liquidCLocation < 0) {
            return;
        }
        if (materials == uploadedLiquidMaterials) {
            return;
        }
        uploadedLiquidMaterials = materials;
        if (liquidMaterialCountLocation >= 0) {
            GLES20.glUniform1f(liquidMaterialCountLocation, materials.size());
        }
        if (liquidALocation >= 0) {
            GLES20.glUniform4fv(liquidALocation, LiquidMaterialTable.MAX_MATERIALS,
                    materials.uniformA(), 0);
        }
        if (liquidBLocation >= 0) {
            GLES20.glUniform4fv(liquidBLocation, LiquidMaterialTable.MAX_MATERIALS,
                    materials.uniformB(), 0);
        }
        if (liquidCLocation >= 0) {
            GLES20.glUniform4fv(liquidCLocation, LiquidMaterialTable.MAX_MATERIALS,
                    materials.uniformC(), 0);
        }
    }

    void setFontSampler() {
        requireOpen();
        if (fontSamplerSet || fontLocation < 0) {
            return;
        }
        GLES20.glUniform1i(fontLocation, 0);
        fontSamplerSet = true;
    }

    private void requireOpen() {
        if (closed) {
            throw new IllegalStateException("Pipeline is closed");
        }
    }

    @Override
    public PipelineDescriptor descriptor() {
        return descriptor;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        GLES20.glDeleteProgram(program);
    }
}
