package dev.modvoxel.loader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 在 {@code mods/} 目录中发现模组。
 *
 * <p>发现规则，按文件名顺序应用：</p>
 * <ul>
 * <li>每个常规 {@code *.jar} 文件必须在其存档根包含有效的 {@code modvoxel.mod.json}。</li>
 * <li>每个包含 {@code modvoxel.mod.json} 的直接子目录都是分解的模组，其根位于模组类路径上。</li>
 * <li>其他文件和子目录将被忽略。</li>
 * </ul>
 *
 * <p>缺少模组目录会产生一个空列表。不可读或格式错误的源会立即失败，并诊断命名该文件。</p>
 */
public final class DirectoryModLocator implements ModLocator {

    public static final String DESCRIPTOR_NAME = "modvoxel.mod.json";

    private final Path modsDirectory;

    public DirectoryModLocator(Path modsDirectory) {
        this.modsDirectory = Objects.requireNonNull(modsDirectory, "modsDirectory").toAbsolutePath().normalize();
    }

    public Path modsDirectory() {
        return modsDirectory;
    }

    @Override
    public List<ModSource> discover() {
        if (!Files.exists(modsDirectory)) {
            return List.of();
        }
        if (!Files.isDirectory(modsDirectory)) {
            throw new ModLoadException("Mods path is not a directory: " + modsDirectory);
        }
        List<Path> children;
        try (var stream = Files.list(modsDirectory)) {
            children = stream.sorted(Comparator.comparing(path -> path.getFileName().toString())).toList();
        } catch (IOException failure) {
            throw new ModLoadException("Failed to list mods directory " + modsDirectory, failure);
        }

        List<ModSource> sources = new ArrayList<>();
        for (Path child : children) {
            if (Files.isDirectory(child)) {
                if (Files.isRegularFile(child.resolve(DESCRIPTOR_NAME))) {
                    sources.add(ModSource.directory(child, ModDescriptorFiles.readDirectory(child)));
                }
            } else if (Files.isRegularFile(child) && child.getFileName().toString().endsWith(".jar")) {
                sources.add(ModSource.archive(child, ModDescriptorFiles.readArchive(child)));
            }
        }
        return List.copyOf(sources);
    }
}
