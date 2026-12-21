package dev.modvoxel.render;

import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.MeshUsage;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.pipeline.ShaderModule;
import dev.modvoxel.render.pipeline.ShaderSource;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import dev.modvoxel.render.texture.TextureFormat;

import java.util.Objects;

/**
 * 后端-中性装置。队列、命令池和交换链是实现的内部细节，永远不会出现在这个契约中。
 */
public interface RenderDevice extends AutoCloseable {

    BackendKind backendKind();

    RenderCapabilities capabilities();

    /** 创建该设备拥有的表面（窗口或界面外目标）。 */
    RenderSurface createSurface(SurfaceDescriptor descriptor);

    /** 将网格数据上传到该设备拥有的新缓冲区中。 */
    MeshBuffer createMeshBuffer(MeshData data, MeshUsage usage);

    /** 从 CPU 数据创建纹理。 */
    Texture createTexture(TextureDescriptor descriptor, TextureData data);

    /**
     * 从 CPU 数据更新现有纹理的矩形区域。数据维度必须匹配 {@code width x height}，其格式必须匹配纹理格式。附加 API：不支持部分更新的设备可能会用 {@link UnsupportedOperationException} 拒绝它。
     */
    default void updateTexture(
            Texture texture, int x, int y, int width, int height, TextureData data) {
        throw new UnsupportedOperationException("Texture region updates are not supported by " + backendKind());
    }

    /**
     * 直接从调用者拥有的字节缓冲区的切片更新矩形纹理区域。后端覆盖此上传 {@code pixels[offset .. offset + length)} 而不复制；默认实现打包一个精确大小的数组并委托给 {@link #updateTexture}。
     *
     * @param texture 目标纹理
     * @param x 目标左坐标（以纹素为单位）
     * @param y 目标顶部坐标（以纹素为单位）
     * @param width 区域宽度（以纹素为单位），正值
     * @param height 区域高度（以纹素为单位），正值
     * @param format 与纹理匹配的紧密封装源像素格式
     * @param pixels 源字节数组
     * @param offset 第一个源字节
     * @param length 紧密封装的源字节数；必须等于
     * {@code width * height * format.bytesPerPixel()}
     */
    default void updateTextureRaw(
            Texture texture,
            int x,
            int y,
            int width,
            int height,
            TextureFormat format,
            byte[] pixels,
            int offset,
            int length) {
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(pixels, "pixels");
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("Texture region dimensions must be positive");
        }
        long expected = (long) width * (long) height * (long) format.bytesPerPixel();
        if (length < 0 || length != expected) {
            throw new IllegalArgumentException(
                    "Raw texture region length " + length + " does not match expected " + expected
                            + " for " + width + "x" + height + " " + format);
        }
        if (offset < 0 || (long) offset + (long) length > pixels.length) {
            throw new IllegalArgumentException(
                    "Raw texture region slice " + offset + "+" + length
                            + " is outside source array length " + pixels.length);
        }
        byte[] packed = new byte[length];
        System.arraycopy(pixels, offset, packed, 0, length);
        updateTexture(texture, x, y, width, height, TextureData.owned(width, height, format, packed));
    }

    /** 编译一个着色器阶段。 */
    ShaderModule compileShader(ShaderSource source);

    /** 从编译的着色器模块创建渲染管线。 */
    RenderPipeline createPipeline(PipelineDescriptor descriptor, java.util.List<ShaderModule> shaders);

    /** 释放所有设备资源。幂等；所有子资源句柄都变得无效。 */
    @Override
    void close();
}
