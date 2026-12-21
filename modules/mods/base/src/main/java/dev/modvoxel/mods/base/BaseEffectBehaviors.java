package dev.modvoxel.mods.base;

import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.gameplay.MobEffectBehavior;
import dev.modvoxel.api.gameplay.MobEffectContext;

/** 官方基础状态效果的确定性周期行为（中毒/凋零/生命恢复）。 */
final class BaseEffectBehaviors {

    private BaseEffectBehaviors() {
    }

    static MobEffectBehavior forPath(String path) {
        return switch (path) {
            case "poison" -> periodic(25, false, 1.0, DamageKind.MAGIC, 1.0);
            case "wither" -> periodic(40, false, 1.0, DamageKind.MAGIC, 0.0);
            case "regeneration" -> periodic(50, true, 1.0, DamageKind.MAGIC, 0.0);
            default -> MobEffectBehavior.NONE;
        };
    }

    private static MobEffectBehavior periodic(
            int intervalTicks,
            boolean heal,
            double amount,
            DamageKind damageKind,
            double minimumHealth) {
        return new MobEffectBehavior() {
            @Override
            public void onTick(MobEffectContext context) {
                if (!context.isAlive() || (context.elapsedTicks() + 1) % intervalTicks != 0) {
                    return;
                }
                if (heal) {
                    context.heal(amount * (context.amplifier() + 1));
                } else if (context.health() > minimumHealth) {
                    context.damage(amount, DamageSource.of(damageKind));
                }
            }
        };
    }
}
