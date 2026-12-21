package dev.modvoxel.api.collision;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * 不可变的方块-局部碰撞或轮廓几何体表示为轴对齐框的联合。
 *
 * <p>框坐标采用方块本地单位：{@code (0, 0, 0)} 是方块的最小角，{@code (1, 1, 1)} 是最大角。形状按 {@code BlockState} 进行缓存，因此热碰撞和光线投射路径仅迭代框数组而从不分配。</p>
 */
public final class VoxelShape {

    /** 方块局部坐标中的一个轴对齐框。 */
    public record Box(
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ) {

        public Box {
            if (!Double.isFinite(minX) || !Double.isFinite(minY) || !Double.isFinite(minZ)
                    || !Double.isFinite(maxX) || !Double.isFinite(maxY) || !Double.isFinite(maxZ)) {
                throw new IllegalArgumentException("Voxel shape box coordinates must be finite");
            }
            if (minX < 0.0 || minY < 0.0 || minZ < 0.0
                    || maxX > 1.0 || maxY > 1.0 || maxZ > 1.0) {
                throw new IllegalArgumentException(
                        "Voxel shape box must stay inside the block [0, 1] cube: " + this);
            }
            if (minX >= maxX || minY >= maxY || minZ >= maxZ) {
                throw new IllegalArgumentException(
                        "Voxel shape box must have positive extent on every axis: " + this);
            }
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

        public boolean intersects(
                double otherMinX, double otherMinY, double otherMinZ,
                double otherMaxX, double otherMaxY, double otherMaxZ) {
            return minX < otherMaxX && maxX > otherMinX
                    && minY < otherMaxY && maxY > otherMinY
                    && minZ < otherMaxZ && maxZ > otherMinZ;
        }
    }

    private static final Box UNIT_BOX = new Box(0, 0, 0, 1, 1, 1);

    /** 无几何形状：无碰撞，无轮廓。 */
    public static final VoxelShape EMPTY = new VoxelShape(new Box[0]);

    /** 一个完整的单位立方体。 */
    public static final VoxelShape FULL_CUBE = new VoxelShape(new Box[] {UNIT_BOX});

    private final Box[] boxes;
    private final double minX;
    private final double minY;
    private final double minZ;
    private final double maxX;
    private final double maxY;
    private final double maxZ;
    private final boolean fullCube;

    private VoxelShape(Box[] boxes) {
        this.boxes = boxes;
        if (boxes.length == 0) {
            this.minX = 0.0;
            this.minY = 0.0;
            this.minZ = 0.0;
            this.maxX = 0.0;
            this.maxY = 0.0;
            this.maxZ = 0.0;
            this.fullCube = false;
            return;
        }
        double loX = Double.POSITIVE_INFINITY;
        double loY = Double.POSITIVE_INFINITY;
        double loZ = Double.POSITIVE_INFINITY;
        double hiX = Double.NEGATIVE_INFINITY;
        double hiY = Double.NEGATIVE_INFINITY;
        double hiZ = Double.NEGATIVE_INFINITY;
        for (Box box : boxes) {
            loX = Math.min(loX, box.minX);
            loY = Math.min(loY, box.minY);
            loZ = Math.min(loZ, box.minZ);
            hiX = Math.max(hiX, box.maxX);
            hiY = Math.max(hiY, box.maxY);
            hiZ = Math.max(hiZ, box.maxZ);
        }
        this.minX = loX;
        this.minY = loY;
        this.minZ = loZ;
        this.maxX = hiX;
        this.maxY = hiY;
        this.maxZ = hiZ;
        this.fullCube = boxes.length == 1 && boxes[0].equals(UNIT_BOX);
    }

    /** 从一个或多个盒子创建一个形状。重复的框被删除。 */
    public static VoxelShape of(Box... boxes) {
        Objects.requireNonNull(boxes, "boxes");
        if (boxes.length == 0) {
            return EMPTY;
        }
        List<Box> unique = new ArrayList<>(boxes.length);
        for (Box box : boxes) {
            Objects.requireNonNull(box, "box");
            if (!unique.contains(box)) {
                unique.add(box);
            }
        }
        if (unique.size() == 1 && unique.get(0).equals(UNIT_BOX)) {
            return FULL_CUBE;
        }
        return new VoxelShape(unique.toArray(Box[]::new));
    }

    /** 创建一个包含一个盒子的形状。 */
    public static VoxelShape box(
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ) {
        return of(new Box(minX, minY, minZ, maxX, maxY, maxZ));
    }

    /** 从方块的十六分之一创建一个盒子形状。 */
    public static VoxelShape pixels(
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ) {
        return box(minX / 16.0, minY / 16.0, minZ / 16.0,
                maxX / 16.0, maxY / 16.0, maxZ / 16.0);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** 返回此形状中的不可变框。调用者不得修改返回的数组。 */
    public Box[] boxes() {
        return boxes;
    }

    public boolean isEmpty() {
        return boxes.length == 0;
    }

    public boolean isFullCube() {
        return fullCube;
    }

    public int boxCount() {
        return boxes.length;
    }

    public double minX() {
        return minX;
    }

    public double minY() {
        return minY;
    }

    public double minZ() {
        return minZ;
    }

    public double maxX() {
        return maxX;
    }

    public double maxY() {
        return maxY;
    }

    public double maxZ() {
        return maxZ;
    }

    /** 返回该形状与 {@code other} 的并集；当 {@code other} 为空时返回此值。 */
    public VoxelShape union(VoxelShape other) {
        Objects.requireNonNull(other, "other");
        if (other.isEmpty()) {
            return this;
        }
        if (this.isEmpty()) {
            return other;
        }
        if (this == other) {
            return this;
        }
        Box[] combined = Arrays.copyOf(boxes, boxes.length + other.boxes.length);
        System.arraycopy(other.boxes, 0, combined, boxes.length, other.boxes.length);
        return of(combined);
    }

    /** 当任何盒子与给定的方块本地盒子相交时为真。 */
    public boolean intersects(
            double otherMinX, double otherMinY, double otherMinZ,
            double otherMaxX, double otherMaxY, double otherMaxZ) {
        for (Box box : boxes) {
            if (box.intersects(otherMinX, otherMinY, otherMinZ, otherMaxX, otherMaxY, otherMaxZ)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof VoxelShape shape && Arrays.equals(boxes, shape.boxes);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(boxes);
    }

    @Override
    public String toString() {
        return "VoxelShape" + Arrays.toString(boxes);
    }

    /** 用于多盒子形状的可变构建器。 */
    public static final class Builder {
        private final List<Box> boxes = new ArrayList<>(4);

        private Builder() {
        }

        public Builder box(
                double minX, double minY, double minZ,
                double maxX, double maxY, double maxZ) {
            boxes.add(new Box(minX, minY, minZ, maxX, maxY, maxZ));
            return this;
        }

        public Builder pixels(
                int minX, int minY, int minZ,
                int maxX, int maxY, int maxZ) {
            return box(minX / 16.0, minY / 16.0, minZ / 16.0,
                    maxX / 16.0, maxY / 16.0, maxZ / 16.0);
        }

        public Builder union(VoxelShape shape) {
            Objects.requireNonNull(shape, "shape");
            for (Box box : shape.boxes()) {
                boxes.add(box);
            }
            return this;
        }

        public VoxelShape build() {
            if (boxes.isEmpty()) {
                return EMPTY;
            }
            return VoxelShape.of(boxes.toArray(Box[]::new));
        }
    }
}
