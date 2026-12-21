package dev.modvoxel.android.mods;

import java.util.Objects;

/**
 * 运行时模组包内的一个 DEX 条目的元数据。
 *
 * @param name 根条目名称匹配 {@code classes[0-9]*.dex}
 * @param uncompressedSize 精确的未压缩字节大小
 * @param sha256 DEX 字节的小写十六进制 SHA-256
 */
public record DexFileInfo(String name, long uncompressedSize, String sha256) {

    public DexFileInfo {
        Objects.requireNonNull(name, "name");
        if (!ModPackageFormat.isDexName(name)) {
            throw new IllegalArgumentException("Unsupported dex entry name '" + name + "'");
        }
        if (uncompressedSize < 0) {
            throw new IllegalArgumentException("Dex size must not be negative");
        }
        if (!ModPackageFormat.isFingerprint(sha256)) {
            throw new IllegalArgumentException("Dex sha256 must be 64 lower-case hex characters");
        }
    }
}
