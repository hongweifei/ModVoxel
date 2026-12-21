package dev.modvoxel.api.mod;

/**
 * 由模组实现并由加载程序在有序初始化期间调用的入口点。
 *
 * <p>初始化程序必须通过提供的 {@link ModContext} 注册其所有内容。每次初始化器返回后，内容注册表都会被冻结，因此稍后尝试的注册会很快失败。检查的异常由加载程序与失败的模组 id 一起包装。</p>
 */
@FunctionalInterface
public interface ModInitializer {

    /**
     * 在加载线程上调用一次。
     *
     * @param context 对注册表、事件和日志记录的模组范围访问
     * @throws Exception 如果初始化失败；加载程序因诊断错误而中止加载
     */
    void onInitialize(ModContext context) throws Exception;
}
