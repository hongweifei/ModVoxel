package dev.modvoxel.api.sound;

import java.util.Locale;

/**
 * 应用于位置声音的距离衰减曲线。每条曲线都返回 {@code 0} 或超出要求的听觉范围，并在监听器位置返回 {@code 1}。
 */
public enum SoundAttenuation {
    /** 音域内声音饱满，音域外寂静无声。 */
    NONE,
    /** 从距离 0 处的最大音量线性衰减到该范围内的静音。 */
    LINEAR,
    /** 具有平滑范围截止的反距离滚降。 */
    INVERSE;

    public double factor(double distance, double range) {
        if (!Double.isFinite(distance) || !Double.isFinite(range) || range <= 0.0) {
            return 0.0;
        }
        if (distance <= 0.0) {
            return 1.0;
        }
        if (distance >= range) {
            return 0.0;
        }
        double normalized = distance / range;
        return switch (this) {
            case NONE -> 1.0;
            case LINEAR -> 1.0 - normalized;
            case INVERSE -> {
                double cutoff = 1.0 - normalized * normalized;
                yield cutoff / (1.0 + 4.0 * normalized);
            }
        };
    }

    public static SoundAttenuation parse(String value, SoundAttenuation fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return SoundAttenuation.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            return fallback;
        }
    }
}
