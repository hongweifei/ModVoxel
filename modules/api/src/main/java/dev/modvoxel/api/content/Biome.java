package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 不可变的生物群系内容对象。
 */
public final class Biome {

    private final BiomeSettings settings;

    public Biome(BiomeSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public BiomeSettings settings() {
        return settings;
    }
}
