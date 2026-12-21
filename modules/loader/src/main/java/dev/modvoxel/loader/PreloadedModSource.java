package dev.modvoxel.loader;

import dev.modvoxel.api.mod.ModDescriptor;

import java.io.IOException;
import java.util.Objects;

/**
 * 一个模组，其类已可从现有类加载器中获取，例如打包在 Android APK 中的类。不使用 jar 文件或 {@code URLClassLoader}。
 *
 * <p>提供的类加载器由主机拥有，并且永远不会被加载器关闭。每个预加载的模组仍然接收自己的 {@link ModState} 生命周期、{@code ModContext} 和有序初始化；在 Android 上需要每个模组隔离的主机可以为每个预加载源传递不同的 {@code DexClassLoader}。</p>
 *
 * @param descriptor 已验证描述符
 * @param classLoader 主机提供的类加载器可以解析描述符的入口点
 */
public record PreloadedModSource(ModDescriptor descriptor, ClassLoader classLoader) implements ModSource {

    public PreloadedModSource {
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(classLoader, "classLoader");
    }

    public static PreloadedModSource of(ModDescriptor descriptor, ClassLoader classLoader) {
        return new PreloadedModSource(descriptor, classLoader);
    }

    @Override
    public String origin() {
        String loaderName = classLoader.getName();
        String suffix = loaderName == null || loaderName.isBlank() ? classLoader.toString() : loaderName;
        return "preloaded:" + descriptor.id() + " (" + suffix + ")";
    }

    @Override
    public ModClassHandle openClassHandle(ClassLoader sharedClassLoader) {
        Objects.requireNonNull(sharedClassLoader, "sharedClassLoader");
        return new PreloadedClassHandle(classLoader);
    }

    private static final class PreloadedClassHandle implements ModClassHandle {

        private final ClassLoader classLoader;

        private PreloadedClassHandle(ClassLoader classLoader) {
            this.classLoader = classLoader;
        }

        @Override
        public ClassLoader classLoader() {
            return classLoader;
        }

        @Override
        public void close() throws IOException {
            // 宿主拥有预加载的类加载器及其生命周期。
        }
    }
}
