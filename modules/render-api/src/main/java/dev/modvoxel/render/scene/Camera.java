package dev.modvoxel.render.scene;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.render.math.Mat4;

/**
 * 不可变的透视相机。偏航 0 朝向负 Z；正偏航向左转（朝向负 X）；正音高向上看。
 *
 * @param position 眼睛位置
 * @param yawDegrees 偏航度，有限
 * @param pitchDegrees 以度为单位的俯仰角，限制为 [-89.9, 89.9] 以保持向上向量明确定义
 * @param fovDegrees 垂直视野（以度为单位），以 {@code (1, 179)} 为单位
 * @param near 近平面距离，正
 * @param far 远平面距离大于近平面距离
 */
public record Camera(
        Vec3 position,
        float yawDegrees,
        float pitchDegrees,
        float fovDegrees,
        float near,
        float far) {

    public Camera {
        if (!Float.isFinite(yawDegrees)) {
            throw new IllegalArgumentException("Camera yaw must be finite");
        }
        if (!Float.isFinite(pitchDegrees) || pitchDegrees < -89.9f || pitchDegrees > 89.9f) {
            throw new IllegalArgumentException("Camera pitch must be finite and in [-89.9, 89.9]");
        }
        if (!Float.isFinite(fovDegrees) || fovDegrees <= 1.0f || fovDegrees >= 179.0f) {
            throw new IllegalArgumentException("Camera field of view must be in (1, 179) degrees");
        }
        if (!Float.isFinite(near) || !(near > 0.0f) || !Float.isFinite(far) || !(far > near)) {
            throw new IllegalArgumentException("Camera clip planes require 0 < near < far");
        }
    }

    /** 默认透视相机位于原点，朝向负 Z 轴。 */
    public static Camera defaults(Vec3 position) {
        return new Camera(position, 0.0f, 0.0f, 70.0f, 0.05f, 1024.0f);
    }

    /** 从偏航和俯仰导出的单位前向矢量。 */
    public Vec3 forward() {
        double yaw = Math.toRadians(yawDegrees);
        double pitch = Math.toRadians(pitchDegrees);
        double horizontal = Math.cos(pitch);
        return new Vec3(-Math.sin(yaw) * horizontal, Math.sin(pitch), -Math.cos(yaw) * horizontal);
    }

    public Mat4 viewMatrix() {
        return Mat4.lookAt(position, position.add(forward()), new Vec3(0.0, 1.0, 0.0));
    }

    /** 给定纵横比（宽度/高度，正值和有限值）的透视投影。 */
    public Mat4 projectionMatrix(float aspect) {
        return Mat4.perspective((float) Math.toRadians(fovDegrees), aspect, near, far);
    }

    /** 组合 {@code projection * view} 矩阵。 */
    public Mat4 viewProjection(float aspect) {
        return projectionMatrix(aspect).multiply(viewMatrix());
    }

    public Frustum frustum(float aspect) {
        return Frustum.fromViewProjection(viewProjection(aspect));
    }

    public Camera withPosition(Vec3 newPosition) {
        return new Camera(newPosition, yawDegrees, pitchDegrees, fovDegrees, near, far);
    }

    public Camera withRotation(float newYawDegrees, float newPitchDegrees) {
        return new Camera(position, newYawDegrees, newPitchDegrees, fovDegrees, near, far);
    }
}
