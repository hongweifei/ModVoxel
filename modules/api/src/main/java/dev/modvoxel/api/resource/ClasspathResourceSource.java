package dev.modvoxel.api.resource;

import dev.modvoxel.api.ResourceLocation;

import java.io.InputStream;
import java.util.Objects;
import java.util.Optional;

/**
 * 从 {@link ClassLoader} 按 {@code <namespace>/<path>} 查找资源的 {@link ResourceSource}。
 *
 * <p>记录不可变；{@link #open(ResourceLocation)} 返回类加载器提供的新流，未找到时返回空结果。
 * 同一类加载器上的资源顺序遵循平台类加载器的标准行为。</p>
 *
 * @param name 来源诊断名称
 * @param classLoader 用于查找资源的类加载器
 */
public record ClasspathResourceSource(String name, ClassLoader classLoader) implements ResourceSource {

    public ClasspathResourceSource {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(classLoader, "classLoader");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
    }

    @Override
    public Optional<InputStream> open(ResourceLocation location) {
        Objects.requireNonNull(location, "location");
        return Optional.ofNullable(
                classLoader.getResourceAsStream(location.namespace() + "/" + location.path()));
    }
}
