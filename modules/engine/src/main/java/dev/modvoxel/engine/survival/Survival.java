package dev.modvoxel.engine.survival;

import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.effect.StatusEffects;
import dev.modvoxel.engine.enchant.EnchantmentRuntime;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 每刻食物、饱和、耗尽、自然再生、饥饿和空气供应的生存规则。
 *
 * <p>确定性刻规则：</p>
 * <ol>
 * <li>每满 4.0 消耗一次；如果为正值，则饱和度下降 1，否则食物水平下降 1（固定为零）。</li>
 * <li>在刻可被 80 整除时：当生命值低于最大值时，食物水平至少 18 可以治愈 1 点生命值（并增加 1 点疲惫）；食物等级为零会造成 1 点饥饿伤害，绕过无敌和护甲。</li>
 * <li>如果负载区块中的实体的头部单元持有 {@code liquid}方块，则空气供应每刻减少 1；当 0 时，刻可以被 20 整除，造成 2 点溺水伤害，绕过无敌和护甲。否则，每刻需补充 5
 * 个空气，最多 300 个。</li>
 * </ol>
 */
public final class Survival {

    public static final float EXHAUSTION_THRESHOLD = 4.0f;
    public static final int REGEN_INTERVAL_TICKS = 80;
    public static final int REGEN_FOOD_LEVEL = 18;
    public static final float REGEN_EXHAUSTION = 1.0f;
    public static final int STARVE_INTERVAL_TICKS = 80;
    public static final double STARVE_DAMAGE = 1.0;
    public static final int DROWN_INTERVAL_TICKS = 20;
    public static final double DROWN_DAMAGE = 2.0;
    public static final int AIR_REFILL_PER_TICK = 5;

    private Survival() {
    }

    public static void tick(World world, Entity entity, long currentTick) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        if (entity.isDead()) {
            return;
        }
        tick(world, entity, currentTick, EntityPhysics.liquidContact(world, entity));
    }

    /**
     * {@link #tick(World, Entity, long)} 的变体重用由实体刻循环采样一次的流体接触。
     */
    public static void tick(World world, Entity entity, long currentTick, FluidContact fluidContact) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(fluidContact, "fluidContact");
        if (entity.isDead()) {
            return;
        }
        float exhaustion = entity.exhaustion();
        if (exhaustion >= EXHAUSTION_THRESHOLD) {
            while (exhaustion >= EXHAUSTION_THRESHOLD) {
                exhaustion -= EXHAUSTION_THRESHOLD;
                if (entity.saturation() > 0.0f) {
                    entity.setSaturation(Math.max(0.0f, entity.saturation() - 1.0f));
                } else if (entity.foodLevel() > 0) {
                    entity.setFoodLevel(entity.foodLevel() - 1);
                }
            }
            entity.setExhaustion(exhaustion);
        }

        if (currentTick > 0 && currentTick % REGEN_INTERVAL_TICKS == 0) {
            if (world.gameRules().getBoolean("naturalRegeneration")
                    && entity.foodLevel() >= REGEN_FOOD_LEVEL && entity.health() < entity.maxHealth()) {
                entity.setHealth(Math.min(entity.maxHealth(), entity.health() + 1.0));
                entity.addExhaustion(REGEN_EXHAUSTION);
            } else if (entity.foodLevel() == 0) {
                Combat.damage(
                        world,
                        entity,
                        DamageSource.of(DamageKind.STARVE).bypassingInvulnerability().bypassingArmor(),
                        STARVE_DAMAGE);
                if (entity.isDead()) {
                    return;
                }
            }
        }

        if (entity.getBoolean("aquatic", false)) {
            if (entity.airSupply() < Entity.MAX_AIR_SUPPLY) {
                entity.setAirSupply(Entity.MAX_AIR_SUPPLY);
            }
            return;
        }
        if (StatusEffects.waterBreathing(world, entity)) {
            entity.setAirSupply(Entity.MAX_AIR_SUPPLY);
            return;
        }
        if (isHeadSubmerged(fluidContact)) {
            int respiration = EnchantmentRuntime.levelOnEquipment(world, entity, "respiration");
            int drain = fluidContact.fluid().map(state -> state.settings().airDrainPerTick()).orElse(1);
            if (respiration > 0 && Math.floorMod(currentTick + entity.id(), respiration + 1) == 0) {
                drain = 0;
            }
            if (drain <= 0) {
                // 水下呼吸附魔在此刻免除空气消耗。
            } else if (entity.airSupply() > 0) {
                entity.setAirSupply(Math.max(0, entity.airSupply() - drain));
            } else if (currentTick > 0 && currentTick % DROWN_INTERVAL_TICKS == 0
                    && world.gameRules().getBoolean("drowningDamage")) {
                Combat.damage(
                        world,
                        entity,
                        DamageSource.of(DamageKind.DROWNING).bypassingInvulnerability().bypassingArmor(),
                        DROWN_DAMAGE);
            }
        } else if (entity.airSupply() < Entity.MAX_AIR_SUPPLY) {
            entity.setAirSupply(Math.min(
                    Entity.MAX_AIR_SUPPLY, entity.airSupply() + AIR_REFILL_PER_TICK));
        }
    }

    private static boolean isHeadSubmerged(FluidContact contact) {
        return contact.eyeSubmerged()
                && contact.fluid().map(state -> state.settings().drowns()).orElse(true);
    }
}
