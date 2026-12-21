package dev.modvoxel.api.mod;

import dev.modvoxel.api.version.VersionConstraint;

import java.util.Objects;

/**
 * 对另一个模组的依赖声明。
 *
 * @param modId 必需或可选的标识符模组
 * @param constraint 依赖项存在时必须满足的版本范围
 */
public record ModDependency(String modId, VersionConstraint constraint) {

    public ModDependency {
        ModMetadata.validateId(modId);
        Objects.requireNonNull(constraint, "constraint");
    }

    /** 创建具有确切版本要求的依赖项。 */
    public static ModDependency exact(String modId, String versionText) {
        return new ModDependency(modId, VersionConstraint.parse(versionText));
    }
}
