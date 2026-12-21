package dev.modvoxel.engine.entity;

/**
 * 射弹的飞行参数。
 *
 * @param gravity 每刻平方方块的向下加速度；有限且非负
 * @param drag 每刻的乘法速度因子；有限且在 {@code (0, 1]}
 * @param maxAgeTicks 最大寿命在刻；在 {@code [1, 1200]}
 */
public record ProjectileProperties(double gravity, double drag, int maxAgeTicks) {

    public static final ProjectileProperties DEFAULT = new ProjectileProperties(0.03, 0.99, 200);

    public ProjectileProperties {
        if (!Double.isFinite(gravity) || gravity < 0.0) {
            throw new IllegalArgumentException("Projectile gravity must be finite and non-negative");
        }
        if (!Double.isFinite(drag) || drag <= 0.0 || drag > 1.0) {
            throw new IllegalArgumentException("Projectile drag must be finite and in (0, 1]");
        }
        if (maxAgeTicks < 1 || maxAgeTicks > 1200) {
            throw new IllegalArgumentException("Projectile maxAgeTicks must be in [1, 1200]");
        }
    }
}
