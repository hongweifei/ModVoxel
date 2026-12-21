package dev.modvoxel.client;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ContentOwnership;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.loader.ModDescriptorParser;
import dev.modvoxel.loader.ModSource;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * client-core 测试夹具：从构建产物动态 classpath 加载当前内容目标下全部可加载捆绑模组，
 * 保留完整的 {@code modvoxel.mod.json}、内容 profile 与归属校验流程。
 */
public final class BundledModsFixture implements AutoCloseable {

    private final Path workDir;
    private final GameRuntime runtime;

    private BundledModsFixture(Path workDir, GameRuntime runtime) {
        this.workDir = workDir;
        this.runtime = runtime;
    }

    public static BundledModsFixture open(String prefix, long seed) {
        String jars = System.getProperty("modvoxel.modJars");
        if (jars == null || jars.isBlank()) {
            throw new IllegalStateException(
                    "modvoxel.modJars is not set; client-core tests require the bundled-mods convention");
        }
        Path base = Path.of(System.getProperty("modvoxel.workDir", ".work"))
                .toAbsolutePath().resolve("client-core-tests");
        try {
            Files.createDirectories(base);
            Path dir = Files.createTempDirectory(base, prefix);
            Path emptyMods = dir.resolve("mods");
            Files.createDirectories(emptyMods);
            Set<Path> archivePaths = new LinkedHashSet<>();
            for (String raw : jars.split(File.pathSeparator)) {
                if (raw.isBlank()) {
                    continue;
                }
                Path archive = Path.of(raw).toAbsolutePath().normalize();
                if (!Files.isRegularFile(archive)) {
                    throw new IllegalStateException("Bundled mod archive does not exist: " + archive);
                }
                archivePaths.add(archive);
            }
            if (archivePaths.isEmpty()) {
                throw new IllegalStateException("modvoxel.modJars contains no bundled mod archives");
            }
            List<ModSource> sources = new ArrayList<>(archivePaths.size());
            for (Path archive : archivePaths) {
                sources.add(ModSource.archive(archive, readDescriptor(archive)));
            }
            GameRuntime runtime;
            try {
                runtime = GameRuntime.open(
                        RuntimeOptions.of(emptyMods, seed)
                                .withDimension(ResourceLocation.parse("modvoxel.base:starter")),
                        sources, null);
            } catch (RuntimeException | Error failure) {
                deleteTree(dir);
                throw failure;
            }
            return new BundledModsFixture(dir, runtime);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static ModDescriptor readDescriptor(Path archive) throws IOException {
        String origin = "jar " + archive;
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            ZipEntry entry = zip.getEntry("modvoxel.mod.json");
            if (entry == null || entry.isDirectory()) {
                throw new IllegalStateException(
                        "Mod archive " + archive + " does not contain modvoxel.mod.json at its root");
            }
            String json;
            try (InputStream input = zip.getInputStream(entry)) {
                json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
            return ModDescriptorParser.parse(json, origin);
        }
    }

    public Path workDir() {
        return workDir;
    }

    public GameRuntime runtime() {
        return runtime;
    }

    /**
     * 返回归属表声明的方块/物品 id；未列入归属表时回退到核心命名空间。
     */
    public static ResourceLocation ownedId(String path) {
        ContentOwnership ownership = ContentOwnership.load();
        return ownership.find("block", path)
                .or(() -> ownership.find("item", path))
                .map(entry -> ResourceLocation.of(entry.owner(), path))
                .orElseGet(() -> ResourceLocation.of("modvoxel.base", path));
    }

    /** 返回归属表声明的指定注册表内容 id；未列入归属表时回退到核心命名空间。 */
    public static ResourceLocation ownedId(String registry, String path) {
        return ContentOwnership.load().find(registry, path)
                .map(entry -> ResourceLocation.of(entry.owner(), path))
                .orElseGet(() -> ResourceLocation.of("modvoxel.base", path));
    }

    @Override
    public void close() {
        runtime.close();
        try {
            deleteTree(workDir);
        } catch (IOException ignored) {
            // 尽力清理临时测试工作区。
        }
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (var walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // 尽力清理临时测试工作区。
                }
            });
        }
    }
}
