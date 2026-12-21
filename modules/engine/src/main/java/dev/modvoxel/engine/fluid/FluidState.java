package dev.modvoxel.engine.fluid;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;

import java.util.Objects;

/**
 * 一个流体单元格的快照不可变。
 *
 * @param fluid 已注册流体定义
 * @param blockState 单元的具体方块状态
 * @param level 当前水平；{@link FluidSettings#sourceLevel()} 为来源
 * @param falling 单元格是否为下降柱
 * @param surfaceHeight 相对于 {@code [0, 1]} 的视觉和碰撞表面高度
 * 方块的最小 Y
 */
public record FluidState(
        Fluid fluid,
        BlockState blockState,
        int level,
        boolean falling,
        double surfaceHeight) {

    public FluidState {
        Objects.requireNonNull(fluid, "fluid");
        Objects.requireNonNull(blockState, "blockState");
        if (level < 1) {
            throw new IllegalArgumentException("Fluid level must be positive");
        }
        if (!Double.isFinite(surfaceHeight) || surfaceHeight < 0.0 || surfaceHeight > 1.0) {
            throw new IllegalArgumentException("surfaceHeight must be finite and in [0, 1]");
        }
    }

    public FluidSettings settings() {
        return fluid.settings();
    }

    /** 对于流体源级别的非下降单元格来说是正确的。 */
    public boolean source() {
        return !falling && level == fluid.settings().sourceLevel();
    }

    /** 对于 {@code blockY} 处的单元格，流体表面在世界坐标中的高度。 */
    public double surfaceY(int blockY) {
        return blockY + surfaceHeight;
    }
}
