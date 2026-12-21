package dev.modvoxel.engine.combat;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.ArmorDamageEvent;
import dev.modvoxel.engine.entity.DamageResult;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityDamageEvent;
import dev.modvoxel.engine.entity.EntityDeathEvent;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 实体与内容无关的损坏分辨率。
 *
 * <p>语义，按顺序：</p>
 * <ol>
 * <li>零或负数、死亡目标和活动无敌窗口内的命中（默认情况下为 10 刻）将被忽略，而不发布事件。使用 {@code bypassesInvulnerability} 创建的源会跳过窗口检查。</li>
 * <li>{@link EntityDamageEvent} 已发布；取消它会使生命值、速度和刀枪不入保持不变。监听器可调整金额。</li>
 * <li>生命值下降，新的无敌窗口开始，并且提供的击退矢量会添加到目标的速度中。</li>
 * <li>当生命值为零时，会发布 {@link EntityDeathEvent}。取消它会使实体保持在 {@code min(1.0, maxHealth)} 状态。否则，效果会在没有删除回调的情况下被清除，实体被标记为死亡并从世界中删除。</li>
 * </ol>
 */
public final class Combat {

    /** 成功施加伤害后授予的无敌窗口，在刻。 */
    public static final int INVULNERABILITY_TICKS = 10;

    private Combat() {
    }

    public static DamageResult damage(
            World world,
            Entity target,
            DamageSource source,
            double amount,
            Vec3 knockback) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(knockback, "knockback");
        if (!Double.isFinite(amount) || amount < 0.0) {
            throw new IllegalArgumentException("Damage amount must be finite and non-negative");
        }
        if (amount == 0.0 || target.isDead()) {
            return DamageResult.ignored(target.health());
        }
        if (!source.bypassesInvulnerability() && target.invulnerabilityTicks() > 0) {
            return DamageResult.ignored(target.health());
        }

        EntityDamageEvent damageEvent = new EntityDamageEvent(world, target, source, amount);
        world.events().post(damageEvent);
        if (damageEvent.isCanceled()) {
            return DamageResult.ignored(target.health());
        }
        double effectiveAmount = damageEvent.amount();
        if (effectiveAmount == 0.0) {
            return DamageResult.ignored(target.health());
        }
        if (!source.bypassesArmor()) {
            effectiveAmount = applyArmor(world, target, effectiveAmount);
        }
        if (effectiveAmount < 0.0) {
            effectiveAmount = 0.0;
        }

        double remaining = Math.max(0.0, target.health() - effectiveAmount);
        target.setHealth(remaining);
        target.setInvulnerabilityTicks(INVULNERABILITY_TICKS);
        if (!knockback.equals(Vec3.ZERO)) {
            target.applyKnockback(knockback);
        }
        if (remaining > 0.0) {
            return new DamageResult(true, effectiveAmount, false, remaining, java.util.List.of());
        }

        EntityDeathEvent deathEvent = new EntityDeathEvent(world, target, source);
        world.events().post(deathEvent);
        if (deathEvent.isCanceled()) {
            double survivorHealth = Math.min(1.0, target.maxHealth());
            target.setHealth(survivorHealth);
            return new DamageResult(true, effectiveAmount, false, survivorHealth, java.util.List.of());
        }
        target.markDead();
        world.removeEntity(target.id());
        return new DamageResult(true, effectiveAmount, true, 0.0, deathEvent.drops());
    }

    public static DamageResult damage(World world, Entity target, DamageSource source, double amount) {
        return damage(world, target, source, amount, Vec3.ZERO);
    }

    /**
     * 使用装备的 HEAD/CHEST/LEGS/FEET 堆栈应用标准护甲减轻公式：{@code reduction = clamp(armor - damage / (2 + toughness / 4), armor * 0.2, 20) / 25}，然​​后在可取消的 {@link ArmorDamageEvent} 之后对每个可损坏护甲部件造成 {@code max(1, floor(incoming / 4))} 伤害。伤害超过最大伤害的棋子将从槽位中移除。
     */
    private static double applyArmor(World world, Entity target, double amount) {
        int armorPoints = 0;
        double toughness = 0.0;
        int equippedPieces = 0;
        EquipmentSlot[] armorSlots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (EquipmentSlot slot : armorSlots) {
            ItemStack stack = target.equipment(slot);
            if (stack.isEmpty()) {
                continue;
            }
            int points = stack.item().settings().armorPoints();
            if (points <= 0) {
                continue;
            }
            armorPoints += points;
            toughness += stack.item().settings().armorToughness();
            equippedPieces++;
        }
        if (equippedPieces == 0 || armorPoints <= 0) {
            return amount;
        }
        double divisor = 2.0 + toughness / 4.0;
        double effectiveArmor = Math.max(
                armorPoints * 0.2,
                Math.min(20.0, armorPoints - amount / divisor));
        double reduced = amount * (1.0 - effectiveArmor / 25.0);
        if (reduced < 0.0) {
            reduced = 0.0;
        }

        int durabilityDamage = Math.max(1, (int) Math.floor(amount / 4.0));
        for (EquipmentSlot slot : armorSlots) {
            ItemStack stack = target.equipment(slot);
            if (stack.isEmpty() || stack.item().settings().armorPoints() <= 0) {
                continue;
            }
            if (stack.item().maxDamage() <= 0) {
                continue;
            }
            ArmorDamageEvent armorEvent = new ArmorDamageEvent(
                    world, target, slot, stack, amount, durabilityDamage);
            world.events().post(armorEvent);
            if (armorEvent.isCanceled() || armorEvent.durabilityDamage() == 0) {
                continue;
            }
            int newDamage = stack.damage() + armorEvent.durabilityDamage();
            if (newDamage > stack.item().maxDamage()) {
                target.setEquipment(slot, ItemStack.EMPTY);
            } else {
                target.setEquipment(slot, stack.withDamage(newDamage));
            }
        }
        return reduced;
    }
}
