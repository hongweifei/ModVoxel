package dev.modvoxel.render.math;

import dev.modvoxel.api.math.Vec3;

import java.util.Arrays;
import java.util.Objects;

/**
 * 以列优先顺序存储的不可变 4x4 单精度矩阵（OpenGL 样式后端期望的布局）。索引通过 {@link #get(int, int)} 公开，行和列从零开始。
 */
public final class Mat4 {

    private static final Mat4 IDENTITY = new Mat4(new float[] {
            1, 0, 0, 0,
            0, 1, 0, 0,
            0, 0, 1, 0,
            0, 0, 0, 1
    });

    private final float[] values;

    private Mat4(float[] columnMajor) {
        this.values = columnMajor;
    }

    public static Mat4 identity() {
        return IDENTITY;
    }

    /** 从 16 个列主浮点数创建一个矩阵。 */
    public static Mat4 ofColumnMajor(float... values) {
        Objects.requireNonNull(values, "values");
        if (values.length != 16) {
            throw new IllegalArgumentException("Mat4 requires exactly 16 floats, got " + values.length);
        }
        for (float value : values) {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException("Mat4 values must be finite");
            }
        }
        return new Mat4(values.clone());
    }

    /**
     * 右手透视投影，其中 OpenGL 式剪辑深度为 {@code [-1, 1]}。
     *
     * @param fovYRadians 垂直视场（弧度），单位 {@code (0, pi)}
     * @param aspect 宽度除以高度；积极的
     * @param near 近平面距离；积极的
     * @param far 远平面距离；大于接近
     */
    public static Mat4 perspective(float fovYRadians, float aspect, float near, float far) {
        if (!(fovYRadians > 0.0f) || !(fovYRadians < (float) Math.PI)) {
            throw new IllegalArgumentException("Vertical field of view must be in (0, pi) radians");
        }
        if (!(aspect > 0.0f) || !Float.isFinite(aspect)) {
            throw new IllegalArgumentException("Aspect ratio must be finite and positive");
        }
        if (!(near > 0.0f) || !(far > near) || !Float.isFinite(far)) {
            throw new IllegalArgumentException("Projection requires 0 < near < far");
        }
        float focal = (float) (1.0 / Math.tan(fovYRadians * 0.5));
        return new Mat4(new float[] {
                focal / aspect, 0, 0, 0,
                0, focal, 0, 0,
                0, 0, (far + near) / (near - far), -1,
                0, 0, (2.0f * far * near) / (near - far), 0
        });
    }

    /**
     * 右手观察视图矩阵。
     *
     * @throws IllegalArgumentException 如果眼睛等于目标或 {@code up} 平行于视图方向
     */
    public static Mat4 lookAt(Vec3 eye, Vec3 target, Vec3 up) {
        Objects.requireNonNull(eye, "eye");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(up, "up");
        Vec3 forwardVector = target.subtract(eye);
        if (forwardVector.lengthSquared() == 0.0) {
            throw new IllegalArgumentException("Camera eye and target must differ");
        }
        Vec3 forward = forwardVector.normalize();
        Vec3 rightVector = cross(forward, up);
        if (rightVector.lengthSquared() < 1.0e-12) {
            throw new IllegalArgumentException("Camera up vector must not be parallel to the view direction");
        }
        Vec3 right = rightVector.normalize();
        Vec3 trueUp = cross(right, forward);
        return new Mat4(new float[] {
                (float) right.x(), (float) trueUp.x(), (float) -forward.x(), 0.0f,
                (float) right.y(), (float) trueUp.y(), (float) -forward.y(), 0.0f,
                (float) right.z(), (float) trueUp.z(), (float) -forward.z(), 0.0f,
                (float) -dot(right, eye), (float) -dot(trueUp, eye), (float) dot(forward, eye), 1.0f
        });
    }

    /** 返回从零开始的行和列处的元素。 */
    public float get(int row, int column) {
        if (row < 0 || row > 3 || column < 0 || column > 3) {
            throw new IndexOutOfBoundsException("Mat4 indices must be in [0, 3]");
        }
        return values[column * 4 + row];
    }

    /** 按列优先顺序返回防御副本。 */
    public float[] toColumnMajor() {
        return values.clone();
    }

    /** 用于免分配统一上传的只读列主支持视图。 */
    public float[] toColumnMajorUnsafe() {
        return values;
    }

    /** 返回 {@code this * right}。 */
    public Mat4 multiply(Mat4 right) {
        Objects.requireNonNull(right, "right");
        float[] result = new float[16];
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0.0f;
                for (int k = 0; k < 4; k++) {
                    sum += get(row, k) * right.get(k, column);
                }
                result[column * 4 + row] = sum;
            }
        }
        return new Mat4(result);
    }

    /**
     * 将点转换为 {@code (x, y, z, 1)} 并返回前三个结果组件，没有透视划分。
     */
    public Vec3 transformPoint(Vec3 point) {
        Objects.requireNonNull(point, "point");
        double x = point.x();
        double y = point.y();
        double z = point.z();
        return new Vec3(
                get(0, 0) * x + get(0, 1) * y + get(0, 2) * z + get(0, 3),
                get(1, 0) * x + get(1, 1) * y + get(1, 2) * z + get(1, 3),
                get(2, 0) * x + get(2, 1) * y + get(2, 2) * z + get(2, 3));
    }

    private static Vec3 cross(Vec3 left, Vec3 right) {
        return new Vec3(
                left.y() * right.z() - left.z() * right.y(),
                left.z() * right.x() - left.x() * right.z(),
                left.x() * right.y() - left.y() * right.x());
    }

    private static double dot(Vec3 left, Vec3 right) {
        return left.x() * right.x() + left.y() * right.y() + left.z() * right.z();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Mat4 matrix && Arrays.equals(values, matrix.values);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(values);
    }
}
