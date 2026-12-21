package dev.modvoxel.engine;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/**
 * gitignored {@code .work/engine-tests} 目录下的每个测试工作区。
 */
final class EngineWorkspace implements AutoCloseable {

    private final Path root;

    private EngineWorkspace(Path root) {
        this.root = root;
    }

    static EngineWorkspace create() {
        Path base = Path.of(System.getProperty("modvoxel.workDir", ".work"))
                .toAbsolutePath().resolve("engine-tests");
        try {
            Files.createDirectories(base);
            return new EngineWorkspace(Files.createTempDirectory(base, "case-"));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    Path path(String name) {
        return root.resolve(name);
    }

    @Override
    public void close() {
        try (var walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException failure) {
                    throw new UncheckedIOException(failure);
                }
            });
        } catch (IOException failure) {
            throw new UncheckedIOException("Failed to clean engine test workspace " + root, failure);
        }
    }
}
