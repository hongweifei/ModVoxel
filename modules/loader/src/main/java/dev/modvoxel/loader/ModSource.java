package dev.modvoxel.loader;

import dev.modvoxel.api.mod.ModDescriptor;

import java.nio.file.Path;

/**
 * 由任何来源发现的一个模组候选者：桌面 jar 或分解目录，或由主机应用程序预加载的模组。
 *
 * <p>解析、依赖排序和初始化仅在此抽象上进行操作，因此文件模组和预加载的模组可以在一次加载中自由混合。实现提供了新的 {@link ModClassHandle} 到 {@link #openClassHandle(ClassLoader)}；加载程序拥有并在加载完成或失败后关闭该句柄。</p>
 */
public interface ModSource {

    /** 已验证模组的描述符。 */
    ModDescriptor descriptor();

    /** 用于诊断和重复 ID 错误的人类可读来源。 */
    String origin();

    /**
     * 打开此模组的类加载范围。
     *
     * @param sharedClassLoader 运行时类加载器，提供稳定的 API 和公共
     * 发动机钩契约；被已经具有主机提供的加载程序的源忽略
     * @return 一个句柄，其 {@link ModClassHandle#close()} 释放源拥有的任何加载程序
     */
    ModClassHandle openClassHandle(ClassLoader sharedClassLoader);

    /** 创建一个带有子优先隔离 {@link ModClassLoader} 的 jar 支持源。 */
    static ModSource archive(Path jar, ModDescriptor descriptor) {
        return FileModSource.archive(jar, descriptor);
    }

    /** 创建一个具有子优先隔离 {@link ModClassLoader} 的分解目录源。 */
    static ModSource directory(Path root, ModDescriptor descriptor) {
        return FileModSource.directory(root, descriptor);
    }

    /**
     * 创建一个源，其类已可从现有类加载器中获取，例如打包在 Android APK 中的类。加载器永远不会关闭提供的类加载器。
     */
    static ModSource preloaded(ModDescriptor descriptor, ClassLoader classLoader) {
        return new PreloadedModSource(descriptor, classLoader);
    }
}
