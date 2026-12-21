package dev.modvoxel.android.audio;

import android.media.AudioFormat;
import android.media.AudioTrack;

import dev.modvoxel.api.sound.AudioDevice;
import dev.modvoxel.client.audio.AudioBackend;
import dev.modvoxel.client.audio.AudioException;
import dev.modvoxel.client.audio.AudioSink;

import java.util.List;
import java.util.Objects;

/**
 * 在 PCM 16 位流模式下，Android 音频通过 {@link AudioTrack} 输出。使用系统默认路由（耳机和扬声器由 {@code AudioManager} 处理），请求以 50 毫秒为目标缓冲区的低延迟性能模式，并公开生命周期暂停/恢复，以便 Activity 进入后台时混音器线程仍能渲染音频块。创建过程、输出端 I/O/统计信息及 procfs 线程 CPU
 * 诊断位于 {@link AndroidAudioTrackFactory}、{@link AndroidAudioSink} 和 {@link AndroidAudioThreadCpu}。
 */
public final class AndroidAudioBackend implements AudioBackend {

    private static final int TARGET_BUFFER_MS = 50;
    private volatile AndroidAudioSink lastSink;

    /** 运行时基准报告的音频输出诊断。 */
    public record SinkStats(
            boolean available,
            int bufferBytes,
            int bufferFrames,
            double bufferMs,
            int underrunCount,
            long writeCalls,
            long totalWriteNanos,
            long maxWriteNanos,
            boolean lowLatency) {
    }

    @Override
    public String name() {
        return "android-audiotrack-low-latency";
    }

    @Override
    public List<AudioDevice> devices() {
        return List.of(AudioDevice.DEFAULT);
    }

    @Override
    public AudioDevice defaultDevice() {
        return AudioDevice.DEFAULT;
    }

    @Override
    public AudioSink open(AudioDevice device, int sampleRate, int channels) {
        Objects.requireNonNull(device, "device");
        if (sampleRate <= 0 || (channels != 1 && channels != 2)) {
            throw new AudioException("Unsupported audio format: " + sampleRate + " Hz, " + channels + " channels");
        }
        int channelMask = channels == 2 ? AudioFormat.CHANNEL_OUT_STEREO : AudioFormat.CHANNEL_OUT_MONO;
        int minBytes = AudioTrack.getMinBufferSize(sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT);
        if (minBytes <= 0) {
            throw new AudioException("AudioTrack does not support " + sampleRate + " Hz output");
        }
        int bufferBytes = Math.max(minBytes, sampleRate * channels * 2 * TARGET_BUFFER_MS / 1000);
        AudioTrack track;
        boolean lowLatency = true;
        try {
            track = AndroidAudioTrackFactory.build(sampleRate, channelMask, bufferBytes, true);
        } catch (RuntimeException lowLatencyFailure) {
            // 某些模拟器/设备版本拒绝 PERFORMANCE_MODE_LOW_LATENCY；保持音频正常工作
            // 使用标准流媒体轨道，避免整个音频子系统失败。
            lowLatency = false;
            try {
                track = AndroidAudioTrackFactory.build(sampleRate, channelMask, bufferBytes, false);
            } catch (RuntimeException failure) {
                throw new AudioException("Unable to create AudioTrack: " + failure.getMessage(), failure);
            }
        }
        if (track.getState() != AudioTrack.STATE_INITIALIZED) {
            try {
                track.release();
            } catch (RuntimeException ignored) {
                // 忽略未初始化轨道上的发布失败。
            }
            throw new AudioException("AudioTrack failed to initialize");
        }
        try {
            track.play();
        } catch (RuntimeException failure) {
            try {
                track.release();
            } catch (RuntimeException ignored) {
                // 忽略释放失败。
            }
            throw new AudioException("AudioTrack play failed: " + failure.getMessage(), failure);
        }
        AndroidAudioSink sink = new AndroidAudioSink(track, channels, bufferBytes, sampleRate, lowLatency);
        lastSink = sink;
        return sink;
    }

    /** 最新的输出端统计数据，或者当音频从未打开时不可用的快照。 */
    public SinkStats stats() {
        AndroidAudioSink sink = lastSink;
        return sink == null
                ? new SinkStats(false, 0, 0, 0.0, 0, 0L, 0L, 0L, false)
                : sink.stats();
    }

    /**
     * {@code ModVoxel-Audio} 线程总共消耗 CPU 时间，从 Linux {@code /proc/self/task} 读取。当 procfs 或线程不可用时返回 {@code -1}。
     */
    public static long audioThreadCpuNanos() {
        return AndroidAudioThreadCpu.nanoTime();
    }
}
