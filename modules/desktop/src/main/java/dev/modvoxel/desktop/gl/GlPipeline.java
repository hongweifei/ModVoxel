package dev.modvoxel.desktop.gl;

import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderStage;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.util.List;

/** 实现 {@link PipelineDescriptor} 的链接 GLSL 程序。 */
public final class GlPipeline implements RenderPipeline {

    private final GlApi api;
    private final PipelineDescriptor descriptor;
    private final int program;
    private final int viewProjectionLocation;
    private final int cameraPosLocation;
    private final int fogColorLocation;
    private final int fogStartLocation;
    private final int fogEndLocation;
    private final int daylightLocation;
    private final int atlasLocation;
    private final int timeLocation;
    private final int waterOriginULocation;
    private final int waterOriginVLocation;
    private final int waterTileULocation;
    private final int waterTileVLocation;
    private final int waterFramesLocation;
    private final int underwaterLocation;
    private final int liquidMaterialCountLocation;
    private final int liquidALocation;
    private final int liquidBLocation;
    private final int liquidCLocation;
    private LiquidMaterialTable uploadedLiquidMaterials;
    private boolean closed;

    GlPipeline(GlApi api, PipelineDescriptor descriptor, List<ShaderModule> shaders) {
        this.api = api;
        this.descriptor = descriptor;
        boolean hasVertex = false;
        boolean hasFragment = false;
        for (ShaderModule shader : shaders) {
            if (!(shader instanceof GlShaderModule glShader)) {
                throw new RenderException("Shader module was not created by an OpenGL device");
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
        int linkedProgram = api.createProgram();
        try {
            for (ShaderModule shader : shaders) {
                api.attachShader(linkedProgram, ((GlShaderModule) shader).shaderId());
            }
            api.linkProgram(linkedProgram);
            if (api.getProgrami(linkedProgram, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) {
                throw new RenderException(
                        "Failed to link pipeline '" + descriptor.name() + "': "
                                + api.getProgramInfoLog(linkedProgram));
            }
        } catch (RuntimeException failure) {
            api.deleteProgram(linkedProgram);
            throw failure;
        }
        this.program = linkedProgram;
        this.viewProjectionLocation = api.getUniformLocation(program, "uViewProjection");
        this.cameraPosLocation = api.getUniformLocation(program, "uCameraPos");
        this.fogColorLocation = api.getUniformLocation(program, "uFogColor");
        this.fogStartLocation = api.getUniformLocation(program, "uFogStart");
        this.fogEndLocation = api.getUniformLocation(program, "uFogEnd");
        this.daylightLocation = api.getUniformLocation(program, "uDaylight");
        this.atlasLocation = api.getUniformLocation(program, "uAtlas");
        this.timeLocation = api.getUniformLocation(program, "uTime");
        this.waterOriginULocation = api.getUniformLocation(program, "uWaterOriginU");
        this.waterOriginVLocation = api.getUniformLocation(program, "uWaterOriginV");
        this.waterTileULocation = api.getUniformLocation(program, "uWaterTileU");
        this.waterTileVLocation = api.getUniformLocation(program, "uWaterTileV");
        this.waterFramesLocation = api.getUniformLocation(program, "uWaterFrames");
        this.underwaterLocation = api.getUniformLocation(program, "uUnderwater");
        this.liquidMaterialCountLocation = api.getUniformLocation(program, "uLiquidMaterialCount");
        this.liquidALocation = api.getUniformLocation(program, "uLiquidA[0]");
        this.liquidBLocation = api.getUniformLocation(program, "uLiquidB[0]");
        this.liquidCLocation = api.getUniformLocation(program, "uLiquidC[0]");
    }

    int program() {
        return program;
    }

    void setTerrainUniforms(
            Mat4 viewProjection,
            float eyeX,
            float eyeY,
            float eyeZ,
            float fogStart,
            float fogEnd,
            float fogRed,
            float fogGreen,
            float fogBlue,
            float daylight,
            float waterTime,
            float waterOriginU,
            float waterOriginV,
            float waterTileU,
            float waterTileV,
            float waterFrames,
            float underwater) {
        requireOpen();
        api.useProgram(program);
        if (viewProjectionLocation >= 0) {
            api.uniformMatrix4fv(viewProjectionLocation, false, viewProjection.toColumnMajorUnsafe());
        }
        if (cameraPosLocation >= 0) {
            api.uniform3f(cameraPosLocation, eyeX, eyeY, eyeZ);
        }
        if (fogColorLocation >= 0) {
            api.uniform3f(fogColorLocation, fogRed, fogGreen, fogBlue);
        }
        if (fogStartLocation >= 0) {
            api.uniform1f(fogStartLocation, fogStart);
        }
        if (fogEndLocation >= 0) {
            api.uniform1f(fogEndLocation, fogEnd);
        }
        if (daylightLocation >= 0) {
            api.uniform1f(daylightLocation, daylight);
        }
        if (atlasLocation >= 0) {
            api.uniform1i(atlasLocation, 0);
        }
        if (timeLocation >= 0) {
            api.uniform1f(timeLocation, waterTime);
        }
        if (waterOriginULocation >= 0) {
            api.uniform1f(waterOriginULocation, waterOriginU);
        }
        if (waterOriginVLocation >= 0) {
            api.uniform1f(waterOriginVLocation, waterOriginV);
        }
        if (waterTileULocation >= 0) {
            api.uniform1f(waterTileULocation, waterTileU);
        }
        if (waterTileVLocation >= 0) {
            api.uniform1f(waterTileVLocation, waterTileV);
        }
        if (waterFramesLocation >= 0) {
            api.uniform1f(waterFramesLocation, waterFrames);
        }
        if (underwaterLocation >= 0) {
            api.uniform1f(underwaterLocation, underwater);
        }
    }

    void setLiquidMaterials(LiquidMaterialTable materials) {
        requireOpen();
        if (materials == uploadedLiquidMaterials) {
            return;
        }
        if (liquidMaterialCountLocation < 0 && liquidALocation < 0
                && liquidBLocation < 0 && liquidCLocation < 0) {
            uploadedLiquidMaterials = materials;
            return;
        }
        api.useProgram(program);
        if (liquidMaterialCountLocation >= 0) {
            api.uniform1f(liquidMaterialCountLocation, materials.size());
        }
        if (liquidALocation >= 0) {
            api.uniform4fv(liquidALocation, materials.uniformA());
        }
        if (liquidBLocation >= 0) {
            api.uniform4fv(liquidBLocation, materials.uniformB());
        }
        if (liquidCLocation >= 0) {
            api.uniform4fv(liquidCLocation, materials.uniformC());
        }
        uploadedLiquidMaterials = materials;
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
        api.deleteProgram(program);
    }
}
