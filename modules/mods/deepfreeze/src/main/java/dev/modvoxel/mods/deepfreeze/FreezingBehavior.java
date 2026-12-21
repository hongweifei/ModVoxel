package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.gameplay.MobEffectBehavior;
import dev.modvoxel.api.gameplay.MobEffectContext;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.TagKey;

import java.util.Objects;

/**
 * 原始冻结状态影响行为。
 *
 * <p>受影响的实体在 140 刻上逐渐减慢至 50％的水平速度，通过命名空间的视觉标志摇晃，并且在 140 刻之后每 40 刻受到 1.5 点伤害（针对标记为易受攻击的实体类型为 5 倍）。实体标记为免疫的类型既不会减慢速度，也不会受到伤害，也不会收到摇旗。伤害使用 {@link DamageKind#FREEZE} 并绕过常规的无敌窗口，因此周期性的刻不会被近战攻击吞噬。</p>
 *
 * <p>基于设备的保护（皮革装甲）和火灾/熔岩消除尚未建模，因为引擎还没有设备或温度系统。</p>
 */
final class FreezingBehavior implements MobEffectBehavior {

    static final int SLOW_RAMP_TICKS = 140;
    static final int DAMAGE_INTERVAL_TICKS = 40;
    static final double BASE_DAMAGE = 1.5;
    static final double VULNERABLE_MULTIPLIER = 5.0;
    static final double MAX_SLOW_FRACTION = 0.5;

    private final TagKey<EntityType> immuneTag;
    private final TagKey<EntityType> vulnerableTag;

    FreezingBehavior(TagKey<EntityType> immuneTag, TagKey<EntityType> vulnerableTag) {
        this.immuneTag = Objects.requireNonNull(immuneTag, "immuneTag");
        this.vulnerableTag = Objects.requireNonNull(vulnerableTag, "vulnerableTag");
    }

    @Override
    public void onApplied(MobEffectContext context) {
        context.setVisualFlag(DeepFreezeContent.FREEZING_SHAKING_FLAG, !context.isEntityTypeTagged(immuneTag));
    }

    @Override
    public void onRemoved(MobEffectContext context) {
        context.setVisualFlag(DeepFreezeContent.FREEZING_SHAKING_FLAG, false);
    }

    @Override
    public void onTick(MobEffectContext context) {
        if (context.isEntityTypeTagged(immuneTag)) {
            context.setVisualFlag(DeepFreezeContent.FREEZING_SHAKING_FLAG, false);
            return;
        }
        context.setVisualFlag(DeepFreezeContent.FREEZING_SHAKING_FLAG, true);
        int elapsed = context.elapsedTicks();
        if (elapsed < SLOW_RAMP_TICKS) {
            double previousFactor = 1.0 - MAX_SLOW_FRACTION * (elapsed / (double) SLOW_RAMP_TICKS);
            double nextFactor = 1.0 - MAX_SLOW_FRACTION * ((elapsed + 1) / (double) SLOW_RAMP_TICKS);
            double ratio = nextFactor / previousFactor;
            Vec3 velocity = context.velocity();
            context.setVelocity(new Vec3(velocity.x() * ratio, velocity.y(), velocity.z() * ratio));
        }
        if (elapsed >= SLOW_RAMP_TICKS && (elapsed - SLOW_RAMP_TICKS) % DAMAGE_INTERVAL_TICKS == 0) {
            double multiplier = context.isEntityTypeTagged(vulnerableTag) ? VULNERABLE_MULTIPLIER : 1.0;
            context.damage(
                    BASE_DAMAGE * multiplier,
                    DamageSource.of(DamageKind.FREEZE).bypassingInvulnerability());
        }
    }
}
