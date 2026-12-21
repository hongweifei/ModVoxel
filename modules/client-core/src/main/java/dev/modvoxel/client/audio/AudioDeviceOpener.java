package dev.modvoxel.client.audio;

import dev.modvoxel.api.sound.AudioDevice;

import java.util.function.Consumer;

/**
 * 异步后端设备选择/打开 {@link AudioEngine} 帮助程序。尝试首选采样率，然后尝试 44.1 kHz 回退，记录丢失的请求设备并报告打开的输出端描述。仅在音频线程上运行。
 */
final class AudioDeviceOpener {

    record OpenedOutput(AudioSink sink, int sampleRate, String description) {
    }

    private AudioDeviceOpener() {
    }

    static OpenedOutput open(AudioBackend backend, String requestedDevice, int preferredSampleRate,
            int blockFrames, Consumer<String> log) {
        AudioDevice device = resolveDevice(backend, requestedDevice, log);
        int[] rates = preferredSampleRate == AudioEngine.FALLBACK_SAMPLE_RATE
                ? new int[] {AudioEngine.FALLBACK_SAMPLE_RATE}
                : new int[] {preferredSampleRate, AudioEngine.FALLBACK_SAMPLE_RATE};
        RuntimeException lastFailure = null;
        for (int rate : rates) {
            try {
                AudioSink opened = backend.open(device, rate, 2);
                return new OpenedOutput(opened, rate,
                        backend.name() + " device=" + device.name() + " rate=" + rate + " block=" + blockFrames);
            } catch (RuntimeException failure) {
                lastFailure = failure;
            }
        }
        throw lastFailure == null ? new AudioException("Unable to open audio output") : lastFailure;
    }

    private static AudioDevice resolveDevice(AudioBackend backend, String requestedDevice, Consumer<String> log) {
        AudioDevice fallback = backend.defaultDevice();
        if (requestedDevice.isEmpty()) {
            return fallback;
        }
        for (AudioDevice device : backend.devices()) {
            if (device.id().equals(requestedDevice) || device.name().equalsIgnoreCase(requestedDevice)) {
                if (device.available()) {
                    return device;
                }
            }
        }
        log.accept("Audio: device '" + requestedDevice + "' not found; using " + fallback.name());
        return fallback;
    }
}
