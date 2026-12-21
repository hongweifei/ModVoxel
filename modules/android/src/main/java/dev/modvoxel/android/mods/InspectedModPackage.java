package dev.modvoxel.android.mods;

import dev.modvoxel.api.mod.ModDescriptor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 已验证 {@link AndroidModPackageScanner} 发现的运行时模组包。包含已解析的描述符、确定性 DEX 列表以及覆盖描述符和 DEX 内容的指纹。
 */
public record InspectedModPackage(
        String packageName,
        Path sourcePath,
        boolean archive,
        ModDescriptor descriptor,
        List<DexFileInfo> dexFiles,
        String fingerprint) {

    public InspectedModPackage {
        Objects.requireNonNull(packageName, "packageName");
        if (packageName.trim().isEmpty()) {
            throw new IllegalArgumentException("packageName must not be blank");
        }
        Objects.requireNonNull(sourcePath, "sourcePath");
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(dexFiles, "dexFiles");
        if (dexFiles.isEmpty()) {
            throw new IllegalArgumentException("Mod package must contain at least one dex file");
        }
        List<DexFileInfo> copy = new ArrayList<>(dexFiles.size());
        for (DexFileInfo dex : dexFiles) {
            copy.add(Objects.requireNonNull(dex, "dexFiles must not contain null"));
        }
        dexFiles = List.copyOf(copy);
        if (!ModPackageFormat.isFingerprint(fingerprint)) {
            throw new IllegalArgumentException("Fingerprint must be 64 lower-case hex characters");
        }
    }

    /** DEX 确定加载顺序的条目名称。 */
    public List<String> dexFileNames() {
        List<String> names = new ArrayList<>(dexFiles.size());
        for (DexFileInfo dex : dexFiles) {
            names.add(dex.name());
        }
        return List.copyOf(names);
    }
}
