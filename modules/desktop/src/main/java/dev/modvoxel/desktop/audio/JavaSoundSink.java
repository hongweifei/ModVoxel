package dev.modvoxel.desktop.audio;

import dev.modvoxel.client.audio.AudioException;
import dev.modvoxel.client.audio.AudioSink;

import javax.sound.sampled.SourceDataLine;

/**
 * 在 {@link SourceDataLine} 上阻塞 PCM 输出端。重用临时字节数组进行小端 16 位转换，将短/失败写入报告为 {@link AudioException}，并将刷新/关闭失败视为尽力关闭。
 */
final class JavaSoundSink implements AudioSink {

    private final SourceDataLine line;
    private final int channels;
    private byte[] scratch = new byte[0];

    JavaSoundSink(SourceDataLine line, int channels) {
        this.line = line;
        this.channels = channels;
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
        int bytes = samples * 2;
        if (scratch.length < bytes) {
            scratch = new byte[bytes];
        }
        for (int index = 0; index < samples; index++) {
            short value = interleavedStereo[index];
            scratch[index * 2] = (byte) (value & 0xFF);
            scratch[index * 2 + 1] = (byte) ((value >> 8) & 0xFF);
        }
        try {
            int written = line.write(scratch, 0, bytes);
            if (written < bytes) {
                throw new AudioException("Short audio write: " + written + "/" + bytes + " bytes");
            }
        } catch (IllegalArgumentException | IllegalStateException failure) {
            throw new AudioException("Audio line write failed: " + failure.getMessage(), failure);
        }
    }

    @Override
    public void flush() {
        try {
            line.flush();
        } catch (RuntimeException ignored) {
            // 设备可能已关闭。
        }
    }

    @Override
    public void close() {
        try {
            if (line.isOpen()) {
                line.stop();
                line.flush();
                line.close();
            }
        } catch (RuntimeException ignored) {
            // 尽力关闭。
        }
    }
}
