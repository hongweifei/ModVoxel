package dev.modvoxel.api.content;

import java.util.Objects;

/**
 * 实体类型的模拟相关属性。
 *
 * <p>前五个组件是基础身体属性；{@code attackDamage}、{@code rangedDamage} 和 {@code rangedIntervalTicks} 描述模组 AI 目标使用的战斗能力。五参数构造函数保留原始默认值（2.0 近战伤害、2.0 远程伤害、40 刻远程间隔）。</p>
 *
 * @param maxHealth 最大健康值；有限且正的
 * @param width 水平碰撞宽度；有限且正的
 * @param height 碰撞高度；有限且正的
 * @param movementSpeed 每刻的基本移动速度为方块；有限且非负
 * @param category 粗分类
 * @param attackDamage 每击近战伤害；有限且非负
 * @param rangedDamage 基础远程攻击伤害；有限且非负
 * @param rangedIntervalTicks 刻远程攻击之间；在 {@code [1, 1200]}
 */
public record EntitySettings(
        double maxHealth,
        double width,
        double height,
        double movementSpeed,
        EntityCategory category,
        double attackDamage,
        double rangedDamage,
        int rangedIntervalTicks) {

    public static final double DEFAULT_ATTACK_DAMAGE = 2.0;
    public static final double DEFAULT_RANGED_DAMAGE = 2.0;
    public static final int DEFAULT_RANGED_INTERVAL_TICKS = 40;

    public EntitySettings {
        ContentValidation.positiveFinite(maxHealth, "maxHealth must be finite and positive");
        ContentValidation.positiveFinite(width, "width must be finite and positive");
        ContentValidation.positiveFinite(height, "height must be finite and positive");
        ContentValidation.finiteNonNegative(
                movementSpeed, "movementSpeed must be finite and non-negative");
        Objects.requireNonNull(category, "category");
        ContentValidation.finiteNonNegative(
                attackDamage, "attackDamage must be finite and non-negative");
        ContentValidation.finiteNonNegative(
                rangedDamage, "rangedDamage must be finite and non-negative");
        if (rangedIntervalTicks < 1 || rangedIntervalTicks > 1200) {
            throw new IllegalArgumentException(
                    "rangedIntervalTicks must be in [1, 1200], got " + rangedIntervalTicks);
        }
    }

    /** 创建具有默认战斗属性的设置。 */
    public EntitySettings(
            double maxHealth,
            double width,
            double height,
            double movementSpeed,
            EntityCategory category) {
        this(
                maxHealth,
                width,
                height,
                movementSpeed,
                category,
                DEFAULT_ATTACK_DAMAGE,
                DEFAULT_RANGED_DAMAGE,
                DEFAULT_RANGED_INTERVAL_TICKS);
    }

}
