package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 不可变的声音事件描述。声音标识符命名资源包提供的音频资源或模组；引擎不捆绑任何音频数据。
 *
 * @param sound 健全资产的资源位置
 * @param range 可听范围在方块；有限且正的
 */
public record SoundEvent(ResourceLocation sound, float range) {

    public SoundEvent {
        Objects.requireNonNull(sound, "sound");
        ContentValidation.positiveFinite(range, "Sound range must be finite and positive");
    }

    public static SoundEvent of(ResourceLocation sound) {
        return new SoundEvent(sound, 16.0f);
    }
}
