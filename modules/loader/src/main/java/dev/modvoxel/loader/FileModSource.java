package dev.modvoxel.loader;

import dev.modvoxel.api.mod.ModDescriptor;

import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * 由隔离的子优先 {@link ModClassLoader} 加载的 jar 存档或分解目录模组源。
 *
 * @param descriptor 已验证描述符
 * @param path jar 文件或分解目录的绝对路径
 * @param archive true 表示 jar 存档，false 表示分解目录
 */
public record FileModSource(ModDescriptor descriptor, Path path, boolean archive) implements ModSource {

    public FileModSource {
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(path, "path");
        path = path.toAbsolutePath().normalize();
        if (!Files.exists(path)) {
            throw new IllegalArgumentException("Mod source does not exist: " + path);
        }
        if (archive && !Files.isRegularFile(path)) {
            throw new IllegalArgumentException("Archive mod source must be a regular file: " + path);
        }
        if (!archive && !Files.isDirectory(path)) {
            throw new IllegalArgumentException("Exploded mod source must be a directory: " + path);
        }
    }

    /** 创建 jar 存档的源。 */
    public static FileModSource archive(Path jar, ModDescriptor descriptor) {
        return new FileModSource(descriptor, jar, true);
    }

    /** 为根目录包含 {@code modvoxel.mod.json} 的分解目录创建源。 */
    public static FileModSource directory(Path root, ModDescriptor descriptor) {
        return new FileModSource(descriptor, root, false);
    }

    @Override
    public String origin() {
        return (archive ? "jar " : "directory ") + path;
    }

    /** 返回一个新的类路径数组，其中包含此模组的根 URL。 */
    public URL[] classpath() {
        try {
            return new URL[] {path.toUri().toURL()};
        } catch (MalformedURLException impossible) {
            throw new IllegalStateException("Path produced a malformed URL: " + path, impossible);
        }
    }

    @Override
    public ModClassHandle openClassHandle(ClassLoader sharedClassLoader) {
        Objects.requireNonNull(sharedClassLoader, "sharedClassLoader");
        return new ModClassLoader(descriptor.id(), classpath(), sharedClassLoader);
    }
}
