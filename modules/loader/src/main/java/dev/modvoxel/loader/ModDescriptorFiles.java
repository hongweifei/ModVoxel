package dev.modvoxel.loader;

import dev.modvoxel.api.mod.ModDescriptor;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * 从展开的目录或 jar 存档中读取并解析 {@code modvoxel.mod.json}。
 */
final class ModDescriptorFiles {

    private static final long MAX_DESCRIPTOR_BYTES = 1_048_576L;

    private ModDescriptorFiles() {
    }

    static ModDescriptor readDirectory(Path root) {
        Path descriptorFile = root.resolve(DirectoryModLocator.DESCRIPTOR_NAME);
        String origin = "directory " + root.toAbsolutePath();
        return ModDescriptorParser.parse(readSmallFile(descriptorFile, origin), origin);
    }

    static ModDescriptor readArchive(Path jar) {
        String origin = "jar " + jar.toAbsolutePath();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry entry = zip.getEntry(DirectoryModLocator.DESCRIPTOR_NAME);
            if (entry == null || entry.isDirectory()) {
                throw new ModLoadException(
                        "Mod archive " + jar.toAbsolutePath() + " does not contain "
                                + DirectoryModLocator.DESCRIPTOR_NAME + " at its root");
            }
            if (entry.getSize() > MAX_DESCRIPTOR_BYTES) {
                throw new ModLoadException(
                        "Descriptor in " + jar.toAbsolutePath() + " exceeds " + MAX_DESCRIPTOR_BYTES + " bytes");
            }
            String json;
            try (InputStream input = zip.getInputStream(entry)) {
                json = readLimitedUtf8(input, MAX_DESCRIPTOR_BYTES, origin);
            }
            return ModDescriptorParser.parse(json, origin);
        } catch (ZipException invalidZip) {
            throw new ModLoadException(
                    "Invalid mod archive " + jar.toAbsolutePath() + ": " + invalidZip.getMessage(), invalidZip);
        } catch (IOException failure) {
            throw new ModLoadException("Failed to read mod archive " + jar.toAbsolutePath(), failure);
        }
    }

    private static String readSmallFile(Path file, String origin) {
        try (InputStream input = Files.newInputStream(file)) {
            return readLimitedUtf8(input, MAX_DESCRIPTOR_BYTES, origin);
        } catch (IOException failure) {
            throw new ModLoadException("Failed to read descriptor " + file.toAbsolutePath(), failure);
        }
    }

    private static String readLimitedUtf8(InputStream input, long limit, String origin) {
        try {
            byte[] bytes = input.readNBytes((int) limit + 1);
            if (bytes.length > limit) {
                throw new ModLoadException("Descriptor for " + origin + " exceeds " + limit + " bytes");
            }
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new ModLoadException("Failed to read descriptor for " + origin, failure);
        }
    }
}
