package dev.modvoxel.client.scene;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.render.scene.Camera;

import java.util.Objects;

/**
 * 平台中立的第一人称相机姿势。一旦渲染表面长宽比已知，它就会携带构建 {@link Camera} 所需的输入，因此桌面键盘/鼠标输入和 Android 触摸输入都可以描述同一相机，而无需共享播放器代码。
 *
 * @param eyePosition 世界-空间眼位
 * @param yawDegrees 偏航度；{@code 0} 朝负 Z 方向看，正向左转
 * @param pitchDegrees 以度为单位的俯仰，限制为 {@code [-89.9, 89.9]}
 * @param fovDegrees 垂直视野（以度为单位），以 {@code (1, 179)} 为单位
 * @param nearPlane 近剪辑距离，正
 */
public record SceneCamera(
        Vec3 eyePosition,
        float yawDegrees,
        float pitchDegrees,
        float fovDegrees,
        float nearPlane) {

    /** ModVoxel 客户端使用的默认垂直视野。 */
    public static final float DEFAULT_FOV_DEGREES = 70.0f;

    /** ModVoxel 客户端使用的默认近剪辑距离。 */
    public static final float DEFAULT_NEAR_PLANE = 0.1f;

    public SceneCamera {
        Objects.requireNonNull(eyePosition, "eyePosition");
        if (!Float.isFinite(yawDegrees)) {
            throw new IllegalArgumentException("Camera yaw must be finite");
        }
        if (!Float.isFinite(pitchDegrees) || pitchDegrees < -89.9f || pitchDegrees > 89.9f) {
            throw new IllegalArgumentException("Camera pitch must be finite and in [-89.9, 89.9]");
        }
        if (!Float.isFinite(fovDegrees) || fovDegrees <= 1.0f || fovDegrees >= 179.0f) {
            throw new IllegalArgumentException("Camera field of view must be in (1, 179) degrees");
        }
        if (!Float.isFinite(nearPlane) || nearPlane <= 0.0f) {
            throw new IllegalArgumentException("Camera near plane must be finite and positive");
        }
    }

    /** 相机在 {@code eyePosition} 使用默认镜头朝负 Z 方向看。 */
    public static SceneCamera defaults(Vec3 eyePosition) {
        return new SceneCamera(eyePosition, 0.0f, 0.0f, DEFAULT_FOV_DEGREES, DEFAULT_NEAR_PLANE);
    }

    /** 从偏航和俯仰导出的单位前向矢量（与 {@link Camera#forward()} 相同的约定）。 */
    public Vec3 forward() {
        double yaw = Math.toRadians(yawDegrees);
        double pitch = Math.toRadians(pitchDegrees);
        double horizontal = Math.cos(pitch);
        return new Vec3(-Math.sin(yaw) * horizontal, Math.sin(pitch), -Math.cos(yaw) * horizontal);
    }

    /**
     * 为当前表面纵横比和远平面构建 render-api 透视相机。
     *
     * @param aspectRatio 表面宽度除以高度；有限且正的
     * @param farPlane 远剪辑距离，大于 {@link #nearPlane()}
     */
    public Camera toCamera(float aspectRatio, float farPlane) {
        return new Camera(eyePosition, yawDegrees, pitchDegrees, fovDegrees, nearPlane, farPlane);
    }

    public SceneCamera withPosition(Vec3 newPosition) {
        return new SceneCamera(newPosition, yawDegrees, pitchDegrees, fovDegrees, nearPlane);
    }

    public SceneCamera withRotation(float newYawDegrees, float newPitchDegrees) {
        return new SceneCamera(eyePosition, newYawDegrees, newPitchDegrees, fovDegrees, nearPlane);
    }

    public SceneCamera withLens(float newFovDegrees, float newNearPlane) {
        return new SceneCamera(eyePosition, yawDegrees, pitchDegrees, newFovDegrees, newNearPlane);
    }
}
