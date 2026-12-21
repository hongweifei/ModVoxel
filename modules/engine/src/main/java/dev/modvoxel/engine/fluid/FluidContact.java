package dev.modvoxel.engine.fluid;

import java.util.Optional;

/**
 * 针对实体的边界框和眼睛位置对流体进行采样的结果。
 *
 * @param fluid 选择流体单元格（如果有）
 * @param touching true 当边界框与至少一个流体单元格重叠时
 * @param eyeSubmerged true 当眼点位于所选流体表面下方时
 * @param submergedHeight 流体表面下方实体边界框的高度
 * @param surfaceY 所选流体曲面的世界 Y
 */
public record FluidContact(
        Optional<FluidState> fluid,
        boolean touching,
        boolean eyeSubmerged,
        double submergedHeight,
        double surfaceY) {

    public static final FluidContact NONE =
            new FluidContact(Optional.empty(), false, false, 0.0, Double.NaN);

    public FluidContact {
        fluid = fluid == null ? Optional.empty() : fluid;
        if (!Double.isFinite(submergedHeight) || submergedHeight < 0.0) {
            throw new IllegalArgumentException("submergedHeight must be finite and non-negative");
        }
        if (touching && fluid.isEmpty()) {
            throw new IllegalArgumentException("A touching contact requires a fluid state");
        }
    }

    public boolean isFluid() {
        return fluid.isPresent();
    }

    public FluidState fluidState() {
        return fluid.orElseThrow(() -> new IllegalStateException("No fluid in contact"));
    }

    /** {@code bodyHeight} 的实体的浸没部分，夹紧到 {@code [0, 1]}。 */
    public double submergedFraction(double bodyHeight) {
        if (!(bodyHeight > 0.0)) {
            return 0.0;
        }
        return Math.min(1.0, submergedHeight / bodyHeight);
    }
}
