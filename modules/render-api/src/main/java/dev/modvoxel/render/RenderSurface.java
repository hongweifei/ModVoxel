package dev.modvoxel.render;

/**
 * 一个美观的表面（窗口或偏离界面目标）。获取帧会在模拟中隐藏交换链和队列详细信息。
 */
public interface RenderSurface extends AutoCloseable {

    SurfaceDescriptor descriptor();

    int width();
    int height();
    boolean isClosed();

    /**
     * 在窗口/表面大小更改后更新帧缓冲区像素中的可绘制尺寸。当表面最小化或不可绘制时，宽度和高度可能为零；调用者应跳过渲染，直到返回正尺寸。固定大小的表面可能会保留默认的无操作实现，而可调整大小的后端会覆盖此方法。
     *
     * @param width 新的帧缓冲区宽度（以像素为单位），非负数
     * @param height 新的帧缓冲区高度（以像素为单位），非负数
     * @throws IllegalArgumentException 如果任一维度为负
     */
    default void resize(int width, int height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException(
                    "Surface dimensions must not be negative, got " + width + "x" + height);
        }
    }

    /**
     * 获取下一个帧进行渲染。
     *
     * @throws RenderException 如果表面关闭或丢失
     */
    RenderFrame acquireFrame();

    /** 释放表面。幂等。 */
    @Override
    void close();
}
