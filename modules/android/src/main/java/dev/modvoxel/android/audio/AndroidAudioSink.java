package dev.modvoxel.android.audio;

import android.media.AudioTrack;

import dev.modvoxel.client.audio.AudioException;
import dev.modvoxel.client.audio.AudioSink;

/**
 * 通过生命周期暂停/恢复和轻量级写入/欠载统计来阻止 {@link AudioTrack} 接收端。{@code AndroidAudioBackend.SinkStats} 快照由基准日志记录读取；指标读取是尽力而为的，永远不会投入渲染。
 */
final class AndroidAudioSink implements AudioSink {

    private final AudioTrack track;
    private final int channels;
    private final int bufferBytes;
    private final int sampleRate;
    private final boolean lowLatency;
    private volatile boolean closed;
    private volatile long writeCalls;
    private volatile long totalWriteNanos;
    private volatile long maxWriteNanos;

    AndroidAudioSink(AudioTrack track, int channels, int bufferBytes, int sampleRate, boolean lowLatency) {
        this.track = track;
        this.channels = channels;
        this.bufferBytes = bufferBytes;
        this.sampleRate = sampleRate;
        this.lowLatency = lowLatency;
    }

    @Override
    public int channels() {
        return channels;
    }

    @Override
    public void write(short[] interleavedStereo, int frames) {
        if (frames <= 0) {
            return;
        }
        int samples = frames * channels;
        if (interleavedStereo.length < samples) {
            throw new AudioException("PCM buffer too small for " + frames + " frames");
        }
        long start = System.nanoTime();
        try {
            int written = track.write(interleavedStereo, 0, samples, AudioTrack.WRITE_BLOCKING);
            if (written < 0) {
                throw new AudioException("AudioTrack write failed with error " + written);
            }
            if (written < samples) {
                throw new AudioException("Short AudioTrack write: " + written + "/" + samples + " samples");
            }
        } catch (IllegalStateException failure) {
            throw new AudioException("AudioTrack write failed: " + failure.getMessage(), failure);
        } finally {
            long elapsed = System.nanoTime() - start;
            writeCalls++;
            totalWriteNanos += elapsed;
            if (elapsed > maxWriteNanos) {
                maxWriteNanos = elapsed;
            }
        }
    }

    AndroidAudioBackend.SinkStats stats() {
        int underruns = 0;
        int frames = 0;
        try {
            underruns = track.getUnderrunCount();
            frames = track.getBufferSizeInFrames();
        } catch (RuntimeException ignored) {
            // 指标是尽力而为的，绝不能影响渲染。
        }
        double bufferMs = frames > 0
                ? frames * 1000.0 / sampleRate
                : bufferBytes * 1000.0 / (sampleRate * channels * 2.0);
        return new AndroidAudioBackend.SinkStats(true, bufferBytes, frames, bufferMs, underruns,
                writeCalls, totalWriteNanos, maxWriteNanos, lowLatency);
    }

    @Override
    public void pause() {
        try {
            if (track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause();
            }
        } catch (RuntimeException ignored) {
            // 尽最大努力生命周期暂停。
        }
    }

    @Override
    public void resume() {
        try {
            if (!closed && track.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) {
                track.play();
            }
        } catch (RuntimeException ignored) {
            // 尽力而为的生命周期简历。
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            track.pause();
            track.flush();
            track.stop();
        } catch (RuntimeException ignored) {
            // 轨道可能已经停止。
        }
        try {
            track.release();
        } catch (RuntimeException ignored) {
            // 尽力释放。
        }
    }
}
