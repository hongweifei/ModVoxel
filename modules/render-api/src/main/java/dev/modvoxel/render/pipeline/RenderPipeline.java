package dev.modvoxel.render.pipeline;

/**
 * 渲染设备拥有的已编译渲染管线状态。
 */
public interface RenderPipeline extends AutoCloseable {

    PipelineDescriptor descriptor();

    @Override
    void close();
}
