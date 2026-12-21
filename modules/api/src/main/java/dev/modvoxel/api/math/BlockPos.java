package dev.modvoxel.api.math;

import java.util.Objects;

/**
 * 不可变整数方块坐标。
 */
public record BlockPos(int x, int y, int z) implements Comparable<BlockPos> {

    public static final BlockPos ORIGIN = new BlockPos(0, 0, 0);

    public BlockPos offset(int dx, int dy, int dz) {
        return new BlockPos(x + dx, y + dy, z + dz);
    }

    public BlockPos offset(Direction direction) {
        Objects.requireNonNull(direction, "direction");
        return new BlockPos(x + direction.stepX(), y + direction.stepY(), z + direction.stepZ());
    }

    public BlockPos above() {
        return new BlockPos(x, y + 1, z);
    }

    public BlockPos below() {
        return new BlockPos(x, y - 1, z);
    }

    /** 以双精度位置返回此方块的中心。 */
    public Vec3 center() {
        return new Vec3(x + 0.5, y + 0.5, z + 0.5);
    }

    @Override
    public int compareTo(BlockPos other) {
        int compared = Integer.compare(y, other.y);
        if (compared != 0) {
            return compared;
        }
        compared = Integer.compare(x, other.x);
        return compared != 0 ? compared : Integer.compare(z, other.z);
    }
}
