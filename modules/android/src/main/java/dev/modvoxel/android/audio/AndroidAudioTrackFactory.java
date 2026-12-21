package dev.modvoxel.android.audio;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/**
 * 构建针对游戏声音化而调整的流式 {@link AudioTrack} 实例。将 {@link AndroidAudioBackend} 的 Android 音频属性/格式配置保留在一个位置。
 */
final class AndroidAudioTrackFactory {

    private AndroidAudioTrackFactory() {
    }

    static AudioTrack build(int sampleRate, int channelMask, int bufferBytes, boolean lowLatency) {
        AudioTrack.Builder builder = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelMask)
                        .build())
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM);
        if (lowLatency) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY);
        }
        return builder.build();
    }
}
