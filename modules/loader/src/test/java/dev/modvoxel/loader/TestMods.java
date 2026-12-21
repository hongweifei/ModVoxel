package dev.modvoxel.loader;

import dev.modvoxel.api.mod.ModDescriptor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

/**
 * 测试助手，从编译的测试类中具体化爆炸和 jar 模组固定装置，始终位于 gitignored {@code .work} 目录下。
 */
final class TestMods {

    record Dependency(String id, String version) {
        static Dependency of(String id, String version) {
            return new Dependency(id, version);
        }
    }

    static final class WorkDir implements AutoCloseable {
        private final Path root;

        private WorkDir(Path root) {
            this.root = root;
        }

        Path root() {
            return root;
        }

        Path modsDir() {
            return path("mods");
        }

        Path path(String first, String... more) {
            Path resolved = root.resolve(first);
            for (String element : more) {
                resolved = resolved.resolve(element);
            }
            try {
                if (!first.endsWith(".jar") && !first.endsWith(".mvxw")) {
                    Files.createDirectories(resolved);
                } else {
                    Files.createDirectories(resolved.getParent());
                }
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
            return resolved;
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
                throw new UncheckedIOException("Failed to clean test workspace " + root, failure);
            }
        }
    }

    private TestMods() {
    }

    static WorkDir workDir() {
        Path base = Path.of(System.getProperty("modvoxel.workDir", ".work"))
                .toAbsolutePath().resolve("loader-tests");
        try {
            Files.createDirectories(base);
            return new WorkDir(Files.createTempDirectory(base, "case-"));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    static ModDescriptor descriptor(
            String id,
            String version,
            String entryClass,
            List<Dependency> dependencies,
            List<Dependency> optionalDependencies) {
        return ModDescriptorParser.parse(
                descriptorJson(id, version, entryClass, dependencies, optionalDependencies), "test:" + id);
    }

    static String descriptorJson(
            String id,
            String version,
            String entryClass,
            List<Dependency> dependencies,
            List<Dependency> optionalDependencies) {
        StringBuilder json = new StringBuilder();
        json.append("{\"schemaVersion\":1,\"id\":\"").append(id)
                .append("\",\"name\":\"").append(id).append(" fixture\",\"version\":\"").append(version)
                .append("\",\"description\":\"test fixture\",\"entrypoints\":[");
        if (entryClass != null) {
            json.append('"').append(entryClass).append('"');
        }
        json.append("],\"dependencies\":");
        appendDependencies(json, dependencies);
        json.append(",\"optionalDependencies\":");
        appendDependencies(json, optionalDependencies);
        json.append('}');
        return json.toString();
    }

    private static void appendDependencies(StringBuilder json, List<Dependency> dependencies) {
        json.append('[');
        for (int index = 0; index < dependencies.size(); index++) {
            if (index > 0) {
                json.append(',');
            }
            Dependency dependency = dependencies.get(index);
            json.append("{\"id\":\"").append(dependency.id()).append("\",\"version\":\"")
                    .append(dependency.version()).append("\"}");
        }
        json.append(']');
    }

    static Path exploded(Path modsDir, String folder, String descriptorJson, Class<?>... fixtureClasses) {
        Path root = modsDir.resolve(folder);
        try {
            Files.createDirectories(root);
            Files.writeString(root.resolve(DirectoryModLocator.DESCRIPTOR_NAME), descriptorJson, StandardCharsets.UTF_8);
            for (Class<?> fixtureClass : fixtureClasses) {
                Path classFile = root.resolve(fixtureClass.getName().replace('.', '/') + ".class");
                Files.createDirectories(classFile.getParent());
                Files.write(classFile, classBytes(fixtureClass));
            }
            return root;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    static Path jar(Path modsDir, String fileName, String descriptorJson, Class<?>... fixtureClasses) {
        Path jarPath = modsDir.resolve(fileName);
        try {
            Files.createDirectories(modsDir);
            try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jarPath))) {
                output.putNextEntry(new JarEntry(DirectoryModLocator.DESCRIPTOR_NAME));
                output.write(descriptorJson.getBytes(StandardCharsets.UTF_8));
                output.closeEntry();
                for (Class<?> fixtureClass : fixtureClasses) {
                    output.putNextEntry(new JarEntry(fixtureClass.getName().replace('.', '/') + ".class"));
                    output.write(classBytes(fixtureClass));
                    output.closeEntry();
                }
            }
            return jarPath;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    static byte[] classBytes(Class<?> type) {
        String resource = type.getSimpleName() + ".class";
        try (var input = type.getResourceAsStream(resource)) {
            if (input == null) {
                throw new IllegalStateException("Missing class resource " + resource + " for " + type.getName());
            }
            return input.readAllBytes();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
