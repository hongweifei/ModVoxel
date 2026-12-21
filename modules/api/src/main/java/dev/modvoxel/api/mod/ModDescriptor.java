package dev.modvoxel.api.mod;

import dev.modvoxel.api.version.SemanticVersion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 已验证、不可变描述符从 {@code modvoxel.mod.json} 解析。
 *
 * @param schemaVersion 描述符架构版本；目前 {@link #CURRENT_SCHEMA_VERSION}
 * @param metadata 模组身份及显示信息
 * @param entrypoints 实现 {@link ModInitializer} 的完全限定类名
 * @param dependencies 必须存在并满足其版本约束的依赖项
 * @param optionalDependencies 仅当模组存在时才检查的依赖项
 */
public record ModDescriptor(
        int schemaVersion,
        ModMetadata metadata,
        List<String> entrypoints,
        List<ModDependency> dependencies,
        List<ModDependency> optionalDependencies) {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    public ModDescriptor {
        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException(
                    "Unsupported mod descriptor schemaVersion " + schemaVersion
                            + "; this runtime supports " + CURRENT_SCHEMA_VERSION);
        }
        Objects.requireNonNull(metadata, "metadata");
        entrypoints = copyEntrypoints(entrypoints);
        dependencies = copyDependencies(dependencies, "dependencies");
        optionalDependencies = copyDependencies(optionalDependencies, "optionalDependencies");

        Set<String> seen = new HashSet<>();
        for (ModDependency dependency : dependencies) {
            if (!seen.add(dependency.modId())) {
                throw new IllegalArgumentException(
                        "Mod '" + metadata.id() + "' declares dependency '" + dependency.modId() + "' more than once");
            }
            if (dependency.modId().equals(metadata.id())) {
                throw new IllegalArgumentException("Mod '" + metadata.id() + "' must not depend on itself");
            }
        }
        for (ModDependency dependency : optionalDependencies) {
            if (!seen.add(dependency.modId())) {
                throw new IllegalArgumentException(
                        "Mod '" + metadata.id() + "' declares dependency '" + dependency.modId()
                                + "' more than once across dependencies and optionalDependencies");
            }
        }
    }

    /** 用于测试和工具程序化构建的便利工厂。 */
    public static ModDescriptor of(
            ModMetadata metadata,
            List<String> entrypoints,
            List<ModDependency> dependencies,
            List<ModDependency> optionalDependencies) {
        return new ModDescriptor(CURRENT_SCHEMA_VERSION, metadata, entrypoints, dependencies, optionalDependencies);
    }

    public String id() {
        return metadata.id();
    }

    public String name() {
        return metadata.name();
    }

    public SemanticVersion version() {
        return metadata.version();
    }

    public String description() {
        return metadata.description();
    }

    private static List<String> copyEntrypoints(List<String> entrypoints) {
        Objects.requireNonNull(entrypoints, "entrypoints");
        List<String> copy = new ArrayList<>(entrypoints.size());
        for (String entrypoint : entrypoints) {
            if (entrypoint == null || entrypoint.isBlank()) {
                throw new IllegalArgumentException("Entrypoint class names must not be null or blank");
            }
            copy.add(entrypoint);
        }
        return List.copyOf(copy);
    }

    private static List<ModDependency> copyDependencies(List<ModDependency> dependencies, String field) {
        Objects.requireNonNull(dependencies, field);
        List<ModDependency> copy = new ArrayList<>(dependencies.size());
        for (ModDependency dependency : dependencies) {
            if (dependency == null) {
                throw new IllegalArgumentException(field + " must not contain null entries");
            }
            copy.add(dependency);
        }
        return List.copyOf(copy);
    }
}
