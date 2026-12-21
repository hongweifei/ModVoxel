package dev.modvoxel.render;

/**
 * 顶级渲染后端。实现将图形 API 初始化、队列和交换链隐藏在 {@link RenderDevice} 后面。关闭后端会释放后端全局资源，并且必须在它创建的所有设备都关闭之后才能完成。
 */
public interface RenderBackend extends AutoCloseable {

    BackendKind kind();

    /**
     * 创建并初始化逻辑设备。
     *
     * @throws RenderException 如果后端无法创建设备
     */
    RenderDevice createDevice(RenderDeviceConfig config);

    /** 发布后端-全局状态。幂等。 */
    @Override
    void close();
}
