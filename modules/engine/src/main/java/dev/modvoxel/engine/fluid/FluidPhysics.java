package dev.modvoxel.engine.fluid;

import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 每个刻流体由世界实体和客户端玩家身体共享的游戏玩法：进入/退出事件以及由 {@link FluidSettings#damagePerSecond()} 配置的周期性接触伤害。
 */
public final class FluidPhysics {

    private FluidPhysics() {
    }

    /**
     * 更新流体过渡并在刻上施加可被流体伤害间隔整除的接触伤害。移动后每实体刻呼叫一次。
     */
    public static void tickEntity(World world, Entity entity, long currentTick) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        if (entity.isDead()) {
            return;
        }
        tickEntity(world, entity, currentTick, EntityPhysics.liquidContact(world, entity));
    }

    /** {@link #tickEntity(World, Entity, long)} 的变体重用采样的流体联系人。 */
    public static void tickEntity(World world, Entity entity, long currentTick, FluidContact contact) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(contact, "contact");
        if (entity.isDead()) {
            return;
        }
        FluidEvents.update(world, entity, contact);
        if (!contact.touching() || contact.fluid().isEmpty()) {
            return;
        }
        FluidSettings settings = contact.fluidState().settings();
        if (settings.damagePerSecond() <= 0.0) {
            return;
        }
        int interval = settings.damageIntervalTicks();
        if (currentTick <= 0 || currentTick % interval != 0) {
            return;
        }
        double damage = settings.damagePerSecond() * interval / 20.0;
        Combat.damage(world, entity, DamageSource.of(DamageKind.CONTACT), damage);
    }

    /**
     * 对帧驱动的客户端主体应用按经过的刻缩放的接触伤害。{@code ticks} 是累计模拟刻计数；事件每次调用都会更新。
     */
    public static void updateContact(
            World world, Entity entity, FluidContact contact, long ticks, double elapsedTicks) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(contact, "contact");
        if (entity.isDead()) {
            return;
        }
        FluidEvents.update(world, entity, contact);
        if (!contact.touching() || contact.fluid().isEmpty()) {
            return;
        }
        FluidSettings settings = contact.fluidState().settings();
        if (settings.damagePerSecond() <= 0.0 || elapsedTicks <= 0.0) {
            return;
        }
        int interval = settings.damageIntervalTicks();
        long previousBucket = (ticks - (long) Math.ceil(elapsedTicks)) / interval;
        long currentBucket = ticks / interval;
        if (currentBucket <= previousBucket || currentBucket <= 0) {
            return;
        }
        double damage = settings.damagePerSecond() * interval / 20.0 * (currentBucket - previousBucket);
        Combat.damage(world, entity, DamageSource.of(DamageKind.CONTACT), damage);
    }
}
