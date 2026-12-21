package dev.modvoxel.loader;

/**
 * 已加载的模组的生命周期状态。
 */
public enum ModState {
    /** 描述符被发现。 */
    DISCOVERED,
    /** 依赖关系已解决，模组已准备好构建。 */
    RESOLVED,
    /** 构造了类加载器和入口点实例。 */
    CONSTRUCTED,
    /** 入口点初始化器正在运行。 */
    INITIALIZING,
    /** 所有初始化程序均成功返回。 */
    INITIALIZED,
    /** 构造、初始化或终结失败。 */
    FAILED
}
