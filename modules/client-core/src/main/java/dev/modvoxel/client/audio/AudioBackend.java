package dev.modvoxel.client.audio;

import dev.modvoxel.api.sound.AudioDevice;

import java.util.List;

/**
 * 平台音频输出提供商。桌面和 Android 分别在 Java Sound 和 {@code AudioTrack} 上实现此功能；无头测试使用 {@link AudioEngine#headless(SoundBank, dev.modvoxel.api.sound.AudioSettings)}，而不使用后端。
 */
public interface AudioBackend {

    /** 人类可读的后端日志和诊断名称（例如 {@code "java-sound"}）。 */
    String name();

    /** 按确定顺序的可用输出设备；可能包含不可用的条目。 */
    List<AudioDevice> devices();

    /** 当前平台的首选设备；从来没有 null。 */
    AudioDevice defaultDevice();

    /**
     * 以 {@code sampleRate} Hz 和 {@code channels} 通道（2 = 立体声）为设备打开 PCM 输出流。当设备无法打开时抛出 {@link AudioException}。
     */
    AudioSink open(AudioDevice device, int sampleRate, int channels);
}
