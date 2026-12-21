package dev.modvoxel.desktop.audio;

import dev.modvoxel.api.sound.AudioDevice;
import dev.modvoxel.client.audio.AudioBackend;
import dev.modvoxel.client.audio.AudioException;
import dev.modvoxel.client.audio.AudioSink;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import java.util.List;
import java.util.Objects;

/**
 * 桌面音频后端超过 {@code javax.sound.sampled}：枚举混音器并打开阻塞立体声 16 位 PCM{@link SourceDataLine}。打开失败会抛出 {@link AudioException}，因此客户端可以退回到静音/无头模式而不会崩溃。设备发现和输出端 I/O 位于 {@link JavaSoundDevices}
 * 和 {@link JavaSoundSink} 中。
 */
public final class JavaSoundAudioBackend implements AudioBackend {

    private static final int LINE_BUFFER_BYTES = 4096;

    @Override
    public String name() {
        return "java-sound";
    }

    @Override
    public List<AudioDevice> devices() {
        return JavaSoundDevices.devices();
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
        AudioFormat format = JavaSoundDevices.format(sampleRate, channels);
        DataLine.Info lineInfo = new DataLine.Info(SourceDataLine.class, format);
        SourceDataLine line;
        try {
            if (AudioDevice.DEFAULT.id().equals(device.id()) || device.id().isBlank()) {
                line = (SourceDataLine) AudioSystem.getLine(lineInfo);
            } else {
                Mixer.Info info = JavaSoundDevices.findMixer(device.id());
                if (info == null) {
                    throw new AudioException("Audio device not found: " + device.id());
                }
                Mixer mixer = AudioSystem.getMixer(info);
                line = (SourceDataLine) mixer.getLine(lineInfo);
            }
            if (line == null) {
                throw new AudioException("No SourceDataLine available for device: " + device.id());
            }
            line.open(format, LINE_BUFFER_BYTES);
            line.start();
        } catch (AudioException failure) {
            throw failure;
        } catch (LineUnavailableException | IllegalArgumentException | SecurityException failure) {
            throw new AudioException(
                    "Unable to open audio device '" + device.name() + "': " + failure.getMessage(), failure);
        }
        return new JavaSoundSink(line, channels);
    }
}
