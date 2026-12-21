package dev.modvoxel.render.pipeline;

/**
 * 渲染设备拥有的已编译着色器模块。关闭会释放已编译的着色器。
 */
public interface ShaderModule extends AutoCloseable {

    ShaderStage stage();

    String entryPoint();

    @Override
    void close();
}
