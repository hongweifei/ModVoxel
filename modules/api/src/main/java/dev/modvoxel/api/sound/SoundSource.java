package dev.modvoxel.api.sound;

import java.util.Objects;

/**
 * 声音 ID 的 PCM 数据提供者。模组通过 {@link #of(PcmBuffer)} 或程序生成器注册固定资产；运行时在音频线程上延迟调用提供者，并缓存生成缓冲区。
 */
@FunctionalInterface
public interface SoundSource {

    PcmBuffer generate(SoundGenerationContext context);

    /** 将固定 PCM 资产注册为声源。 */
    static SoundSource of(PcmBuffer buffer) {
        Objects.requireNonNull(buffer, "buffer");
        return context -> buffer;
    }

    /** 注册一个以请求的速率产生完全静音的源。 */
    static SoundSource silence() {
        return context -> PcmBuffer.silence(context.sampleRate(), 0);
    }
}
