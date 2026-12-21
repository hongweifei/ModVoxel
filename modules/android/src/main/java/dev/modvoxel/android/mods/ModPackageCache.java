package dev.modvoxel.android.mods;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * 将经过验证的运行时模组打包到 {@code codeCacheDir/mods/<sanitized-id>-<fingerprint>/classes*.dex} 下稳定的 DEX 缓存。现有匹配缓存被重用；更改的包暂存在临时目录中，根据扫描摘要进行验证，并在删除相同模组 id 的过时版本之前交换到位。
 */
public final class ModPackageCache {

    /** 缓存根目录内隐藏暂存目录的前缀。 */
    public static final String STAGING_PREFIX = ".staging-";
    /** 替换现有版本时隐藏备份目录的前缀。 */
    public static final String STALE_PREFIX = ".stale-";

    private ModPackageCache() {
    }

    /** 返回 {@code cacheRoot} 下包的稳定缓存目录。 */
    public static Path cacheDirectory(Path cacheRoot, InspectedModPackage pkg) {
        Objects.requireNonNull(cacheRoot, "cacheRoot");
        Objects.requireNonNull(pkg, "pkg");
        Path root = cacheRoot.toAbsolutePath().normalize();
        String name = ModPackageFormat.fingerprintDirectoryName(pkg.descriptor().id(), pkg.fingerprint());
        Path target = root.resolve(name).normalize();
        if (!root.equals(target.getParent())) {
            throw new IllegalArgumentException("Cache directory escapes cache root: " + target);
        }
        return target;
    }

    /**
     * 安装或重用包缓存目录并删除相同模组 id 的过时版本。返回包含 {@code classes*.dex} 的目录。
     */
    public static Path install(InspectedModPackage pkg, Path cacheRoot) throws IOException {
        Objects.requireNonNull(pkg, "pkg");
        Path root = cacheRoot.toAbsolutePath().normalize();
        Files.createDirectories(root);
        if (Files.isSymbolicLink(root)) {
            throw new IOException("Mod cache root must not be a symbolic link: " + root);
        }
        Path target = cacheDirectory(root, pkg);
        String targetName = target.getFileName().toString();
        if (isCacheValid(target, pkg)) {
            deleteStaleVersions(root, pkg.descriptor().id(), targetName);
            return target;
        }
        String safeId = ModPackageFormat.sanitizeId(pkg.descriptor().id());
        Path staging = Files.createTempDirectory(root, STAGING_PREFIX + safeId + "-");
        Path backup = null;
        try {
            copyDexFiles(pkg, staging);
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                backup = root.resolve(STALE_PREFIX + safeId + "-" + UUID.randomUUID());
                Files.move(target, backup, StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                try {
                    Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException | RuntimeException failure) {
                if (backup != null && Files.exists(backup, LinkOption.NOFOLLOW_LINKS)
                        && !Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                    try {
                        Files.move(backup, target, StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException restoreFailure) {
                        failure.addSuppressed(restoreFailure);
                    }
                }
                throw failure;
            }
            if (backup != null) {
                deleteRecursively(backup);
            }
            deleteStaleVersions(root, pkg.descriptor().id(), targetName);
            return target;
        } catch (IOException | RuntimeException failure) {
            try {
                deleteRecursively(staging);
            } catch (IOException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    /**
     * 删除 {@code root} 下匹配 {@code <sanitized-mod-id>-<64-hex>} 的版本目录（以及该 id 的临时暂存/备份目录），当非 null 时保留 {@code keepDirectoryName}。
     */
    public static void deleteStaleVersions(Path root, String modId, String keepDirectoryName) throws IOException {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(modId, "modId");
        Path absolute = root.toAbsolutePath().normalize();
        if (!Files.exists(absolute) || !Files.isDirectory(absolute)) {
            return;
        }
        String safeId = ModPackageFormat.sanitizeId(modId);
        String stagingPrefix = STAGING_PREFIX + safeId + "-";
        String stalePrefix = STALE_PREFIX + safeId + "-";
        List<Path> children = new ArrayList<>();
        try (Stream<Path> stream = Files.list(absolute)) {
            stream.forEach(children::add);
        }
        for (Path child : children) {
            String name = child.getFileName().toString();
            if (keepDirectoryName != null && name.equals(keepDirectoryName)) {
                continue;
            }
            boolean staleVersion = ModPackageFormat.isVersionDirectoryFor(name, modId);
            boolean temporary = name.startsWith(stagingPrefix) || name.startsWith(stalePrefix);
            if (!staleVersion && !temporary) {
                continue;
            }
            Path normalized = child.toAbsolutePath().normalize();
            if (!absolute.equals(normalized.getParent())) {
                continue;
            }
            deleteRecursively(normalized);
        }
    }

    private static boolean isCacheValid(Path target, InspectedModPackage pkg) {
        if (!Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(target)) {
            return false;
        }
        List<Path> children = new ArrayList<>();
        try (Stream<Path> stream = Files.list(target)) {
            stream.forEach(children::add);
        } catch (IOException failure) {
            return false;
        }
        Set<String> expectedNames = new HashSet<>();
        for (DexFileInfo dex : pkg.dexFiles()) {
            expectedNames.add(dex.name());
        }
        Set<String> actualNames = new HashSet<>();
        for (Path child : children) {
            String name = child.getFileName().toString();
            if ("oat".equals(name)
                    && Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS)
                    && !Files.isSymbolicLink(child)) {
                // 第一次使用 DexClassLoader 之后，ART 将其配置文件产物写入此处。
                continue;
            }
            if (!expectedNames.contains(name) || !actualNames.add(name)) {
                return false;
            }
            if (Files.isSymbolicLink(child) || !Files.isRegularFile(child, LinkOption.NOFOLLOW_LINKS)) {
                return false;
            }
            if (Files.isWritable(child)) {
                // Android 14+ 在 DexClassLoader 打开可写代码之前拒绝它；重建。
                return false;
            }
        }
        if (!actualNames.equals(expectedNames)) {
            return false;
        }
        for (DexFileInfo dex : pkg.dexFiles()) {
            Path file = target.resolve(dex.name());
            try {
                if (Files.size(file) != dex.uncompressedSize()) {
                    return false;
                }
                if (!dex.sha256().equals(ModPackageHashing.sha256File(file))) {
                    return false;
                }
            } catch (IOException failure) {
                return false;
            }
        }
        return true;
    }

    private static void copyDexFiles(InspectedModPackage pkg, Path staging) throws IOException {
        if (pkg.archive()) {
            try (ZipFile zip = new ZipFile(pkg.sourcePath().toFile())) {
                for (DexFileInfo info : pkg.dexFiles()) {
                    ZipEntry entry = zip.getEntry(info.name());
                    if (entry == null || entry.isDirectory()) {
                        throw new AndroidModLoadException(
                                "Mod package changed after scan: missing dex entry '" + info.name()
                                        + "' in " + pkg.packageName() + " (" + pkg.sourcePath() + ")");
                    }
                    try (InputStream input = zip.getInputStream(entry)) {
                        writeVerified(input, staging.resolve(info.name()), info, pkg);
                    }
                }
            } catch (ZipException failure) {
                throw new AndroidModLoadException(
                        "Mod package changed after scan: invalid ZIP archive " + pkg.packageName()
                                + " (" + pkg.sourcePath() + "): " + ModPackageErrors.describe(failure),
                        failure);
            }
        } else {
            for (DexFileInfo info : pkg.dexFiles()) {
                Path source = pkg.sourcePath().resolve(info.name());
                if (Files.isSymbolicLink(source) || !Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
                    throw new AndroidModLoadException(
                            "Mod package changed after scan: missing dex file '" + info.name()
                                    + "' in " + pkg.packageName() + " (" + pkg.sourcePath() + ")");
                }
                try (InputStream input = Files.newInputStream(source)) {
                    writeVerified(input, staging.resolve(info.name()), info, pkg);
                }
            }
        }
    }

    private static void writeVerified(
            InputStream input,
            Path outputFile,
            DexFileInfo info,
            InspectedModPackage pkg) throws IOException {
        MessageDigest digest = ModPackageHashing.sha256();
        long total = 0L;
        byte[] buffer = new byte[8192];
        try (OutputStream output = Files.newOutputStream(
                outputFile, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > info.uncompressedSize()) {
                    throw changedPackage(pkg, info, "size exceeds scanned size " + info.uncompressedSize());
                }
                digest.update(buffer, 0, read);
                output.write(buffer, 0, read);
            }
        }
        if (total != info.uncompressedSize()) {
            throw changedPackage(pkg, info, "size " + total + " differs from scanned size " + info.uncompressedSize());
        }
        String actualSha = ModPackageHashing.hex(digest.digest());
        if (!actualSha.equals(info.sha256())) {
            throw changedPackage(pkg, info, "sha256 differs from scanned content");
        }
        makeReadOnly(outputFile);
    }

    /**
     * Android 14+ 在 DexClassLoader 打开可写动态代码文件之前拒绝它们。提取的 DEX 文件在 POSIX 文件系统上设置为 0444，并通过其他平台上的 File 为只读。
     */
    private static void makeReadOnly(Path file) throws IOException {
        try {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("r--r--r--"));
        } catch (UnsupportedOperationException unsupported) {
            if (!file.toFile().setReadOnly() && Files.isWritable(file)) {
                throw new IOException("Failed to make extracted dex file read-only: " + file);
            }
        }
    }

    private static AndroidModLoadException changedPackage(InspectedModPackage pkg, DexFileInfo info, String reason) {
        return new AndroidModLoadException(
                "Mod package changed after scan: dex '" + info.name() + "' in " + pkg.packageName()
                        + " (" + pkg.sourcePath() + "): " + reason);
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        if (Files.isSymbolicLink(root) || !Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            Files.deleteIfExists(root);
            return;
        }
        List<Path> paths = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(root)) {
            stream.sorted(Comparator.reverseOrder()).forEach(paths::add);
        }
        for (Path path : paths) {
            if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                    && !Files.isSymbolicLink(path)
                    && !Files.isWritable(path)) {
                path.toFile().setWritable(true);
            }
            Files.deleteIfExists(path);
        }
    }

}
