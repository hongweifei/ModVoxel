package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;

import java.util.Objects;

/**
 * 从注册声音-事件 id 到合成内置声音及其默认类别、增益、音高、可听范围和循环策略的确定性映射。每个 {@link GameplaySoundSink} 实例都可以覆盖映射。
 */
public record SoundMapping(
        ResourceLocation sound,
        SoundCategory category,
        float volume,
        float pitch,
        float range,
        boolean looping) {

    public SoundMapping {
        Objects.requireNonNull(sound, "sound");
        category = category == null ? SoundCategory.BLOCK : category;
        if (!Float.isFinite(volume) || volume < 0.0f) {
            throw new IllegalArgumentException("Mapping volume must be finite and non-negative");
        }
        if (!Float.isFinite(pitch) || pitch < 0.01f || pitch > 8.0f) {
            throw new IllegalArgumentException("Mapping pitch must be finite in [0.01, 8.0]");
        }
        if (!Float.isFinite(range) || range <= 0.0f) {
            throw new IllegalArgumentException("Mapping range must be finite and positive");
        }
    }

    public SoundMapping withSound(ResourceLocation newSound) {
        return new SoundMapping(newSound, category, volume, pitch, range, looping);
    }

    public SoundMapping withCategory(SoundCategory newCategory) {
        return new SoundMapping(sound, newCategory, volume, pitch, range, looping);
    }

    public SoundMapping withVolume(float newVolume) {
        return new SoundMapping(sound, category, newVolume, pitch, range, looping);
    }

    public SoundMapping withPitch(float newPitch) {
        return new SoundMapping(sound, category, volume, newPitch, range, looping);
    }

    public SoundMapping withRange(float newRange) {
        return new SoundMapping(sound, category, volume, pitch, newRange, looping);
    }

    public SoundMapping withLooping(boolean newLooping) {
        return new SoundMapping(sound, category, volume, pitch, range, newLooping);
    }
}
