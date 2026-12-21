package dev.modvoxel.render.pipeline;

import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.mesh.VertexLayout;

import java.util.Objects;

/**
 * 不可变图形管线状态。着色器模块单独提供给 {@code RenderDevice.createPipeline}。
 */
public record PipelineDescriptor(
        String name,
        VertexLayout vertexLayout,
        PrimitiveTopology topology,
        CullMode cullMode,
        DepthMode depthMode,
        boolean depthWrite,
        BlendMode blendMode) {

    public PipelineDescriptor {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(vertexLayout, "vertexLayout");
        Objects.requireNonNull(topology, "topology");
        Objects.requireNonNull(cullMode, "cullMode");
        Objects.requireNonNull(depthMode, "depthMode");
        Objects.requireNonNull(blendMode, "blendMode");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Pipeline name must not be blank");
        }
    }

    /** 不透明、背面剔除的三角形管线，具有深度测试和写入功能。 */
    public static PipelineDescriptor opaque(String name, VertexLayout vertexLayout) {
        return new PipelineDescriptor(
                name, vertexLayout, PrimitiveTopology.TRIANGLES, CullMode.BACK,
                DepthMode.LESS_OR_EQUAL, true, BlendMode.OPAQUE);
    }

    /** 半透明、背面剔除的三角形管线，禁用 alpha 混合和深度写入。 */
    public static PipelineDescriptor translucent(String name, VertexLayout vertexLayout) {
        return new PipelineDescriptor(
                name, vertexLayout, PrimitiveTopology.TRIANGLES, CullMode.BACK,
                DepthMode.LESS_OR_EQUAL, false, BlendMode.ALPHA);
    }
}
