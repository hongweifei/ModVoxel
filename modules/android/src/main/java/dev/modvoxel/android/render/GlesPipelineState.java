package dev.modvoxel.android.render;

import android.opengl.GLES20;

import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;

/** 将后端-中性管线描述符状态应用于当前 GLES 上下文。 */
final class GlesPipelineState {

    private GlesPipelineState() {
    }

    static void apply(PipelineDescriptor descriptor) {
        switch (descriptor.cullMode()) {
            case NONE -> GLES20.glDisable(GLES20.GL_CULL_FACE);
            case BACK -> {
                GLES20.glEnable(GLES20.GL_CULL_FACE);
                GLES20.glCullFace(GLES20.GL_BACK);
            }
            case FRONT -> {
                GLES20.glEnable(GLES20.GL_CULL_FACE);
                GLES20.glCullFace(GLES20.GL_FRONT);
            }
        }
        switch (descriptor.depthMode()) {
            case DISABLED -> GLES20.glDisable(GLES20.GL_DEPTH_TEST);
            case LESS -> {
                GLES20.glEnable(GLES20.GL_DEPTH_TEST);
                GLES20.glDepthFunc(GLES20.GL_LESS);
            }
            case LESS_OR_EQUAL -> {
                GLES20.glEnable(GLES20.GL_DEPTH_TEST);
                GLES20.glDepthFunc(GLES20.GL_LEQUAL);
            }
            case EQUAL -> {
                GLES20.glEnable(GLES20.GL_DEPTH_TEST);
                GLES20.glDepthFunc(GLES20.GL_EQUAL);
            }
        }
        GLES20.glDepthMask(descriptor.depthWrite());
        switch (descriptor.blendMode()) {
            case OPAQUE -> GLES20.glDisable(GLES20.GL_BLEND);
            case ALPHA -> {
                GLES20.glEnable(GLES20.GL_BLEND);
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
            }
            case ADDITIVE -> {
                GLES20.glEnable(GLES20.GL_BLEND);
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE);
            }
        }
    }

    static int topologyPrimitive(PipelineDescriptor descriptor) {
        return switch (descriptor.topology()) {
            case TRIANGLES -> GLES20.GL_TRIANGLES;
            case TRIANGLE_STRIP -> GLES20.GL_TRIANGLE_STRIP;
            case LINES -> GLES20.GL_LINES;
        };
    }

    static AndroidGlesPipeline requirePipeline(RenderPipeline pipeline) {
        if (pipeline instanceof AndroidGlesPipeline glesPipeline) {
            return glesPipeline;
        }
        throw new RenderException("Pipeline was not created by the Android GLES device");
    }
}
