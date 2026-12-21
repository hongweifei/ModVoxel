package dev.modvoxel.api.math;

/**
 * 不可变的双精度 3D 向量。所有组件都必须是有限的。
 */
public record Vec3(double x, double y, double z) {

    public static final Vec3 ZERO = new Vec3(0.0, 0.0, 0.0);

    public Vec3 {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Vec3 components must be finite: (" + x + ", " + y + ", " + z + ")");
        }
        // 标准化负零，使值相等和散列匹配数学向量相等。
        x = x == 0.0 ? 0.0 : x;
        y = y == 0.0 ? 0.0 : y;
        z = z == 0.0 ? 0.0 : z;
    }

    public Vec3 add(Vec3 other) {
        return new Vec3(x + other.x, y + other.y, z + other.z);
    }

    public Vec3 add(double dx, double dy, double dz) {
        return new Vec3(x + dx, y + dy, z + dz);
    }

    public Vec3 subtract(Vec3 other) {
        return new Vec3(x - other.x, y - other.y, z - other.z);
    }

    public Vec3 scale(double factor) {
        return new Vec3(x * factor, y * factor, z * factor);
    }

    public double lengthSquared() {
        return x * x + y * y + z * z;
    }

    public double length() {
        return Math.sqrt(lengthSquared());
    }

    /**
     * 返回相同方向的单位向量。
     *
     * @throws IllegalStateException 如果这个向量的长度为零
     */
    public Vec3 normalize() {
        double length = length();
        if (length == 0.0) {
            throw new IllegalStateException("Cannot normalize a zero-length vector");
        }
        return new Vec3(x / length, y / length, z / length);
    }

    public double distanceTo(Vec3 other) {
        return subtract(other).length();
    }

    public static Vec3 of(double x, double y, double z) {
        return new Vec3(x, y, z);
    }
}
