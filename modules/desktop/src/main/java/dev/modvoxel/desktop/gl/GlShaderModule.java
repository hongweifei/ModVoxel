package dev.modvoxel.desktop.gl;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/** 编译 OpenGL/GLES 着色器对象。 */
public final class GlShaderModule implements ShaderModule {

    private final GlApi api;
    private final ShaderStage stage;
    private final String entryPoint;
    private final int shaderId;
    private boolean closed;

    GlShaderModule(GlApi api, ShaderSource source) {
        this.api = api;
        this.stage = source.stage();
        this.entryPoint = source.entryPoint();
        int type = switch (source.stage()) {
            case VERTEX -> GL20.GL_VERTEX_SHADER;
            case FRAGMENT -> GL20.GL_FRAGMENT_SHADER;
            case COMPUTE -> throw new RenderException("Compute shaders are not supported by the desktop scene pipeline");
        };
        int shader = api.createShader(type);
        api.shaderSource(shader, source.source());
        api.compileShader(shader);
        if (api.getShaderi(shader, GL20.GL_COMPILE_STATUS) != GL11.GL_TRUE) {
            String log = api.getShaderInfoLog(shader);
            api.deleteShader(shader);
            throw new RenderException(
                    "Failed to compile " + source.stage() + " shader '" + source.entryPoint() + "': " + log);
        }
        this.shaderId = shader;
    }

    int shaderId() {
        return shaderId;
    }

    @Override
    public ShaderStage stage() {
        return stage;
    }

    @Override
    public String entryPoint() {
        return entryPoint;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        api.deleteShader(shaderId);
    }
}
