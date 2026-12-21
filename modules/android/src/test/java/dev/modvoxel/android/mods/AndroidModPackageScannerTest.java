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
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AndroidModPackageScannerTest {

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
                return new Workspace(Files.createTempDirectory(base, "modpkg-"));
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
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

    @Test
    void discoversValidPackagesAndHandlesMissingOrInvalidRoots() throws IOException {
        discoversExplodedAndArchivesInSortedOrderAndSkipsHiddenOrUnrelatedEntries();
        missingModsDirectoryIsEmptyAndNonDirectoryFails();
        formatHelpersSanitizeIdsAndCachePaths();
    }

    void discoversExplodedAndArchivesInSortedOrderAndSkipsHiddenOrUnrelatedEntries() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeZip(mods.resolve("b_mod.mvmod"), "%s".formatted(descriptor("modvoxel.b", "B")), Map.of(
                    "classes.dex", dex("b-one")));
            writeExploded(mods.resolve("a_mod"), descriptor("modvoxel.a", "A"), Map.of(
                    "classes2.dex", dex("a-two"),
                    "classes.dex", dex("a-one")));
            Files.writeString(mods.resolve("notes.txt"), "ignored", StandardCharsets.UTF_8);
            Files.writeString(mods.resolve(".hidden.mvmod"), "not a zip", StandardCharsets.UTF_8);
            writeExploded(mods.resolve(".hidden_dir"), "{ broken", Map.of("classes.dex", dex("hidden")));

            AndroidModPackageScanner scanner = new AndroidModPackageScanner();
            List<InspectedModPackage> packages = scanner.scan(mods, Set.of("modvoxel.base"));
            assertEquals(2, packages.size());
            assertEquals("a_mod", packages.get(0).packageName());
            assertEquals("modvoxel.a", packages.get(0).descriptor().id());
            assertFalse(packages.get(0).archive());
            assertEquals(List.of("classes.dex", "classes2.dex"), packages.get(0).dexFileNames());
            assertEquals("b_mod.mvmod", packages.get(1).packageName());
            assertEquals("modvoxel.b", packages.get(1).descriptor().id());
            assertTrue(packages.get(1).archive());
            assertEquals(List.of("classes.dex"), packages.get(1).dexFileNames());
            for (InspectedModPackage pkg : packages) {
                assertTrue(ModPackageFormat.isFingerprint(pkg.fingerprint()));
                assertEquals(ModPackageFormat.fingerprintDirectoryName(
                        pkg.descriptor().id(), pkg.fingerprint()), ModPackageFormat.fingerprintDirectoryName(
                        pkg.descriptor().id(), pkg.fingerprint()));
            }
            List<InspectedModPackage> second = scanner.scan(mods, Set.of("modvoxel.base"));
            assertEquals(packages, second);
        }
    }

    @Test
    void rejectsInvalidDescriptorsUnsafeEntriesAndDuplicateIds() throws IOException {
        rejectsMissingFilesAndInvalidDescriptors();
        rejectsUnexpectedEntriesZipTraversalAndInvalidZipArchives();
        rejectsDuplicateIdsAndBundledBaseCollision();
    }

    void rejectsMissingFilesAndInvalidDescriptors() throws IOException {
        AndroidModPackageScanner scanner = new AndroidModPackageScanner();
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeExploded(mods.resolve("bad_json"), "{ not json", Map.of("classes.dex", dex("x")));
            AndroidModLoadException badJson = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(mods));
            assertTrue(badJson.getMessage().contains("bad_json"));
            assertTrue(badJson.getMessage().contains("invalid descriptor"));
        }
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeExploded(mods.resolve("unknown_field"),
                    descriptor("modvoxel.bad", "Bad").replace("\"optionalDependencies\":[]", "\"unknown\":1"),
                    Map.of("classes.dex", dex("x")));
            AndroidModLoadException unknownField = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(mods));
            assertTrue(unknownField.getMessage().contains("unknown_field"));
            assertTrue(unknownField.getMessage().contains("unknown"));
        }
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeExploded(mods.resolve("no_descriptor"), null, Map.of("classes.dex", dex("x")));
            AndroidModLoadException missing = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(mods));
            assertTrue(missing.getMessage().contains("no_descriptor"));
            assertTrue(missing.getMessage().contains("missing modvoxel.mod.json"));
        }
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeExploded(mods.resolve("no_dex"), descriptor("modvoxel.nodex", "NoDex"), Map.of());
            AndroidModLoadException missingDex = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(mods));
            assertTrue(missingDex.getMessage().contains("no_dex"));
            assertTrue(missingDex.getMessage().contains("missing classes.dex"));
        }
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeZip(mods.resolve("missing_dex.mvmod"),
                    descriptor("modvoxel.zipnodex", "ZipNoDex"), Map.of());
            AndroidModLoadException missingDex = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(mods));
            assertTrue(missingDex.getMessage().contains("missing_dex.mvmod"));
            assertTrue(missingDex.getMessage().contains("missing classes.dex"));
        }
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeExploded(mods.resolve("empty_dex"), descriptor("modvoxel.empty", "Empty"),
                    Map.of("classes.dex", new byte[0]));
            AndroidModLoadException failure = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(mods));
            assertTrue(failure.getMessage().contains("empty_dex"));
            assertTrue(failure.getMessage().contains("empty"));
        }
    }

    void rejectsUnexpectedEntriesZipTraversalAndInvalidZipArchives() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeZip(mods.resolve("traversal.mvmod"), descriptor("modvoxel.t", "T"), Map.of(
                    "classes.dex", dex("x"),
                    "../escape.dex", dex("bad")));
            AndroidModPackageScanner scanner = new AndroidModPackageScanner();
            AndroidModLoadException traversal = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(mods));
            assertTrue(traversal.getMessage().contains("traversal.mvmod"));
            assertTrue(traversal.getMessage().contains("paths and traversal"));

            try (Workspace other = Workspace.create()) {
                Path zips = other.root.resolve("mods");
                Files.createDirectories(zips);
                writeZip(zips.resolve("nested.mvmod"), descriptor("modvoxel.n", "N"), Map.of(
                        "classes.dex", dex("x"),
                        "sub/classes.dex", dex("bad")));
                AndroidModLoadException failure = assertThrows(
                        AndroidModLoadException.class, () -> scanner.scan(zips));
                assertTrue(failure.getMessage().contains("nested.mvmod"));
                assertTrue(failure.getMessage().contains("paths and traversal"));
            }
            try (Workspace other = Workspace.create()) {
                Path zips = other.root.resolve("mods");
                Files.createDirectories(zips);
                writeZip(zips.resolve("extra.mvmod"), descriptor("modvoxel.e", "E"), Map.of(
                        "classes.dex", dex("x"),
                        "notes.txt", "nope".getBytes(StandardCharsets.UTF_8)));
                AndroidModLoadException failure = assertThrows(
                        AndroidModLoadException.class, () -> scanner.scan(zips));
                assertTrue(failure.getMessage().contains("extra.mvmod"));
                assertTrue(failure.getMessage().contains("unexpected entry"));
            }
            try (Workspace other = Workspace.create()) {
                Path dirs = other.root.resolve("mods");
                Files.createDirectories(dirs);
                writeExploded(dirs.resolve("dir_extra"), descriptor("modvoxel.de", "DE"),
                        Map.of("classes.dex", dex("x"), "extra.bin", dex("bad")));
                AndroidModLoadException failure = assertThrows(
                        AndroidModLoadException.class, () -> scanner.scan(dirs));
                assertTrue(failure.getMessage().contains("dir_extra"));
                assertTrue(failure.getMessage().contains("unexpected entry"));
            }
            try (Workspace other = Workspace.create()) {
                Path zips = other.root.resolve("mods");
                Files.createDirectories(zips);
                Files.writeString(zips.resolve("broken.mvmod"), "not a zip", StandardCharsets.UTF_8);
                AndroidModLoadException failure = assertThrows(
                        AndroidModLoadException.class, () -> scanner.scan(zips));
                assertTrue(failure.getMessage().contains("broken.mvmod"));
                assertTrue(failure.getMessage().contains("invalid ZIP"));
            }
            try (Workspace other = Workspace.create()) {
                Path dirs = other.root.resolve("mods");
                Files.createDirectories(dirs);
                Path packageDir = dirs.resolve("with_subdir");
                writeExploded(packageDir, descriptor("modvoxel.sub", "Sub"), Map.of("classes.dex", dex("x")));
                Files.createDirectories(packageDir.resolve("nested"));
                AndroidModLoadException failure = assertThrows(
                        AndroidModLoadException.class, () -> scanner.scan(dirs));
                assertTrue(failure.getMessage().contains("with_subdir"));
                assertTrue(failure.getMessage().contains("unexpected entry"));
            }
        }
    }

    @Test
    void enforcesDexNamingCountsAndSizeLimits() throws IOException {
        rejectsUnsupportedDexNamingAndExcessDexCounts();
        enforcesTotalSizeAndDescriptorSizeLimits();
    }

    void rejectsUnsupportedDexNamingAndExcessDexCounts() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeExploded(mods.resolve("bad_dex_name"), descriptor("modvoxel.baddex", "BadDex"),
                    Map.of("classes.dex", dex("x"), "classesx.dex", dex("bad")));
            AndroidModPackageScanner scanner = new AndroidModPackageScanner();
            AndroidModLoadException failure = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(mods));
            assertTrue(failure.getMessage().contains("bad_dex_name"));
            assertTrue(failure.getMessage().contains("classesx.dex"));

            try (Workspace other = Workspace.create()) {
                Path zips = other.root.resolve("mods");
                Files.createDirectories(zips);
                writeZip(zips.resolve("overflow.mvmod"), descriptor("modvoxel.overflow", "Overflow"), Map.of(
                        "classes.dex", dex("x"),
                        "classes999999999999999999999999.dex", dex("too-big")));
                AndroidModLoadException overflow = assertThrows(
                        AndroidModLoadException.class, () -> scanner.scan(zips));
                assertTrue(overflow.getMessage().contains("overflow.mvmod"));
                assertTrue(overflow.getMessage().contains("unsupported dex"));
            }
            try (Workspace other = Workspace.create()) {
                Path dirs = other.root.resolve("mods");
                Files.createDirectories(dirs);
                Map<String, byte[]> seventeen = new LinkedHashMap<>();
                seventeen.put("classes.dex", dex("0"));
                for (int index = 2; index <= 17; index++) {
                    seventeen.put("classes" + index + ".dex", dex("dex-" + index));
                }
                writeExploded(dirs.resolve("many_dex"), descriptor("modvoxel.many", "Many"), seventeen);
                AndroidModLoadException tooMany = assertThrows(
                        AndroidModLoadException.class, () -> scanner.scan(dirs));
                assertTrue(tooMany.getMessage().contains("many_dex"));
                assertTrue(tooMany.getMessage().contains("too many dex files"));
            }
            try (Workspace other = Workspace.create()) {
                Path dirs = other.root.resolve("mods");
                Files.createDirectories(dirs);
                writeExploded(dirs.resolve("three_dex"), descriptor("modvoxel.three", "Three"), Map.of(
                        "classes.dex", dex("0"),
                        "classes2.dex", dex("1"),
                        "classes3.dex", dex("2")));
                AndroidModPackageScanner limited = new AndroidModPackageScanner(
                        new ModPackageLimits(1024, 2, 512));
                AndroidModLoadException tooMany = assertThrows(
                        AndroidModLoadException.class, () -> limited.scan(dirs));
                assertTrue(tooMany.getMessage().contains("too many dex files"));
                assertTrue(tooMany.getMessage().contains("maximum is 2"));
            }
        }
    }

    void enforcesTotalSizeAndDescriptorSizeLimits() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeExploded(mods.resolve("too_big"), descriptor("modvoxel.big", "Big"),
                    Map.of("classes.dex", dex("x".repeat(300))));
            AndroidModPackageScanner descriptorTooLarge = new AndroidModPackageScanner(
                    new ModPackageLimits(32, 4, 32));
            AndroidModLoadException tooLargeDescriptor = assertThrows(
                    AndroidModLoadException.class, () -> descriptorTooLarge.scan(mods));
            assertTrue(tooLargeDescriptor.getMessage().contains("descriptor exceeds limit"));

            AndroidModPackageScanner descriptorOk = new AndroidModPackageScanner(
                    new ModPackageLimits(350, 4, 350));
            AndroidModLoadException totalTooLarge = assertThrows(
                    AndroidModLoadException.class, () -> descriptorOk.scan(mods));
            assertTrue(totalTooLarge.getMessage().contains("uncompressed size exceeds limit"));
        }
    }

    void rejectsDuplicateIdsAndBundledBaseCollision() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeExploded(mods.resolve("one"), descriptor("modvoxel.dup", "One"), Map.of("classes.dex", dex("1")));
            writeZip(mods.resolve("two.mvmod"), descriptor("modvoxel.dup", "Two"), Map.of("classes.dex", dex("2")));
            AndroidModPackageScanner scanner = new AndroidModPackageScanner();
            AndroidModLoadException duplicate = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(mods));
            assertTrue(duplicate.getMessage().contains("Duplicate mod id 'modvoxel.dup'"));
            assertTrue(duplicate.getMessage().contains("two.mvmod"));
            assertTrue(duplicate.getMessage().contains("one"));
        }
        try (Workspace workspace = Workspace.create()) {
            Path mods = workspace.root.resolve("mods");
            Files.createDirectories(mods);
            writeExploded(mods.resolve("fake_base"), descriptor("modvoxel.base", "Fake Base"),
                    Map.of("classes.dex", dex("1")));
            AndroidModPackageScanner scanner = new AndroidModPackageScanner();
            AndroidModLoadException reserved = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(mods, Set.of("modvoxel.base")));
            assertTrue(reserved.getMessage().contains("modvoxel.base"));
            assertTrue(reserved.getMessage().contains("reserved by a bundled mod"));
        }
    }

    void missingModsDirectoryIsEmptyAndNonDirectoryFails() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            AndroidModPackageScanner scanner = new AndroidModPackageScanner();
            assertTrue(scanner.scan(workspace.root.resolve("missing")).isEmpty());
            Path file = workspace.root.resolve("not-a-dir");
            Files.writeString(file, "x", StandardCharsets.UTF_8);
            AndroidModLoadException failure = assertThrows(
                    AndroidModLoadException.class, () -> scanner.scan(file));
            assertTrue(failure.getMessage().contains("not a directory"));
        }
    }

    void formatHelpersSanitizeIdsAndCachePaths() {
        assertEquals("modvoxel_sample", ModPackageFormat.sanitizeId("modvoxel.sample"));
        assertEquals("___evil_mod", ModPackageFormat.sanitizeId("../Evil:mod"));
        assertEquals("mod", ModPackageFormat.sanitizeId(""));
        String safe = ModPackageFormat.sanitizeId("../../bad id");
        assertFalse(safe.contains("/"));
        assertFalse(safe.contains("\\"));
        assertFalse(safe.contains("."));

        assertEquals(1, ModPackageFormat.dexIndex("classes.dex"));
        assertEquals(2, ModPackageFormat.dexIndex("classes2.dex"));
        assertEquals(10, ModPackageFormat.dexIndex("classes10.dex"));
        assertThrows(IllegalArgumentException.class, () -> ModPackageFormat.dexIndex("classesx.dex"));
        assertThrows(IllegalArgumentException.class, () -> ModPackageFormat.dexIndex("classes99999999999999999999.dex"));

        String fingerprint = "a".repeat(64);
        assertTrue(ModPackageFormat.isFingerprint(fingerprint));
        assertFalse(ModPackageFormat.isFingerprint("A".repeat(64)));
        String directoryName = ModPackageFormat.fingerprintDirectoryName("modvoxel.sample", fingerprint);
        assertEquals("modvoxel_sample-" + fingerprint, directoryName);
        assertThrows(IllegalArgumentException.class,
                () -> ModPackageFormat.fingerprintDirectoryName("modvoxel.sample", "short"));
        assertTrue(ModPackageFormat.isVersionDirectoryFor(directoryName, "modvoxel.sample"));
        assertFalse(ModPackageFormat.isVersionDirectoryFor(directoryName, "modvoxel"));
        String other = ModPackageFormat.fingerprintDirectoryName("a-b", fingerprint);
        assertFalse(ModPackageFormat.isVersionDirectoryFor(other, "a"));
    }

    private static String descriptor(String id, String name) {
        return "{\"schemaVersion\":1,\"id\":\"" + id + "\",\"name\":\"" + name
                + "\",\"version\":\"1.0.0\",\"description\":\"test mod\","
                + "\"entrypoints\":[\"test.Entry\"],\"dependencies\":[],\"optionalDependencies\":[]}";
    }

    private static byte[] dex(String label) {
        return ("dex\n035\u0000" + label).getBytes(StandardCharsets.ISO_8859_1);
    }

    private static void writeExploded(Path directory, String descriptorJson, Map<String, byte[]> files)
            throws IOException {
        Files.createDirectories(directory);
        if (descriptorJson != null) {
            Files.writeString(directory.resolve("modvoxel.mod.json"), descriptorJson, StandardCharsets.UTF_8);
        }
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
