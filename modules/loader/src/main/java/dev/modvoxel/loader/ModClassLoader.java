package dev.modvoxel.loader;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 每个模组一个独立的类加载器。
 *
 * <p>模组类和资源从模组自己的 jar 或分解目录加载。与运行时共享的唯一应用程序包是稳定的 API （{@code dev.modvoxel.api.*}）、用于挂钩的公共运行时契约（{@code dev.modvoxel.engine.*}，例如世界事件和生成阶段）以及捆绑的内容创作工具包（{@code dev.modvoxel.mods.kit.*}）。父级是平台类加载器，因此加载器内部结构、应用程序引导类和其他模组' 类是不可见的，除非模组捆绑了自己的副本。因此，模组针对公共 API 和引擎契约进行编译，并且从不依赖于实现内部。</p>
 */
public final class ModClassLoader extends URLClassLoader implements ModClassHandle {

    static {
        ClassLoader.registerAsParallelCapable();
    }

    private static final ClassLoader BASE_SHARED_LOADER = ModClassLoader.class.getClassLoader();
    private static final ConcurrentHashMap<String, Class<?>> BASE_SHARED_CACHE = new ConcurrentHashMap<>();
    private static final String[] SHARED_PACKAGE_PREFIXES = {
            "dev.modvoxel.api.",
            "dev.modvoxel.engine.",
            "dev.modvoxel.mods.kit."
    };

    private final String modId;
    private final ClassLoader sharedLoader;
    private final ConcurrentHashMap<String, Class<?>> sharedClassCache;

    public ModClassLoader(String modId, URL[] urls, ClassLoader sharedLoader) {
        super("mod:" + Objects.requireNonNull(modId, "modId"),
                Objects.requireNonNull(urls, "urls"),
                ClassLoader.getPlatformClassLoader());
        this.modId = modId;
        this.sharedLoader = Objects.requireNonNull(sharedLoader, "sharedLoader");
        this.sharedClassCache = sharedLoader == BASE_SHARED_LOADER
                ? BASE_SHARED_CACHE
                : new ConcurrentHashMap<>();
    }

    public String modId() {
        return modId;
    }

    @Override
    public ClassLoader classLoader() {
        return this;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (isSharedRuntimeClass(name)) {
            Class<?> sharedClass = sharedClassCache.get(name);
            if (sharedClass == null) {
                sharedClass = sharedLoader.loadClass(name);
                sharedClassCache.putIfAbsent(name, sharedClass);
            }
            if (resolve) {
                resolveClass(sharedClass);
            }
            return sharedClass;
        }
        return super.loadClass(name, resolve);
    }

    private static boolean isSharedRuntimeClass(String name) {
        for (String prefix : SHARED_PACKAGE_PREFIXES) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
