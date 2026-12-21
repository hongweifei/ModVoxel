package dev.modvoxel.tools;

import com.sun.management.ThreadMXBean;
import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 当前内容目标下全部可加载捆绑模组 jar 的冷热加载程序启动基准。 */
class StartupPerformanceTest {

    @Test
    void measureLoaderStartupWithAllBundledMods() throws IOException {
        Path modsDirectory = prepareModsDirectory();
        RuntimeOptions options = RuntimeOptions.of(modsDirectory, 7L)
                .withDimension(ResourceLocation.parse("modvoxel.base:starter"));
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();

        long coldBefore = bean.getCurrentThreadAllocatedBytes();
        long coldStart = System.nanoTime();
        int mods;
        int blocks;
        int items;
        try (GameRuntime runtime = GameRuntime.open(options, List.of(), null)) {
            mods = runtime.mods().size();
            blocks = runtime.registries().registry(Registries.BLOCK).size();
            items = runtime.registries().registry(Registries.ITEM).size();
        }
        long coldElapsed = System.nanoTime() - coldStart;
        long coldAllocated = bean.getCurrentThreadAllocatedBytes() - coldBefore;

        long warmBefore = bean.getCurrentThreadAllocatedBytes();
        long warmStart = System.nanoTime();
        try (GameRuntime runtime = GameRuntime.open(options, List.of(), null)) {
            assertTrue(runtime.registries().isFrozen());
        }
        long warmElapsed = System.nanoTime() - warmStart;
        long warmAllocated = bean.getCurrentThreadAllocatedBytes() - warmBefore;

        System.out.printf(
                "STARTUP_LOADER_BENCH mods=%d blocks=%d items=%d coldMs=%.3f coldBytes=%d warmMs=%.3f warmBytes=%d%n",
                mods, blocks, items,
                coldElapsed / 1_000_000.0, coldAllocated,
                warmElapsed / 1_000_000.0, warmAllocated);
        assertEquals(22, mods, "all 22 loadable bundled content mods should load");
        assertTrue(blocks > 0 && items > 0);
        assertTrue(coldElapsed < 30_000_000_000L, "cold loader startup should stay bounded");
        assertTrue(warmElapsed < 5_000_000_000L, "warm loader startup should stay bounded");
        assertTrue(coldAllocated < 512_000_000L && warmAllocated < 512_000_000L,
                "loader startup should stay below the per-runtime allocation guard");
    }

    private static Path prepareModsDirectory() throws IOException {
        String jars = System.getProperty("modvoxel.modJars");
        if (jars == null || jars.isBlank()) {
            throw new IllegalStateException("modvoxel.modJars system property is not set");
        }
        String[] paths = jars.split(File.pathSeparator);
        Path probe = Path.of(paths[0]).toAbsolutePath();
        Path root = probe.getParent();
        while (root != null && !Files.exists(root.resolve("settings.gradle.kts"))) {
            root = root.getParent();
        }
        if (root == null) {
            throw new IllegalStateException("Could not locate repository root from " + probe);
        }
        Path modsDirectory = root.resolve(".work").resolve("startup-perf-mods");
        Files.createDirectories(modsDirectory);
        try (var existing = Files.list(modsDirectory)) {
            for (Path file : existing.toList()) {
                if (Files.isRegularFile(file)) {
                    Files.delete(file);
                }
            }
        }
        for (String path : paths) {
            Path source = Path.of(path);
            Files.copy(source, modsDirectory.resolve(source.getFileName()),
                    StandardCopyOption.REPLACE_EXISTING);
        }
        return modsDirectory;
    }
}
