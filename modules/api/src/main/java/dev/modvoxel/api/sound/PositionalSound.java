package dev.modvoxel.api.sound;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;

import java.util.Objects;

/**
 * 一种声音事件的不可变播放请求。非位置请求（{@code position == null} 和 {@code entityId < 0}）不使用距离衰减，直接使用 {@code pan}；位置请求衰减并导出相对于监听器的立体声声像；实体附加请求遵循绑定的实体 id，使用 {@code position}
 * 作为后备，直到运行时解析实时实体位置。
 */
public record PositionalSound(
        ResourceLocation sound,
        SoundCategory category,
        Vec3 position,
        int entityId,
        float volume,
        float pitch,
        float pan,
        float range,
        SoundAttenuation attenuation,
        boolean looping,
        int priority,
        int maxConcurrent,
        long seed) {

    public static final float DEFAULT_RANGE = 16.0f;
    public static final int DEFAULT_MAX_CONCURRENT = 4;

    public PositionalSound {
        Objects.requireNonNull(sound, "sound");
        category = category == null ? SoundCategory.BLOCK : category;
        attenuation = attenuation == null ? SoundAttenuation.LINEAR : attenuation;
        if (entityId < -1) {
            throw new IllegalArgumentException("entityId must be >= -1, got " + entityId);
        }
        if (!Float.isFinite(volume) || volume < 0.0f) {
            throw new IllegalArgumentException("Sound volume must be finite and non-negative");
        }
        if (!Float.isFinite(pitch) || pitch < 0.01f || pitch > 8.0f) {
            throw new IllegalArgumentException("Sound pitch must be finite in [0.01, 8.0]");
        }
        if (!Float.isFinite(pan) || pan < -1.0f || pan > 1.0f) {
            throw new IllegalArgumentException("Sound pan must be finite in [-1, 1]");
        }
        if (!Float.isFinite(range) || range <= 0.0f) {
            throw new IllegalArgumentException("Sound range must be finite and positive");
        }
        if (maxConcurrent < 1 || maxConcurrent > AudioSettings.MAX_VOICES) {
            throw new IllegalArgumentException(
                    "maxConcurrent must be in [1, " + AudioSettings.MAX_VOICES + "], got " + maxConcurrent);
        }
    }

    /** 当请求相对于监听器位置衰减或平移时为真。 */
    public boolean positional() {
        return position != null || entityId >= 0;
    }

    public boolean attachedToEntity() {
        return entityId >= 0;
    }

    public static Builder builder(ResourceLocation sound) {
        return new Builder(sound);
    }

    public static PositionalSound at(ResourceLocation sound, Vec3 position) {
        return builder(sound).category(SoundCategory.BLOCK).position(position).build();
    }

    public static PositionalSound at(ResourceLocation sound, SoundCategory category, Vec3 position, float range) {
        return builder(sound).category(category).position(position).range(range).build();
    }

    public static PositionalSound global(ResourceLocation sound, SoundCategory category) {
        return builder(sound).category(category).build();
    }

    public static PositionalSound ui(ResourceLocation sound) {
        return builder(sound).category(SoundCategory.UI).volume(0.8f).maxConcurrent(4).build();
    }

    public static PositionalSound music(ResourceLocation sound) {
        return builder(sound).category(SoundCategory.MUSIC).volume(0.5f).looping(true).priority(10)
                .maxConcurrent(1).build();
    }

    public static PositionalSound attached(ResourceLocation sound, SoundCategory category, int entityId, Vec3 position) {
        return builder(sound).category(category).entityId(entityId).position(position).build();
    }

    public PositionalSound withVolume(float value) {
        return new PositionalSound(sound, category, position, entityId, value, pitch, pan, range,
                attenuation, looping, priority, maxConcurrent, seed);
    }

    public PositionalSound withPitch(float value) {
        return new PositionalSound(sound, category, position, entityId, volume, value, pan, range,
                attenuation, looping, priority, maxConcurrent, seed);
    }

    public PositionalSound withPan(float value) {
        return new PositionalSound(sound, category, position, entityId, volume, pitch, value, range,
                attenuation, looping, priority, maxConcurrent, seed);
    }

    public PositionalSound withRange(float value) {
        return new PositionalSound(sound, category, position, entityId, volume, pitch, pan, value,
                attenuation, looping, priority, maxConcurrent, seed);
    }

    public PositionalSound withSeed(long value) {
        return new PositionalSound(sound, category, position, entityId, volume, pitch, pan, range,
                attenuation, looping, priority, maxConcurrent, value);
    }

    public PositionalSound withLooping(boolean value) {
        return new PositionalSound(sound, category, position, entityId, volume, pitch, pan, range,
                attenuation, value, priority, maxConcurrent, seed);
    }

    public PositionalSound withPriority(int value) {
        return new PositionalSound(sound, category, position, entityId, volume, pitch, pan, range,
                attenuation, looping, value, maxConcurrent, seed);
    }

    public PositionalSound withMaxConcurrent(int value) {
        return new PositionalSound(sound, category, position, entityId, volume, pitch, pan, range,
                attenuation, looping, priority, value, seed);
    }

    public PositionalSound withCategory(SoundCategory value) {
        return new PositionalSound(sound, value, position, entityId, volume, pitch, pan, range,
                attenuation, looping, priority, maxConcurrent, seed);
    }

    public PositionalSound withPosition(Vec3 value) {
        return new PositionalSound(sound, category, value, entityId, volume, pitch, pan, range,
                attenuation, looping, priority, maxConcurrent, seed);
    }

    public PositionalSound withEntityId(int value) {
        return new PositionalSound(sound, category, position, value, volume, pitch, pan, range,
                attenuation, looping, priority, maxConcurrent, seed);
    }

    public PositionalSound withAttenuation(SoundAttenuation value) {
        return new PositionalSound(sound, category, position, entityId, volume, pitch, pan, range,
                value, looping, priority, maxConcurrent, seed);
    }

    /** 可变构建器与 {@link PositionalSound} 具有相同的验证。 */
    public static final class Builder {
        private final ResourceLocation sound;
        private SoundCategory category = SoundCategory.BLOCK;
        private Vec3 position;
        private int entityId = -1;
        private float volume = 1.0f;
        private float pitch = 1.0f;
        private float pan;
        private float range = DEFAULT_RANGE;
        private SoundAttenuation attenuation = SoundAttenuation.LINEAR;
        private boolean looping;
        private int priority;
        private int maxConcurrent = DEFAULT_MAX_CONCURRENT;
        private long seed;

        private Builder(ResourceLocation sound) {
            this.sound = Objects.requireNonNull(sound, "sound");
        }

        public Builder category(SoundCategory value) {
            this.category = value;
            return this;
        }

        public Builder position(Vec3 value) {
            this.position = value;
            return this;
        }

        public Builder entityId(int value) {
            this.entityId = value;
            return this;
        }

        public Builder volume(float value) {
            this.volume = value;
            return this;
        }

        public Builder pitch(float value) {
            this.pitch = value;
            return this;
        }

        /** 用于非位置请求的显式立体声声像（{@code -1} 左、{@code 0} 中、{@code 1} 右）。 */
        public Builder pan(float value) {
            this.pan = value;
            return this;
        }

        public Builder range(float value) {
            this.range = value;
            return this;
        }

        public Builder attenuation(SoundAttenuation value) {
            this.attenuation = value;
            return this;
        }

        public Builder looping(boolean value) {
            this.looping = value;
            return this;
        }

        public Builder priority(int value) {
            this.priority = value;
            return this;
        }

        public Builder maxConcurrent(int value) {
            this.maxConcurrent = value;
            return this;
        }

        public Builder seed(long value) {
            this.seed = value;
            return this;
        }

        public PositionalSound build() {
            return new PositionalSound(sound, category, position, entityId, volume, pitch, pan, range,
                    attenuation, looping, priority, maxConcurrent, seed);
        }
    }
}
