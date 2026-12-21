package dev.modvoxel.android.mods;

import dev.modvoxel.api.mod.ModDescriptor;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * 适用于 Android 运行时模组包的确定性扫描器/验证器。
 *
 * <p>扫描按名称排序的模组目录的直接子目录，跳过隐藏条目和非 {@code .mvmod} 常规文件。非隐藏目录被视为分解包，并且必须包含严格的根级别布局。验证是快速失败的：格式错误的包会抛出 {@link AndroidModLoadException}
 * 命名包和原因；无效的包永远不会被默默地忽略。</p>
 */
public final class AndroidModPackageScanner {

    private final ModPackageLimits limits;
    private final ModPackageDescriptorCodec descriptors;

    public AndroidModPackageScanner() {
        this(ModPackageLimits.DEFAULT);
    }

    public AndroidModPackageScanner(ModPackageLimits limits) {
        this.limits = Objects.requireNonNull(limits, "limits");
        this.descriptors = new ModPackageDescriptorCodec(limits);
    }

    /** 扫描没有保留模组 id 的包。 */
    public List<InspectedModPackage> scan(Path modsDirectory) {
        return scan(modsDirectory, Set.of());
    }

    /**
     * 扫描并验证包，拒绝 {@code reservedModIds} 中的 id（例如捆绑的基本模组 id）以及运行时包中的重复 id。
     */
    public List<InspectedModPackage> scan(Path modsDirectory, java.util.Collection<String> reservedModIds) {
        Objects.requireNonNull(modsDirectory, "modsDirectory");
        Objects.requireNonNull(reservedModIds, "reservedModIds");
        Set<String> reserved = new HashSet<>();
        for (String id : reservedModIds) {
            reserved.add(Objects.requireNonNull(id, "reservedModIds must not contain null"));
        }
        Path directory = modsDirectory.toAbsolutePath().normalize();
        if (!Files.exists(directory)) {
            return List.of();
        }
        if (!Files.isDirectory(directory)) {
            throw new AndroidModLoadException("Mods path is not a directory: " + directory);
        }
        List<Path> children = new ArrayList<>();
        try (Stream<Path> stream = Files.list(directory)) {
            stream.sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .forEach(children::add);
        } catch (IOException failure) {
            throw new AndroidModLoadException(
                    "Failed to list mods directory " + directory + ": " + ModPackageErrors.describe(failure), failure);
        }
        List<InspectedModPackage> packages = new ArrayList<>();
        Map<String, InspectedModPackage> seenIds = new HashMap<>();
        for (Path child : children) {
            String name = child.getFileName().toString();
            if (name.startsWith(".")) {
                continue;
            }
            if (Files.isSymbolicLink(child)) {
                throw new AndroidModLoadException(
                        "Symbolic links are not allowed in mods directory: " + child);
            }
            InspectedModPackage inspected;
            if (Files.isDirectory(child)) {
                inspected = inspectDirectory(child, name);
            } else if (Files.isRegularFile(child)) {
                if (!name.endsWith(ModPackageFormat.ARCHIVE_EXTENSION)) {
                    continue;
                }
                inspected = inspectArchive(child, name);
            } else {
                continue;
            }
            String id = inspected.descriptor().id();
            if (reserved.contains(id)) {
                throw new AndroidModLoadException(
                        "Duplicate mod id '" + id + "' in package '" + name + "' (" + child
                                + "): id is reserved by a bundled mod");
            }
            InspectedModPackage previous = seenIds.putIfAbsent(id, inspected);
            if (previous != null) {
                throw new AndroidModLoadException(
                        "Duplicate mod id '" + id + "' in package '" + name + "' (" + child
                                + "): already provided by package '" + previous.packageName()
                                + "' (" + previous.sourcePath() + ")");
            }
            packages.add(inspected);
        }
        return List.copyOf(packages);
    }

    private InspectedModPackage inspectDirectory(Path directory, String packageName) {
        List<Path> children = new ArrayList<>();
        try (Stream<Path> stream = Files.list(directory)) {
            stream.sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .forEach(children::add);
        } catch (IOException failure) {
            throw new AndroidModLoadException(
                    ModPackageErrors.packageError(
                        packageName, directory,
                        "failed to list directory: " + ModPackageErrors.describe(failure)),
                    failure);
        }
        Path descriptorFile = null;
        List<Path> dexPaths = new ArrayList<>();
        for (Path child : children) {
            String name = child.getFileName().toString();
            if (Files.isSymbolicLink(child)) {
                throw new AndroidModLoadException(
                        ModPackageErrors.packageError(
                                packageName, directory,
                                "symbolic link entry '" + name + "' is not allowed"));
            }
            if (!ModPackageFormat.isAllowedEntryName(name)) {
                throw new AndroidModLoadException(
                        ModPackageErrors.packageError(packageName, directory, unexpectedEntryReason(name)));
            }
            if (!Files.isRegularFile(child, LinkOption.NOFOLLOW_LINKS)) {
                throw new AndroidModLoadException(ModPackageErrors.packageError(
                        packageName, directory, "entry '" + name + "' is not a regular file"));
            }
            if (ModPackageFormat.DESCRIPTOR_NAME.equals(name)) {
                descriptorFile = child;
            } else {
                validateDexName(name, packageName, directory);
                dexPaths.add(child);
                if (dexPaths.size() > limits.maxDexFiles()) {
                    throw new AndroidModLoadException(ModPackageErrors.packageError(
                            packageName,
                            directory,
                            "too many dex files (" + dexPaths.size() + "); maximum is " + limits.maxDexFiles()));
                }
            }
        }
        if (descriptorFile == null) {
            throw new AndroidModLoadException(
                    ModPackageErrors.packageError(
                        packageName, directory, "missing " + ModPackageFormat.DESCRIPTOR_NAME));
        }
        if (dexPaths.isEmpty()) {
            throw new AndroidModLoadException(
                    ModPackageErrors.packageError(packageName, directory, "missing classes.dex"));
        }
        dexPaths.sort(Comparator
                .comparingInt((Path path) -> ModPackageFormat.dexIndex(path.getFileName().toString()))
                .thenComparing(path -> path.getFileName().toString()));

        byte[] descriptorBytes;
        try (InputStream input = Files.newInputStream(descriptorFile)) {
            descriptorBytes = descriptors.readDescriptor(input, packageName, directory);
        } catch (IOException failure) {
            throw new AndroidModLoadException(
                    ModPackageErrors.packageError(
                            packageName, directory,
                            "failed to read descriptor: " + ModPackageErrors.describe(failure)),
                    failure);
        }
        ModDescriptor descriptor = descriptors.parseDescriptor(descriptorBytes, packageName, directory);
        long totalBytes = descriptorBytes.length;
        if (totalBytes > limits.maxTotalUncompressedBytes()) {
            throw new AndroidModLoadException(ModPackageErrors.packageError(
                    packageName, directory,
                    "uncompressed size exceeds limit of " + limits.maxTotalUncompressedBytes() + " bytes"));
        }
        List<DexFileInfo> dexFiles = new ArrayList<>();
        for (Path dexPath : dexPaths) {
            String name = dexPath.getFileName().toString();
            FileDigest digest;
            try (InputStream input = Files.newInputStream(dexPath)) {
                digest = digestStream(
                        input,
                        limits.maxTotalUncompressedBytes() - totalBytes,
                        packageName,
                        directory,
                        name);
            } catch (IOException failure) {
                throw new AndroidModLoadException(
                        ModPackageErrors.packageError(
                                packageName, directory,
                                "failed to read dex '" + name + "': " + ModPackageErrors.describe(failure)),
                        failure);
            }
            if (digest.size == 0L) {
                throw new AndroidModLoadException(
                        ModPackageErrors.packageError(packageName, directory, "dex entry '" + name + "' is empty"));
            }
            totalBytes += digest.size;
            dexFiles.add(new DexFileInfo(name, digest.size, digest.sha256));
        }
        String fingerprint = ModPackageDescriptorCodec.fingerprint(descriptorBytes, dexFiles);
        return new InspectedModPackage(
                packageName,
                directory.toAbsolutePath().normalize(),
                false,
                descriptor,
                dexFiles,
                fingerprint);
    }

    private InspectedModPackage inspectArchive(Path archive, String packageName) {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            ZipEntry descriptorEntry = null;
            List<ZipEntry> dexEntries = new ArrayList<>();
            Set<String> seenNames = new HashSet<>();
            Enumeration<? extends ZipEntry> enumeration = zip.entries();
            while (enumeration.hasMoreElements()) {
                ZipEntry entry = enumeration.nextElement();
                String name = entry.getName();
                if (name == null || name.isEmpty() || !ModPackageFormat.isAllowedEntryName(name)) {
                    throw new AndroidModLoadException(
                            ModPackageErrors.packageError(packageName, archive, unexpectedEntryReason(name)));
                }
                if (entry.isDirectory()) {
                    throw new AndroidModLoadException(ModPackageErrors.packageError(
                            packageName, archive, "directory entries are not allowed: '" + name + "'"));
                }
                if (!seenNames.add(name)) {
                    throw new AndroidModLoadException(
                            ModPackageErrors.packageError(packageName, archive, "duplicate entry '" + name + "'"));
                }
                if (ModPackageFormat.DESCRIPTOR_NAME.equals(name)) {
                    descriptorEntry = entry;
                } else {
                    validateDexName(name, packageName, archive);
                    dexEntries.add(entry);
                    if (dexEntries.size() > limits.maxDexFiles()) {
                    throw new AndroidModLoadException(ModPackageErrors.packageError(
                            packageName,
                            archive,
                            "too many dex files (" + dexEntries.size() + "); maximum is " + limits.maxDexFiles()));
                    }
                }
                long declaredSize = entry.getSize();
                if (declaredSize > limits.maxTotalUncompressedBytes()) {
                    throw new AndroidModLoadException(ModPackageErrors.packageError(
                            packageName, archive,
                            "entry '" + name + "' uncompressed size exceeds limit of "
                                    + limits.maxTotalUncompressedBytes() + " bytes"));
                }
                if (declaredSize >= 0
                        && ModPackageFormat.DESCRIPTOR_NAME.equals(name)
                        && declaredSize > limits.maxDescriptorBytes()) {
                    throw new AndroidModLoadException(ModPackageErrors.packageError(
                            packageName, archive,
                            "descriptor exceeds limit of " + limits.maxDescriptorBytes() + " bytes"));
                }
            }
            if (descriptorEntry == null) {
                throw new AndroidModLoadException(
                        ModPackageErrors.packageError(
                        packageName, archive, "missing " + ModPackageFormat.DESCRIPTOR_NAME));
            }
            if (dexEntries.isEmpty()) {
                throw new AndroidModLoadException(
                        ModPackageErrors.packageError(packageName, archive, "missing classes.dex"));
            }
            dexEntries.sort(Comparator
                    .comparingInt((ZipEntry entry) -> ModPackageFormat.dexIndex(entry.getName()))
                    .thenComparing(ZipEntry::getName));

            byte[] descriptorBytes;
            try (InputStream input = zip.getInputStream(descriptorEntry)) {
                descriptorBytes = descriptors.readDescriptor(input, packageName, archive);
            }
            ModDescriptor descriptor = descriptors.parseDescriptor(descriptorBytes, packageName, archive);
            long totalBytes = descriptorBytes.length;
            if (totalBytes > limits.maxTotalUncompressedBytes()) {
                throw new AndroidModLoadException(ModPackageErrors.packageError(
                        packageName, archive,
                        "uncompressed size exceeds limit of " + limits.maxTotalUncompressedBytes() + " bytes"));
            }
            List<DexFileInfo> dexFiles = new ArrayList<>();
            for (ZipEntry entry : dexEntries) {
                String name = entry.getName();
                FileDigest digest;
                try (InputStream input = zip.getInputStream(entry)) {
                    digest = digestStream(
                            input,
                            limits.maxTotalUncompressedBytes() - totalBytes,
                            packageName,
                            archive,
                            name);
                }
                if (digest.size == 0L) {
                    throw new AndroidModLoadException(ModPackageErrors.packageError(
                            packageName, archive, "dex entry '" + name + "' is empty"));
                }
                totalBytes += digest.size;
                dexFiles.add(new DexFileInfo(name, digest.size, digest.sha256));
            }
            String fingerprint = ModPackageDescriptorCodec.fingerprint(descriptorBytes, dexFiles);
            return new InspectedModPackage(
                    packageName,
                    archive.toAbsolutePath().normalize(),
                    true,
                    descriptor,
                    dexFiles,
                    fingerprint);
        } catch (AndroidModLoadException failure) {
            throw failure;
        } catch (ZipException failure) {
            throw new AndroidModLoadException(
                    ModPackageErrors.packageError(
                            packageName, archive,
                            "invalid ZIP archive: " + ModPackageErrors.describe(failure)),
                    failure);
        } catch (IOException failure) {
            throw new AndroidModLoadException(
                    ModPackageErrors.packageError(
                            packageName, archive,
                            "failed to read archive: " + ModPackageErrors.describe(failure)),
                    failure);
        }
    }

    private FileDigest digestStream(
            InputStream input,
            long remainingTotalBytes,
            String packageName,
            Path source,
            String entryName) throws IOException {
        var digest = ModPackageHashing.sha256();
        byte[] buffer = new byte[8192];
        long total = 0L;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > remainingTotalBytes) {
                throw new AndroidModLoadException(ModPackageErrors.packageError(
                        packageName, source,
                        "uncompressed size exceeds limit of "
                                + limits.maxTotalUncompressedBytes() + " bytes (entry '" + entryName + "')"));
            }
            digest.update(buffer, 0, read);
        }
        return new FileDigest(total, ModPackageHashing.hex(digest.digest()));
    }

    private void validateDexName(String name, String packageName, Path source) {
        if (!ModPackageFormat.isDexName(name)) {
            throw new AndroidModLoadException(
                    ModPackageErrors.packageError(packageName, source, unexpectedEntryReason(name)));
        }
        try {
            ModPackageFormat.dexIndex(name);
        } catch (IllegalArgumentException invalid) {
            throw new AndroidModLoadException(
                    ModPackageErrors.packageError(
                            packageName, source, "unsupported dex entry name '" + name + "'"),
                    invalid);
        }
    }

    private static String unexpectedEntryReason(String name) {
        if (name == null || name.isEmpty()) {
            return "empty entry name is not allowed";
        }
        if (name.contains("/") || name.contains("\\") || name.contains("..")) {
            return "entry '" + name + "' is not allowed (paths and traversal are forbidden; "
                    + "only root-level " + ModPackageFormat.DESCRIPTOR_NAME + " and classes*.dex are allowed)";
        }
        return "unexpected entry '" + name + "' (only root-level "
                + ModPackageFormat.DESCRIPTOR_NAME + " and classes*.dex are allowed)";
    }

    private record FileDigest(long size, String sha256) {
    }
}
