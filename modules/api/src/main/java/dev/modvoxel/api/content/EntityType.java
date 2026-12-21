package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 不可变的实体类型定义。
 */
public final class EntityType {

    private final EntitySettings settings;

    public EntityType(EntitySettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public EntitySettings settings() {
        return settings;
    }

    @Override
    public String toString() {
        return "EntityType" + settings;
    }
}
