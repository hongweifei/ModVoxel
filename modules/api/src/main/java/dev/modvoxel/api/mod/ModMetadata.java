package dev.modvoxel.api.mod;

import dev.modvoxel.api.version.SemanticVersion;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 一个模组的身份和人类可读的元数据。
 *
 * @param id 稳定的小写模组标识符，也用作模组的默认资源命名空间
 * @param name 显示名称
 * @param version 模组的语义版本
 * @param description 简短描述；可能为空但不是 null
 */
public record ModMetadata(String id, String name, SemanticVersion version, String description) {

    private static final Pattern ID_PATTERN = Pattern.compile("[a-z][a-z0-9_.-]{0,63}");

    public ModMetadata {
        validateId(id);
        Objects.requireNonNull(name, "name");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Mod display name must not be blank");
        }
        if (name.length() > 128) {
            throw new IllegalArgumentException("Mod display name must be at most 128 characters");
        }
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(description, "description");
    }

    /**
     * 验证并返回模组标识符。
     *
     * @throws IllegalArgumentException 如果标识符为 null 或不匹配
     * {@code [a-z][a-z0-9_.-]{0,63}}
     */
    public static String validateId(String id) {
        if (id == null || !ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException(
                    "Invalid mod id '" + id + "': must match " + ID_PATTERN.pattern());
        }
        return id;
    }
}
