package dev.modvoxel.android.mods;

import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.loader.ModDescriptorParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.zip.ZipEntry;

/** 读取、验证运行时模组包的根描述符并对其进行指纹识别。 */
final class ModPackageDescriptorCodec {

    private static final int BUFFER_SIZE = 4096;

    private final ModPackageLimits limits;

    ModPackageDescriptorCodec(ModPackageLimits limits) {
        this.limits = Objects.requireNonNull(limits, "limits");
    }

    byte[] readDescriptor(InputStream input, String packageName, Path source) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[BUFFER_SIZE];
        long total = 0L;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > limits.maxDescriptorBytes()) {
                throw new AndroidModLoadException(ModPackageErrors.packageError(
                        packageName, source,
                        "descriptor exceeds limit of " + limits.maxDescriptorBytes() + " bytes"));
            }
            if (total > limits.maxTotalUncompressedBytes()) {
                throw new AndroidModLoadException(ModPackageErrors.packageError(
                        packageName, source,
                        "uncompressed size exceeds limit of " + limits.maxTotalUncompressedBytes() + " bytes"));
            }
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    ModDescriptor parseDescriptor(byte[] descriptorBytes, String packageName, Path source) {
        String json = new String(descriptorBytes, StandardCharsets.UTF_8);
        try {
            return ModDescriptorParser.parse(json, "mod package " + packageName + " (" + source + ")");
        } catch (RuntimeException failure) {
            throw new AndroidModLoadException(
                    ModPackageErrors.packageError(
                            packageName, source,
                            "invalid descriptor: " + ModPackageErrors.describe(failure)),
                    failure);
        }
    }

    static String fingerprint(byte[] descriptorBytes, List<DexFileInfo> dexFiles) {
        var digest = ModPackageHashing.sha256();
        digest.update(longBytes(descriptorBytes.length));
        digest.update(descriptorBytes);
        for (DexFileInfo dex : dexFiles) {
            byte[] name = dex.name().getBytes(StandardCharsets.UTF_8);
            digest.update(longBytes(name.length));
            digest.update(name);
            digest.update(longBytes(dex.uncompressedSize()));
            digest.update(dex.sha256().getBytes(StandardCharsets.US_ASCII));
        }
        return ModPackageHashing.hex(digest.digest());
    }

    private static byte[] longBytes(long value) {
        byte[] bytes = new byte[8];
        for (int index = 7; index >= 0; index--) {
            bytes[index] = (byte) (value & 0xFFL);
            value >>>= 8;
        }
        return bytes;
    }
}
