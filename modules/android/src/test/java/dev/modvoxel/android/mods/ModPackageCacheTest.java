package dev.modvoxel.android.mods;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModPackageCacheTest {

    private static final class Workspace implements AutoCloseable {
        private final Path root;

        private Workspace(Path root) {
            this.root = root;
        }

        static Workspace create() {
            Path base = Path.of(System.getProperty("modvoxel.workDir", ".work"))
                    .toAbsolutePath().resolve("android-tests");
            try {
                Files.createDirectories(base);
                return new Workspace(Files.createTempDirectory(base, "modcache-"));
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }

        @Override
        public void close() {
            try (var walk = Files.walk(root)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        if (Files.isRegularFile(path, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                            path.toFile().setWritable(true);
                        }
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

    @Test
    void installsReusesRepairsAndDeletesStaleCache() throws IOException {
        installsArchiveAndExplodedPackagesAndReusesValidCache();
        replacesStaleVersionAndOnlyCleansSameId();
        corruptedExistingCacheIsReplacedWithVerifiedContent();
        deleteStaleVersionsRemovesOnlyTargetedIdAndTemporaryDirectories();
    }

    void installsArchiveAndExplodedPackagesAndReusesValidCache() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            byte[] dex1 = dex("one");
            byte[] dex2 = dex("two");
            writeZip(mods.resolve("a_sample.mvmod"), descriptor("modvoxel.zip", "Zip"), Map.of(
                    "classes2.dex", dex2,
                    "classes.dex", dex1));
            writeExploded(mods.resolve("b_exploded"), descriptor("modvoxel.dir", "Dir"), Map.of(
                    "classes.dex", dex("dir-one")));
            List<InspectedModPackage> packages = new AndroidModPackageScanner().scan(mods, Set.of("modvoxel.base"));
            assertEquals(2, packages.size());
            Path cacheRoot = workspace.root.resolve("code_cache/mods");

            Path zipCache = ModPackageCache.install(packages.get(0), cacheRoot);
            assertEquals(cacheRoot.toAbsolutePath().normalize().resolve(
                    ModPackageFormat.fingerprintDirectoryName(
                            packages.get(0).descriptor().id(), packages.get(0).fingerprint())), zipCache);
            assertArrayEquals(dex1, Files.readAllBytes(zipCache.resolve("classes.dex")));
            assertArrayEquals(dex2, Files.readAllBytes(zipCache.resolve("classes2.dex")));
            assertEquals(2, countFiles(zipCache));
            assertFalse(zipCache.resolve("classes.dex").toFile().canWrite(),
                    "extracted dex files must be read-only for Android 14+ loading");

            Files.createDirectories(zipCache.resolve("oat"));
            Path again = ModPackageCache.install(packages.get(0), cacheRoot);
            assertEquals(zipCache, again);
            assertTrue(Files.isDirectory(zipCache.resolve("oat")), "valid cache with ART oat dir must be reused");
            Path dirCache = ModPackageCache.install(packages.get(1), cacheRoot);
            assertTrue(Files.isDirectory(dirCache));
            assertArrayEquals(dex("dir-one"), Files.readAllBytes(dirCache.resolve("classes.dex")));
            assertNoTemporaryDirectories(cacheRoot);
        }
    }

    void replacesStaleVersionAndOnlyCleansSameId() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path cacheRoot = workspace.root.resolve("cache");
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);

            writeSourceExploded(mods.resolve("a_v1"), "a", dex("a-v1"));
            InspectedModPackage aV1 = scanOne(mods).get(0);
            Path v1Dir = ModPackageCache.install(aV1, cacheRoot);

            writeSourceExploded(mods.resolve("a-b"), "a-b", dex("ab"));
            InspectedModPackage ab = new AndroidModPackageScanner()
                    .scan(mods, Set.of("modvoxel.base"))
                    .stream().filter(pkg -> pkg.descriptor().id().equals("a-b")).findFirst().orElseThrow();
            Path abDir = ModPackageCache.install(ab, cacheRoot);

            Files.delete(mods.resolve("a_v1/modvoxel.mod.json"));
            writeSourceExploded(mods.resolve("a_v1"), "a", dex("a-v2"));
            InspectedModPackage aV2 = new AndroidModPackageScanner()
                    .scan(mods, Set.of("modvoxel.base"))
                    .stream().filter(pkg -> pkg.descriptor().id().equals("a")).findFirst().orElseThrow();
            Path v2Dir = ModPackageCache.install(aV2, cacheRoot);

            assertFalse(Files.exists(v1Dir), "old version directory must be removed");
            assertTrue(Files.exists(v2Dir));
            assertArrayEquals(dex("a-v2"), Files.readAllBytes(v2Dir.resolve("classes.dex")));
            assertTrue(Files.exists(abDir), "cache for a similar id must not be deleted");
            assertArrayEquals(dex("ab"), Files.readAllBytes(abDir.resolve("classes.dex")));
            assertNoTemporaryDirectories(cacheRoot);
        }
    }

    void corruptedExistingCacheIsReplacedWithVerifiedContent() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            writeSourceExploded(mods.resolve("mod"), "modvoxel.repair", dex("correct"));
            InspectedModPackage pkg = scanOne(mods).get(0);
            Path cacheRoot = workspace.root.resolve("cache");
            Path cacheDir = ModPackageCache.install(pkg, cacheRoot);
            assertTrue(cacheDir.resolve("classes.dex").toFile().setWritable(true));
            Files.write(cacheDir.resolve("classes.dex"), dex("corrupted"));
            Files.writeString(cacheDir.resolve("extra.txt"), "junk", StandardCharsets.UTF_8);

            Path repaired = ModPackageCache.install(pkg, cacheRoot);
            assertEquals(cacheDir, repaired);
            assertArrayEquals(dex("correct"), Files.readAllBytes(repaired.resolve("classes.dex")));
            assertFalse(Files.exists(repaired.resolve("extra.txt")));
            assertNoTemporaryDirectories(cacheRoot);
        }
    }

    @Test
    void failedOrChangedExtractionPreservesCacheAtomically() throws IOException {
        failedExtractionPreservesOldCacheAndLeavesNoPartialTarget();
        changedZipAfterScanFailsAtomically();
    }

    void failedExtractionPreservesOldCacheAndLeavesNoPartialTarget() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Path cacheRoot = workspace.root.resolve("cache");
            writeSourceExploded(mods.resolve("mod"), "modvoxel.atomic", dex("v1"));
            InspectedModPackage v1 = scanOne(mods).get(0);
            Path v1Dir = ModPackageCache.install(v1, cacheRoot);

            Files.delete(mods.resolve("mod/modvoxel.mod.json"));
            writeSourceExploded(mods.resolve("mod"), "modvoxel.atomic", dex("v2"));
            InspectedModPackage v2 = new AndroidModPackageScanner().scan(mods).get(0);
            Path v2Target = ModPackageCache.cacheDirectory(cacheRoot, v2);

            // 扫描后变异源；提取必须拒绝更改的字节。
            Files.write(mods.resolve("mod/classes.dex"), dex("v2-tampered"));
            AndroidModLoadException changed = assertThrows(
                    AndroidModLoadException.class, () -> ModPackageCache.install(v2, cacheRoot));
            assertTrue(changed.getMessage().contains("changed after scan"));
            assertFalse(Files.exists(v2Target));
            assertTrue(Files.exists(v1Dir));
            assertArrayEquals(dex("v1"), Files.readAllBytes(v1Dir.resolve("classes.dex")));
            assertNoTemporaryDirectories(cacheRoot);

            // 扫描后丢失 dex 文件也会失败，而不会触及旧的缓存。
            Files.delete(mods.resolve("mod/classes.dex"));
            AndroidModLoadException missing = assertThrows(
                    AndroidModLoadException.class, () -> ModPackageCache.install(v2, cacheRoot));
            assertTrue(missing.getMessage().contains("missing dex file"));
            assertFalse(Files.exists(v2Target));
            assertTrue(Files.exists(v1Dir));
            assertNoTemporaryDirectories(cacheRoot);
        }
    }

    void changedZipAfterScanFailsAtomically() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            Path zip = mods.resolve("zip.mvmod");
            writeZip(zip, descriptor("modvoxel.zipchange", "ZipChange"), Map.of("classes.dex", dex("original")));
            InspectedModPackage pkg = scanOne(mods).get(0);
            Path cacheRoot = workspace.root.resolve("cache");
            Path target = ModPackageCache.cacheDirectory(cacheRoot, pkg);

            writeZip(zip, descriptor("modvoxel.zipchange", "ZipChange"), Map.of("classes.dex", dex("replaced")));
            AndroidModLoadException failure = assertThrows(
                    AndroidModLoadException.class, () -> ModPackageCache.install(pkg, cacheRoot));
            assertTrue(failure.getMessage().contains("changed after scan"));
            assertFalse(Files.exists(target));
            assertNoTemporaryDirectories(cacheRoot);
        }
    }

    void deleteStaleVersionsRemovesOnlyTargetedIdAndTemporaryDirectories() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path root = workspace.root.resolve("cache");
            Files.createDirectories(root);
            String hexA = "a".repeat(64);
            String hexB = "b".repeat(64);
            Path oldA = Files.createDirectories(root.resolve("a-" + hexA));
            Path newA = Files.createDirectories(root.resolve("a-" + hexB));
            Path similar = Files.createDirectories(root.resolve("a-b-" + hexA));
            Path other = Files.createDirectories(root.resolve("other-" + hexA));
            Path staging = Files.createDirectories(root.resolve(".staging-a-leftover"));
            Path stale = Files.createDirectories(root.resolve(".stale-a-leftover"));

            ModPackageCache.deleteStaleVersions(root, "a", "a-" + hexB);

            assertFalse(Files.exists(oldA));
            assertTrue(Files.exists(newA));
            assertTrue(Files.exists(similar));
            assertTrue(Files.exists(other));
            assertFalse(Files.exists(staging));
            assertFalse(Files.exists(stale));
        }
    }

    private static List<InspectedModPackage> scanOne(Path mods) {
        try {
            return new AndroidModPackageScanner().scan(mods);
        } catch (RuntimeException failure) {
            throw failure;
        }
    }

    private static void assertNoTemporaryDirectories(Path cacheRoot) throws IOException {
        if (!Files.exists(cacheRoot)) {
            return;
        }
        try (Stream<Path> stream = Files.list(cacheRoot)) {
            List<Path> leftover = stream
                    .filter(path -> path.getFileName().toString().startsWith(ModPackageCache.STAGING_PREFIX)
                            || path.getFileName().toString().startsWith(ModPackageCache.STALE_PREFIX))
                    .toList();
            assertTrue(leftover.isEmpty(), "temporary cache directories left behind: " + leftover);
        }
    }

    private static long countFiles(Path directory) throws IOException {
        try (Stream<Path> stream = Files.list(directory)) {
            return stream.filter(Files::isRegularFile).count();
        }
    }

    private static String descriptor(String id, String name) {
        return "{\"schemaVersion\":1,\"id\":\"" + id + "\",\"name\":\"" + name
                + "\",\"version\":\"1.0.0\",\"description\":\"test mod\","
                + "\"entrypoints\":[\"test.Entry\"],\"dependencies\":[],\"optionalDependencies\":[]}";
    }

    private static byte[] dex(String label) {
        return ("dex\n035\u0000" + label).getBytes(StandardCharsets.ISO_8859_1);
    }

    private static void writeSourceExploded(Path directory, String id, byte[] dex) throws IOException {
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("modvoxel.mod.json"), descriptor(id, id), StandardCharsets.UTF_8);
        Files.write(directory.resolve("classes.dex"), dex);
    }

    private static void writeExploded(Path directory, String descriptorJson, Map<String, byte[]> files)
            throws IOException {
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("modvoxel.mod.json"), descriptorJson, StandardCharsets.UTF_8);
        for (Map.Entry<String, byte[]> entry : files.entrySet()) {
            Path target = directory.resolve(entry.getKey());
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(target, entry.getValue());
        }
    }

    private static void writeZip(Path zip, String descriptorJson, Map<String, byte[]> entries) throws IOException {
        Map<String, byte[]> all = new LinkedHashMap<>();
        all.put("modvoxel.mod.json", descriptorJson.getBytes(StandardCharsets.UTF_8));
        all.putAll(entries);
        try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (Map.Entry<String, byte[]> entry : all.entrySet()) {
                output.putNextEntry(new ZipEntry(entry.getKey()));
                output.write(entry.getValue());
                output.closeEntry();
            }
        }
    }
}
