package dev.modvoxel.client.target;

import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 平台中立方块针对桌面和未来客户端共享的帮助程序。光线投射反映了原始桌面控制器：它沿着单位光线前进，跳过空气、液体和不可破坏的不可替换的方块，并报告命中方块加上之前用于放置的空单元。
 */
public final class Targeting {

    /** 即使硬度为零，打破方块所需的最短时间（以秒为单位）。 */
    public static final float MIN_BREAK_SECONDS = 0.05f;
    /** 当方块需要未持有的工具时，采矿惩罚倍数。 */
    public static final float MISSING_TOOL_PENALTY = 3.5f;
    /** 世界光线投射的结果。 */
    public record RayHit(BlockPos block, BlockPos adjacent, BlockState state) {
        public RayHit {
            Objects.requireNonNull(block, "block");
            Objects.requireNonNull(adjacent, "adjacent");
            Objects.requireNonNull(state, "state");
        }
    }

    private Targeting() {
    }

    /**
     * 使用体素形状的精确网格遍历，追踪从 {@code origin} 沿 {@code direction} 直至 {@code reach} 方块的射线。
     *
     * @return 第一个可定位的方块命中，或 null 当没有任何东西可以到达时
     */
    public static RayHit raycast(World world, Vec3 origin, Vec3 direction, float reach) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(direction, "direction");
        if (!Float.isFinite(reach) || reach <= 0.0f) {
            throw new IllegalArgumentException("Reach must be finite and positive, got " + reach);
        }
        if (!isFinite(origin) || !isFinite(direction)) {
            throw new IllegalArgumentException("Ray origin and direction must be finite");
        }
        double length = Math.sqrt(direction.x() * direction.x()
                + direction.y() * direction.y() + direction.z() * direction.z());
        if (length <= 1.0e-12) {
            throw new IllegalArgumentException("Ray direction must not be zero");
        }
        double dirX = direction.x() / length;
        double dirY = direction.y() / length;
        double dirZ = direction.z() / length;
        double originX = origin.x();
        double originY = origin.y();
        double originZ = origin.z();
        int blockX = (int) Math.floor(originX);
        int blockY = (int) Math.floor(originY);
        int blockZ = (int) Math.floor(originZ);
        int previousX = blockX;
        int previousY = blockY;
        int previousZ = blockZ;
        boolean hasPrevious = false;
        int stepX = dirX > 0.0 ? 1 : (dirX < 0.0 ? -1 : 0);
        int stepY = dirY > 0.0 ? 1 : (dirY < 0.0 ? -1 : 0);
        int stepZ = dirZ > 0.0 ? 1 : (dirZ < 0.0 ? -1 : 0);
        double tDeltaX = stepX == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dirX);
        double tDeltaY = stepY == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dirY);
        double tDeltaZ = stepZ == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dirZ);
        double tMaxX = stepX > 0 ? (blockX + 1 - originX) / dirX
                : (stepX < 0 ? (originX - blockX) / -dirX : Double.POSITIVE_INFINITY);
        double tMaxY = stepY > 0 ? (blockY + 1 - originY) / dirY
                : (stepY < 0 ? (originY - blockY) / -dirY : Double.POSITIVE_INFINITY);
        double tMaxZ = stepZ > 0 ? (blockZ + 1 - originZ) / dirZ
                : (stepZ < 0 ? (originZ - blockZ) / -dirZ : Double.POSITIVE_INFINITY);
        double doubleReach = reach;
        for (int iteration = 0; iteration < 1_000_000; iteration++) {
            if (world.containsY(blockY)) {
                BlockState state = world.getBlockState(blockX, blockY, blockZ);
                if (!state.equals(world.emptyState())) {
                    BlockSettings settings = state.block().settings();
                    if (!settings.liquid() && (settings.breakable() || settings.replaceable())) {
                        VoxelShape shape = state.outlineShape();
                        double hitT = shape.isEmpty()
                                ? rayUnitCube(originX, originY, originZ, dirX, dirY, dirZ, blockX, blockY, blockZ)
                                : rayShape(shape, originX, originY, originZ, dirX, dirY, dirZ,
                                        blockX, blockY, blockZ);
                        if (hitT >= 0.0 && hitT <= doubleReach) {
                            return new RayHit(
                                    new BlockPos(blockX, blockY, blockZ),
                                    new BlockPos(previousX, previousY, previousZ),
                                    state);
                        }
                    }
                }
            }
            previousX = blockX;
            previousY = blockY;
            previousZ = blockZ;
            hasPrevious = true;
            if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
                if (tMaxX > doubleReach) {
                    break;
                }
                blockX += stepX;
                tMaxX += tDeltaX;
            } else if (tMaxY <= tMaxZ) {
                if (tMaxY > doubleReach) {
                    break;
                }
                blockY += stepY;
                tMaxY += tDeltaY;
            } else {
                if (tMaxZ > doubleReach) {
                    break;
                }
                blockZ += stepZ;
                tMaxZ += tDeltaZ;
            }
            if (!hasPrevious) {
                previousX = blockX;
                previousY = blockY;
                previousZ = blockZ;
            }
        }
        return null;
    }

    private static double rayShape(
            VoxelShape shape,
            double originX, double originY, double originZ,
            double dirX, double dirY, double dirZ,
            int blockX, int blockY, int blockZ) {
        double best = -1.0;
        for (VoxelShape.Box box : shape.boxes()) {
            double t = rayBoxInterval(
                    originX, originY, originZ, dirX, dirY, dirZ,
                    blockX + box.minX(), blockY + box.minY(), blockZ + box.minZ(),
                    blockX + box.maxX(), blockY + box.maxY(), blockZ + box.maxZ());
            if (t >= 0.0 && (best < 0.0 || t < best)) {
                best = t;
            }
        }
        return best;
    }

    private static double rayUnitCube(
            double originX, double originY, double originZ,
            double dirX, double dirY, double dirZ,
            int blockX, int blockY, int blockZ) {
        return rayBoxInterval(
                originX, originY, originZ, dirX, dirY, dirZ,
                blockX, blockY, blockZ, blockX + 1.0, blockY + 1.0, blockZ + 1.0);
    }

    /** 返回最近的非负进入距离，或者当射线错过盒子时返回 -1。 */
    private static double rayBoxInterval(
            double originX, double originY, double originZ,
            double dirX, double dirY, double dirZ,
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ) {
        double near = Double.NEGATIVE_INFINITY;
        double far = Double.POSITIVE_INFINITY;
        if (Math.abs(dirX) < 1.0e-12) {
            if (originX < minX || originX > maxX) {
                return -1.0;
            }
        } else {
            double inverse = 1.0 / dirX;
            double first = (minX - originX) * inverse;
            double second = (maxX - originX) * inverse;
            if (first > second) {
                double swap = first;
                first = second;
                second = swap;
            }
            near = Math.max(near, first);
            far = Math.min(far, second);
        }
        if (Math.abs(dirY) < 1.0e-12) {
            if (originY < minY || originY > maxY) {
                return -1.0;
            }
        } else {
            double inverse = 1.0 / dirY;
            double first = (minY - originY) * inverse;
            double second = (maxY - originY) * inverse;
            if (first > second) {
                double swap = first;
                first = second;
                second = swap;
            }
            near = Math.max(near, first);
            far = Math.min(far, second);
        }
        if (Math.abs(dirZ) < 1.0e-12) {
            if (originZ < minZ || originZ > maxZ) {
                return -1.0;
            }
        } else {
            double inverse = 1.0 / dirZ;
            double first = (minZ - originZ) * inverse;
            double second = (maxZ - originZ) * inverse;
            if (first > second) {
                double swap = first;
                first = second;
                second = swap;
            }
            near = Math.max(near, first);
            far = Math.min(far, second);
        }
        if (near > far || far < 0.0) {
            return -1.0;
        }
        return Math.max(0.0, near);
    }

    /**
     * 计算方块状态和持有的工具堆栈的中断持续时间（以秒为单位）。
     *
     * <p>硬度零断裂在 {@link #MIN_BREAK_SECONDS}。否则持续时间为 {@code hardness * 1.5 * penalty / speed}：持有工具的采矿速度适用于方块所需工具（或不需要工具）有效；丢失/错误的工具适用 {@link #MISSING_TOOL_PENALTY} 和速度 1。不可破坏的方块返回正无穷大。</p>
     */
    public static float breakDurationSeconds(BlockState state, ItemStack heldStack) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(heldStack, "heldStack");
        BlockSettings settings = state.block().settings();
        if (!settings.breakable()) {
            return Float.POSITIVE_INFINITY;
        }
        if (settings.hardness() <= 0.0f) {
            return MIN_BREAK_SECONDS;
        }
        Optional<ToolClass> required = settings.requiredTool();
        Optional<ToolSpec> tool = heldStack.isEmpty()
                ? Optional.empty()
                : heldStack.item().settings().tool();
        boolean requiresTool = required.isPresent() && required.get() != ToolClass.NONE;
        boolean toolMatches = !requiresTool
                || tool.isPresent() && tool.get().toolClass() == required.get();
        float speed = 1.0f;
        if (tool.isPresent() && (!requiresTool || toolMatches)) {
            speed = Math.max(0.01f, tool.get().miningSpeed());
        }
        float penalty = toolMatches ? 1.0f : MISSING_TOOL_PENALTY;
        float seconds = settings.hardness() * 1.5f * penalty / speed;
        return Math.max(MIN_BREAK_SECONDS, seconds);
    }

    /** 目标状态的选择范围，源自其视觉形状包络线。 */
    public static BlockVisuals.BlockBox selectionBounds(BlockVisuals visuals, BlockState state) {
        Objects.requireNonNull(visuals, "visuals");
        Objects.requireNonNull(state, "state");
        return visuals.shape(state).envelope();
    }

    private static boolean isFinite(Vec3 vector) {
        return Double.isFinite(vector.x()) && Double.isFinite(vector.y()) && Double.isFinite(vector.z());
    }
}
