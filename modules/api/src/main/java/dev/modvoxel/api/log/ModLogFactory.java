package dev.modvoxel.api.log;

/**
 * 为加载程序和单独的模组创建命名的 {@link ModLog} 实例。
 *
 * <p>在构建运行时加载器时，主机可以提供自己的工厂（例如委托给 Android 的 {@code Log} 或桌面日志记录后端）。工厂必须返回任何非空白名称的记录器。</p>
 */
@FunctionalInterface
public interface ModLogFactory {

    /**
     * 使用给定的稳定名称创建记录器，例如 {@code dev.modvoxel.loader} 或 {@code modvoxel.mod.<modId>}。
     */
    ModLog create(String name);
}
