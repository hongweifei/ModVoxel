package dev.modvoxel.android.game;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.player.PlayerBody;

/** 缓存 AndroidPlayer 的导出眼睛位置、视线向量和姿势变化标志。 */
final class PlayerPoseCache {

    private boolean initialized;
    private double feetX;
    private double feetY;
    private double feetZ;
    private float yaw;
    private float pitch;
    private float fov;
    private Vec3 eyePosition;
    private Vec3 lookVector;

    /** 当任何姿势/镜头输入更改时，刷新导出的姿势值并返回 true。 */
    boolean refresh(PlayerBody body, float fovDegrees) {
        Vec3 feet = body.feetPosition();
        float currentYaw = body.yawDegrees();
        float currentPitch = body.pitchDegrees();
        boolean changed = !initialized
                || Double.compare(feetX, feet.x()) != 0
                || Double.compare(feetY, feet.y()) != 0
                || Double.compare(feetZ, feet.z()) != 0
                || Float.compare(yaw, currentYaw) != 0
                || Float.compare(pitch, currentPitch) != 0
                || Float.compare(fov, fovDegrees) != 0;
        if (!changed) {
            return false;
        }
        feetX = feet.x();
        feetY = feet.y();
        feetZ = feet.z();
        yaw = currentYaw;
        pitch = currentPitch;
        fov = fovDegrees;
        eyePosition = new Vec3(feet.x(), feet.y() + PlayerBody.EYE_HEIGHT, feet.z());
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        double cosPitch = Math.cos(pitchRadians);
        lookVector = new Vec3(
                -Math.sin(yawRadians) * cosPitch,
                Math.sin(pitchRadians),
                -Math.cos(yawRadians) * cosPitch);
        initialized = true;
        return true;
    }

    Vec3 eyePosition() {
        return eyePosition;
    }

    Vec3 lookVector() {
        return lookVector;
    }

    float yaw() {
        return yaw;
    }

    float pitch() {
        return pitch;
    }
}
