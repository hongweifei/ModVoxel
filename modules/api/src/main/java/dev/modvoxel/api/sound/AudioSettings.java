package dev.modvoxel.api.sound;

import java.util.Objects;

/**
 * 不可变的音频配置快照：主音量/音乐/效果/环境音量滑块、静音、最大并发声部计数和所选的输出设备 ID。
 */
public record AudioSettings(
        float masterVolume,
        float musicVolume,
        float effectsVolume,
        float ambientVolume,
        boolean muted,
        int maxVoices,
        String deviceId) {

    public static final float DEFAULT_MASTER = 0.8f;
    public static final float DEFAULT_MUSIC = 0.6f;
    public static final float DEFAULT_EFFECTS = 0.8f;
    public static final float DEFAULT_AMBIENT = 0.65f;
    public static final int MIN_VOICES = 32;
    public static final int MAX_VOICES = 64;
    public static final int DEFAULT_VOICES = 40;
    public static final AudioSettings DEFAULT = new AudioSettings(
            DEFAULT_MASTER, DEFAULT_MUSIC, DEFAULT_EFFECTS, DEFAULT_AMBIENT,
            false, DEFAULT_VOICES, "");

    public AudioSettings {
        masterVolume = clamp(masterVolume, DEFAULT_MASTER);
        musicVolume = clamp(musicVolume, DEFAULT_MUSIC);
        effectsVolume = clamp(effectsVolume, DEFAULT_EFFECTS);
        ambientVolume = clamp(ambientVolume, DEFAULT_AMBIENT);
        maxVoices = maxVoices <= 0 ? DEFAULT_VOICES : Math.max(MIN_VOICES, Math.min(MAX_VOICES, maxVoices));
        deviceId = deviceId == null ? "" : deviceId.trim();
    }

    /**
     * 将线性 0..1 UI 滑块转换为跨越 30 dB 的感知对数幅度曲线（0.5 映射到大约 -9 dB，0.8 映射到大约 -6 dB，0 到静音，1 到统一）。
     */
    public static float faderGain(float slider) {
        if (!Float.isFinite(slider) || slider <= 0.0f) {
            return 0.0f;
        }
        if (slider >= 1.0f) {
            return 1.0f;
        }
        return (float) Math.pow(10.0, (-30.0 * (1.0 - slider)) / 20.0);
    }

    /** 某个类别的综合感知增益，包括静音和主滑块。 */
    public float categoryGain(SoundCategory category) {
        Objects.requireNonNull(category, "category");
        if (muted) {
            return 0.0f;
        }
        float master = faderGain(masterVolume);
        return switch (category) {
            case MASTER -> master;
            case MUSIC -> master * faderGain(musicVolume);
            case AMBIENT, WEATHER -> master * faderGain(ambientVolume);
            case BLOCK, ENTITY, PLAYER, UI -> master * faderGain(effectsVolume);
        };
    }

    public AudioSettings withMasterVolume(float value) {
        return new AudioSettings(value, musicVolume, effectsVolume, ambientVolume, muted, maxVoices, deviceId);
    }

    public AudioSettings withMusicVolume(float value) {
        return new AudioSettings(masterVolume, value, effectsVolume, ambientVolume, muted, maxVoices, deviceId);
    }

    public AudioSettings withEffectsVolume(float value) {
        return new AudioSettings(masterVolume, musicVolume, value, ambientVolume, muted, maxVoices, deviceId);
    }

    public AudioSettings withAmbientVolume(float value) {
        return new AudioSettings(masterVolume, musicVolume, effectsVolume, value, muted, maxVoices, deviceId);
    }

    public AudioSettings withMuted(boolean value) {
        return new AudioSettings(masterVolume, musicVolume, effectsVolume, ambientVolume, value, maxVoices, deviceId);
    }

    public AudioSettings withMaxVoices(int value) {
        return new AudioSettings(masterVolume, musicVolume, effectsVolume, ambientVolume, muted, value, deviceId);
    }

    public AudioSettings withDeviceId(String value) {
        return new AudioSettings(masterVolume, musicVolume, effectsVolume, ambientVolume, muted, maxVoices, value);
    }

    private static float clamp(float value, float fallback) {
        if (!Float.isFinite(value)) {
            return fallback;
        }
        return Math.max(0.0f, Math.min(1.0f, value));
    }
}
