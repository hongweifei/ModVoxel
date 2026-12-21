package dev.modvoxel.client.world;

import dev.modvoxel.api.math.Direction;
import dev.modvoxel.client.world.BlockVisuals.BlockBox;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;

import java.util.List;

/**
 * 每个体素和实体网格构建器共享面角布局、定向着色和多框遮挡规则。方向已订购 {@link Direction#ordinal()}。
 */
public final class BlockFaceGeometry {

    public static final float EPSILON = 1.0e-4f;
    public static final Direction[] DIRECTIONS = Direction.values();
    public static final float[] FACE_SHADE = {0.55f, 1.0f, 0.80f, 0.72f, 0.65f, 0.85f};

    /** 每个面的角位置：按图集 UV 角顺序排列的四个 xyz 三元组。 */
    public static final int[][] CORNER_XYZ = {
            {0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1},
            {0, 1, 0, 0, 1, 1, 1, 1, 1, 1, 1, 0},
            {0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0, 0},
            {1, 0, 1, 1, 1, 1, 0, 1, 1, 0, 0, 1},
            {0, 0, 1, 0, 1, 1, 0, 1, 0, 0, 0, 0},
            {1, 0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1}
    };

    /** 每个面 UV 角旗：四对（uFlag，vFlag）。 */
    public static final float[][] CORNER_UV = {
            {0, 0, 1, 0, 1, 1, 0, 1},
            {0, 0, 0, 1, 1, 1, 1, 0},
            {0, 1, 0, 0, 1, 0, 1, 1},
            {0, 1, 0, 0, 1, 0, 1, 1},
            {0, 1, 0, 0, 1, 0, 1, 1},
            {0, 1, 0, 0, 1, 0, 1, 1}
    };

    private BlockFaceGeometry() {
    }

    /** 当 {@code direction} {@code box} 的面位于晶胞边界上时为真。 */
    public static boolean isExteriorFace(BlockBox box, Direction direction) {
        return switch (direction) {
            case DOWN -> box.minY() <= EPSILON;
            case UP -> box.maxY() >= 1.0f - EPSILON;
            case NORTH -> box.minZ() <= EPSILON;
            case SOUTH -> box.maxZ() >= 1.0f - EPSILON;
            case WEST -> box.minX() <= EPSILON;
            case EAST -> box.maxX() >= 1.0f - EPSILON;
        };
    }

    /**
     * 当相同形状的另一个盒子从对面的整个面部矩形上接触此盒子的面时，返回 true，使该面成为内部隐藏表面。部分重叠保留了面，因此楼梯/墙壁/锥形盒子的暴露几何形状永远不会被删除。
     */
    public static boolean coveredBySibling(List<ShapeBox> boxes, int boxIndex, Direction direction) {
        if (boxes.size() <= 1) {
            return false;
        }
        BlockBox box = boxes.get(boxIndex).box();
        float plane;
        float minA;
        float minB;
        float maxA;
        float maxB;
        switch (direction) {
            case DOWN, UP -> {
                plane = direction == Direction.UP ? box.maxY() : box.minY();
                minA = box.minX();
                maxA = box.maxX();
                minB = box.minZ();
                maxB = box.maxZ();
            }
            case NORTH, SOUTH -> {
                plane = direction == Direction.SOUTH ? box.maxZ() : box.minZ();
                minA = box.minX();
                maxA = box.maxX();
                minB = box.minY();
                maxB = box.maxY();
            }
            case WEST, EAST -> {
                plane = direction == Direction.EAST ? box.maxX() : box.minX();
                minA = box.minY();
                maxA = box.maxY();
                minB = box.minZ();
                maxB = box.maxZ();
            }
            default -> throw new IllegalStateException();
        }
        for (int otherIndex = 0; otherIndex < boxes.size(); otherIndex++) {
            if (otherIndex == boxIndex) {
                continue;
            }
            BlockBox other = boxes.get(otherIndex).box();
            float otherPlane;
            float otherMinA;
            float otherMaxA;
            float otherMinB;
            float otherMaxB;
            switch (direction) {
                case DOWN, UP -> {
                    otherPlane = direction == Direction.UP ? other.minY() : other.maxY();
                    otherMinA = other.minX();
                    otherMaxA = other.maxX();
                    otherMinB = other.minZ();
                    otherMaxB = other.maxZ();
                }
                case NORTH, SOUTH -> {
                    otherPlane = direction == Direction.SOUTH ? other.minZ() : other.maxZ();
                    otherMinA = other.minX();
                    otherMaxA = other.maxX();
                    otherMinB = other.minY();
                    otherMaxB = other.maxY();
                }
                case WEST, EAST -> {
                    otherPlane = direction == Direction.EAST ? other.minX() : other.maxX();
                    otherMinA = other.minY();
                    otherMaxA = other.maxY();
                    otherMinB = other.minZ();
                    otherMaxB = other.maxZ();
                }
                default -> throw new IllegalStateException();
            }
            if (Math.abs(otherPlane - plane) > EPSILON) {
                continue;
            }
            if (otherMinA <= minA + EPSILON && otherMaxA >= maxA - EPSILON
                    && otherMinB <= minB + EPSILON && otherMaxB >= maxB - EPSILON) {
                return true;
            }
        }
        return false;
    }
}
