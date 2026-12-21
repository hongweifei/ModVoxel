package dev.modvoxel.desktop.audio;

import dev.modvoxel.api.sound.AudioDevice;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Java Sound 混合器发现和 PCM {@link JavaSoundAudioBackend} 格式助手。设备 ID 是确定性的（{@code mixer:<name>#<index>}），因此持久选择保持稳定。
 */
final class JavaSoundDevices {

    private JavaSoundDevices() {
    }

    static List<AudioDevice> devices() {
        List<AudioDevice> devices = new ArrayList<>();
        devices.add(AudioDevice.DEFAULT);
        Mixer.Info[] mixers;
        try {
            mixers = AudioSystem.getMixerInfo();
        } catch (RuntimeException failure) {
            return List.copyOf(devices);
        }
        AudioFormat format = format(48_000, 2);
        DataLine.Info lineInfo = new DataLine.Info(SourceDataLine.class, format);
        List<AudioDevice> discovered = new ArrayList<>();
        int index = 0;
        for (Mixer.Info info : mixers) {
            if (info == null) {
                continue;
            }
            String name = info.getName() == null ? "Mixer " + index : info.getName();
            String id = "mixer:" + name + "#" + index;
            boolean available;
            try {
                Mixer mixer = AudioSystem.getMixer(info);
                available = mixer.isLineSupported(lineInfo);
            } catch (RuntimeException failure) {
                available = false;
            }
            if (available) {
                discovered.add(new AudioDevice(id, name, false, true));
            }
            index++;
        }
        discovered.sort(Comparator.comparing(AudioDevice::name).thenComparing(AudioDevice::id));
        devices.addAll(discovered);
        return List.copyOf(devices);
    }

    static Mixer.Info findMixer(String id) {
        Mixer.Info[] infos = AudioSystem.getMixerInfo();
        int index = 0;
        for (Mixer.Info info : infos) {
            if (info == null) {
                continue;
            }
            String name = info.getName() == null ? "Mixer " + index : info.getName();
            String candidate = "mixer:" + name + "#" + index;
            if (candidate.equals(id)) {
                return info;
            }
            index++;
        }
        return null;
    }

    static AudioFormat format(int sampleRate, int channels) {
        return new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                sampleRate,
                16,
                channels,
                channels * 2,
                sampleRate,
                false);
    }
}
