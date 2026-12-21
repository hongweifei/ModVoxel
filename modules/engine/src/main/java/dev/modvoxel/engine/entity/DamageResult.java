package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.ItemStack;

import java.util.List;
import java.util.Objects;

/**
 * 破坏尝试的结果。
 *
 * @param damaged 生命值是否降低
 * @param appliedDamage 实际伤害从健康中扣除
 * @param killed 实体是否死亡（并从世界中移除）
 * @param remainingHealth 尝试后的健康状况
 * @param drops 物品因死亡监听器而叠加到 {@link EntityDeathEvent}；空除非
 * 实体死了
 */
public record DamageResult(
        boolean damaged,
        double appliedDamage,
        boolean killed,
        double remainingHealth,
        List<ItemStack> drops) {

    public DamageResult {
        if (!Double.isFinite(appliedDamage) || appliedDamage < 0.0) {
            throw new IllegalArgumentException("appliedDamage must be finite and non-negative");
        }
        if (!Double.isFinite(remainingHealth) || remainingHealth < 0.0) {
            throw new IllegalArgumentException("remainingHealth must be finite and non-negative");
        }
        Objects.requireNonNull(drops, "drops");
        drops = List.copyOf(drops);
    }

    /** 返回表示在 {@code currentHealth} 处忽略的伤害尝试的结果。 */
    public static DamageResult ignored(double currentHealth) {
        return new DamageResult(false, 0.0, false, Math.max(0.0, currentHealth), List.of());
    }
}
