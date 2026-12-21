package dev.modvoxel.api.sound;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 当声音被合成或解析时，输入被传递到 {@link SoundSource}。生成器必须是确定性的：相同的上下文总是产生相同的 PCM。
 *
 * @param id 正在生成的声音的资源位置
 * @param sampleRate 请求的输出采样率（以 Hz 为单位）
 * @param seed 确定性变体种子（0 选择默认变体）
 */
public record SoundGenerationContext(ResourceLocation id, int sampleRate, long seed) {

    public SoundGenerationContext {
        Objects.requireNonNull(id, "id");
        if (sampleRate <= 0) {
            throw new IllegalArgumentException("Sample rate must be positive, got " + sampleRate);
        }
    }
}
