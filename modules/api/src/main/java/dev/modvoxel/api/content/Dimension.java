package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 不可变的维度内容对象。
 */
public final class Dimension {

    private final DimensionSettings settings;

    public Dimension(DimensionSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public DimensionSettings settings() {
        return settings;
    }
}
