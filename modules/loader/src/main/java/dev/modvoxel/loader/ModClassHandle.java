package dev.modvoxel.loader;

import java.io.IOException;

/**
 * 1 模组类加载范围的句柄。当加载结果关闭或者加载失败时，加载器会关闭句柄。
 */
public interface ModClassHandle extends AutoCloseable {

    /** 类加载器用于解析模组的入口点类。 */
    ClassLoader classLoader();

    /**
     * 释放此范围拥有的资源。文件支持的句柄关闭其隔离的 {@link ModClassLoader}；预加载句柄使主机提供的类加载器保持打开状态。
     */
    @Override
    void close() throws IOException;
}
