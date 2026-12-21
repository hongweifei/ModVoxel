package dev.modvoxel.api.sound;

import dev.modvoxel.api.math.Vec3;

import java.util.Objects;

/**
 * 用于距离衰减和平移的不可变监听器姿势。{@code forward} 和 {@code up} 防守标准化；简并零向量回落到默认轴。
 */
public record SoundListener(Vec3 position, Vec3 forward, Vec3 up) {

    public static final Vec3 DEFAULT_FORWARD = new Vec3(0.0, 0.0, -1.0);
    public static final Vec3 DEFAULT_UP = new Vec3(0.0, 1.0, 0.0);
    public static final SoundListener DEFAULT = new SoundListener(Vec3.ZERO, DEFAULT_FORWARD, DEFAULT_UP);

    public SoundListener {
        Objects.requireNonNull(position, "position");
        forward = normalizeOr(forward, DEFAULT_FORWARD);
        up = normalizeOr(up, DEFAULT_UP);
    }

    public static SoundListener at(Vec3 position) {
        return new SoundListener(position, DEFAULT_FORWARD, DEFAULT_UP);
    }

    public SoundListener withPosition(Vec3 newPosition) {
        return new SoundListener(newPosition, forward, up);
    }

    public SoundListener withOrientation(Vec3 newForward, Vec3 newUp) {
        return new SoundListener(position, newForward, newUp);
    }

    /** 从 {@code forward x up} 导出单位右向量。 */
    public Vec3 right() {
        double x = forward.y() * up.z() - forward.z() * up.y();
        double y = forward.z() * up.x() - forward.x() * up.z();
        double z = forward.x() * up.y() - forward.y() * up.x();
        Vec3 candidate = new Vec3(x, y, z);
        return candidate.lengthSquared() < 1.0e-9 ? new Vec3(1.0, 0.0, 0.0) : candidate.normalize();
    }

    private static Vec3 normalizeOr(Vec3 candidate, Vec3 fallback) {
        if (candidate == null || candidate.lengthSquared() < 1.0e-9) {
            return fallback;
        }
        return candidate.normalize();
    }
}
