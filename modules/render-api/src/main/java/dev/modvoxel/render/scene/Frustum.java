package dev.modvoxel.render.scene;

import dev.modvoxel.api.math.Aabb;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 查看由 OpenGL 剪辑约定中的六个归一化平面表示的视锥体（内部是正半空间）。将 {@link #fromViewProjection(dev.modvoxel.render.math.Mat4)} 与将可见深度映射到 {@code [-w, w]} 的投影一起使用。
 */
public final class Frustum {

    /**
     * 归一化平面 {@code a*x + b*y + c*z + d = 0}；具有正符号距离的点位于截锥体内。
     */
    public record Plane(float a, float b, float c, float d) {

        public Plane {
            if (!Float.isFinite(a) || !Float.isFinite(b) || !Float.isFinite(c) || !Float.isFinite(d)) {
                throw new IllegalArgumentException("Plane coefficients must be finite");
            }
            float length = (float) Math.sqrt((double) a * a + (double) b * b + (double) c * c);
            if (length < 1.0e-9f) {
                throw new IllegalArgumentException("Plane normal must not be degenerate");
            }
            a /= length;
            b /= length;
            c /= length;
            d /= length;
        }

        public double signedDistance(double x, double y, double z) {
            return (double) a * x + (double) b * y + (double) c * z + d;
        }
    }

    private final float[] planeData = new float[24];
    private List<Plane> planes;

    /** 创建一个由 {@link #updateFromViewProjection} 填充的可重复使用的平截头体。 */
    public Frustum() {
    }

    /**
     * 从组合视图投影矩阵中提取六个视锥体平面。
     *
     * @throws IllegalArgumentException 如果矩阵产生简并平面
     */
    public static Frustum fromViewProjection(dev.modvoxel.render.math.Mat4 viewProjection) {
        Frustum frustum = new Frustum();
        frustum.updateFromViewProjection(viewProjection);
        return frustum;
    }

    /**
     * 从组合视图投影矩阵替换此视锥体的平面而不进行分配。
     *
     * @throws IllegalArgumentException 如果矩阵产生简并平面
     */
    public void updateFromViewProjection(dev.modvoxel.render.math.Mat4 viewProjection) {
        Objects.requireNonNull(viewProjection, "viewProjection");
        float r00 = viewProjection.get(0, 0);
        float r01 = viewProjection.get(0, 1);
        float r02 = viewProjection.get(0, 2);
        float r03 = viewProjection.get(0, 3);
        float r10 = viewProjection.get(1, 0);
        float r11 = viewProjection.get(1, 1);
        float r12 = viewProjection.get(1, 2);
        float r13 = viewProjection.get(1, 3);
        float r20 = viewProjection.get(2, 0);
        float r21 = viewProjection.get(2, 1);
        float r22 = viewProjection.get(2, 2);
        float r23 = viewProjection.get(2, 3);
        float r30 = viewProjection.get(3, 0);
        float r31 = viewProjection.get(3, 1);
        float r32 = viewProjection.get(3, 2);
        float r33 = viewProjection.get(3, 3);
        setPlane(0, r30 + r00, r31 + r01, r32 + r02, r33 + r03, "left");
        setPlane(1, r30 - r00, r31 - r01, r32 - r02, r33 - r03, "right");
        setPlane(2, r30 + r10, r31 + r11, r32 + r12, r33 + r13, "bottom");
        setPlane(3, r30 - r10, r31 - r11, r32 - r12, r33 - r13, "top");
        setPlane(4, r30 + r20, r31 + r21, r32 + r22, r33 + r23, "near");
        setPlane(5, r30 - r20, r31 - r21, r32 - r22, r33 - r23, "far");
        planes = null;
    }

    private void setPlane(int index, float a, float b, float c, float d, String name) {
        if (!Float.isFinite(a) || !Float.isFinite(b) || !Float.isFinite(c) || !Float.isFinite(d)) {
            throw new IllegalArgumentException("Degenerate " + name + " frustum plane");
        }
        float length = (float) Math.sqrt((double) a * a + (double) b * b + (double) c * c);
        if (length < 1.0e-9f) {
            throw new IllegalArgumentException("Degenerate " + name + " frustum plane");
        }
        int offset = index * 4;
        planeData[offset] = a / length;
        planeData[offset + 1] = b / length;
        planeData[offset + 2] = c / length;
        planeData[offset + 3] = d / length;
    }

    /** 六个标准化平面：左、右、下、上、近、远。 */
    public List<Plane> planes() {
        List<Plane> cached = planes;
        if (cached != null) {
            return cached;
        }
        List<Plane> built = new ArrayList<>(6);
        for (int i = 0; i < 6; i++) {
            int offset = i * 4;
            built.add(new Plane(
                    planeData[offset],
                    planeData[offset + 1],
                    planeData[offset + 2],
                    planeData[offset + 3]));
        }
        cached = List.copyOf(built);
        planes = cached;
        return cached;
    }

    /**
     * 针对轴对齐框的保守可见性测试（正顶点测试）。与平截头体相交或接触的盒子返回 true；盒子完全位于任何返回飞机 false 的负侧。
     */
    public boolean intersects(Aabb box) {
        Objects.requireNonNull(box, "box");
        double minX = box.minX();
        double minY = box.minY();
        double minZ = box.minZ();
        double maxX = box.maxX();
        double maxY = box.maxY();
        double maxZ = box.maxZ();
        float[] data = planeData;
        for (int i = 0; i < 24; i += 4) {
            float a = data[i];
            float b = data[i + 1];
            float c = data[i + 2];
            double x = a >= 0.0f ? maxX : minX;
            double y = b >= 0.0f ? maxY : minY;
            double z = c >= 0.0f ? maxZ : minZ;
            if ((double) a * x + (double) b * y + (double) c * z + data[i + 3] < 0.0) {
                return false;
            }
        }
        return true;
    }
}
