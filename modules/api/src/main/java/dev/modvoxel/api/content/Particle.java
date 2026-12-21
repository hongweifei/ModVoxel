package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 不可变的粒子内容对象。
 */
public final class Particle {

    private final ParticleSettings settings;

    public Particle(ParticleSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public ParticleSettings settings() {
        return settings;
    }
}
