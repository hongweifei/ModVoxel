package dev.modvoxel.api.math;

import java.util.Objects;

/**
 * 不可变的轴对齐边界框。包括最小坐标；最大坐标仅适用于遏制和重叠测试。仅在边缘或拐角处接触的框不被视为相交，这与扫掠碰撞分辨率相匹配。
 */
public record Aabb(
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ) {

    public Aabb {
        if (!Double.isFinite(minX) || !Double.isFinite(minY) || !Double.isFinite(minZ)
                || !Double.isFinite(maxX) || !Double.isFinite(maxY) || !Double.isFinite(maxZ)) {
            throw new IllegalArgumentException("Aabb bounds must be finite");
        }
        if (maxX < minX || maxY < minY || maxZ < minZ) {
            throw new IllegalArgumentException("Aabb maximum bounds must not be less than minimum bounds");
        }
    }

    /** 返回方块单元格的单位框。 */
    public static Aabb ofBlock(int x, int y, int z) {
        return new Aabb(x, y, z, x + 1.0, y + 1.0, z + 1.0);
    }

    public static Aabb ofBlock(BlockPos pos) {
        Objects.requireNonNull(pos, "pos");
        return ofBlock(pos.x(), pos.y(), pos.z());
    }

    /** 返回在某个位置水平居中的给定宽度和高度的框。 */
    public static Aabb ofEntity(Vec3 position, double width, double height) {
        if (!(width > 0.0) || !(height > 0.0)) {
            throw new IllegalArgumentException("Entity dimensions must be positive");
        }
        double halfWidth = width * 0.5;
        return new Aabb(
                position.x() - halfWidth,
                position.y(),
                position.z() - halfWidth,
                position.x() + halfWidth,
                position.y() + height,
                position.z() + halfWidth);
    }

    public double width() {
        return maxX - minX;
    }

    public double height() {
        return maxY - minY;
    }

    public double depth() {
        return maxZ - minZ;
    }

    public Aabb offset(double dx, double dy, double dz) {
        return new Aabb(minX + dx, minY + dy, minZ + dz, maxX + dx, maxY + dy, maxZ + dz);
    }

    public Aabb expand(double amount) {
        return new Aabb(minX - amount, minY - amount, minZ - amount, maxX + amount, maxY + amount, maxZ + amount);
    }

    /** 当两个盒子的内部在所有三个轴上严格重叠时，返回 true。 */
    public boolean intersects(Aabb other) {
        return minX < other.maxX && maxX > other.minX
                && minY < other.maxY && maxY > other.minY
                && minZ < other.maxZ && maxZ > other.minZ;
    }

    /** 当点位于此框内部或边界上时，返回 true。 */
    public boolean contains(Vec3 point) {
        return point.x() >= minX && point.x() <= maxX
                && point.y() >= minY && point.y() <= maxY
                && point.z() >= minZ && point.z() <= maxZ;
    }
}
