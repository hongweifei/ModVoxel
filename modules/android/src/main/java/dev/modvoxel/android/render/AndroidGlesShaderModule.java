package dev.modvoxel.android.render;

import android.opengl.GLES20;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.pipeline.ShaderStage;

/** 已编译 GLES 着色器对象，具有精确的编译诊断。 */
public final class AndroidGlesShaderModule implements ShaderModule {

    private final ShaderStage stage;
    private final String entryPoint;
    private final int shaderId;
    private boolean closed;

    AndroidGlesShaderModule(ShaderSource source) {
        this.stage = source.stage();
        this.entryPoint = source.entryPoint();
        int type = switch (source.stage()) {
            case VERTEX -> GLES20.GL_VERTEX_SHADER;
            case FRAGMENT -> GLES20.GL_FRAGMENT_SHADER;
            case COMPUTE -> throw new RenderException(
                    "Compute shaders are not supported by the Android GLES 3.0 scene pipeline");
        };
        int shader = GLES20.glCreateShader(type);
        if (shader == 0) {
            throw new RenderException(
                    "OpenGL ES failed to create a " + source.stage() + " shader for '" + source.entryPoint()
                            + "': " + GlesObjects.glErrorName(GLES20.glGetError()));
        }
        GLES20.glShaderSource(shader, source.source());
        GLES20.glCompileShader(shader);
        int[] status = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);
        if (status[0] != GLES20.GL_TRUE) {
            String log = GLES20.glGetShaderInfoLog(shader);
            GLES20.glDeleteShader(shader);
            throw new RenderException(
                    "Failed to compile " + source.stage() + " shader '" + source.entryPoint() + "': "
                            + (log == null ? "" : log.trim()));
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
        GLES20.glDeleteShader(shaderId);
    }
}
