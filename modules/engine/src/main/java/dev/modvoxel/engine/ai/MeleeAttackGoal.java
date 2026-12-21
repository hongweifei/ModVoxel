package dev.modvoxel.engine.ai;

import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.function.BiPredicate;

/**
 * 追逐实体的当前目标并在触及范围内执行近战攻击回调。
 *
 * <p>{@code canEngage} 谓词让模组表达模式决策（例如“只有在接近或没有弹药时才近战”），而目标不知道具体内容。攻击冷却时间每刻倒计时一次，并在每次攻击后重置；新激活的目标一旦到达就会立即攻击。</p>
 */
public final class MeleeAttackGoal implements Goal {

    /** 执行实际的近战攻击。 */
    @FunctionalInterface
    public interface AttackAction {
        void attack(World world, Entity attacker, Entity target);
    }

    private final int priority;
    private final double speed;
    private final double attackReach;
    private final double chaseRange;
    private final int cooldownTicks;
    private final BiPredicate<Entity, Entity> canEngage;
    private final AttackAction action;
    private int cooldown;

    public MeleeAttackGoal(
            int priority,
            double speed,
            double attackReach,
            double chaseRange,
            int cooldownTicks,
            BiPredicate<Entity, Entity> canEngage,
            AttackAction action) {
        if (!Double.isFinite(speed) || speed < 0.0) {
            throw new IllegalArgumentException("Melee speed must be finite and non-negative");
        }
        if (!Double.isFinite(attackReach) || attackReach <= 0.0) {
            throw new IllegalArgumentException("Melee reach must be finite and positive");
        }
        if (!Double.isFinite(chaseRange) || chaseRange < attackReach) {
            throw new IllegalArgumentException("Chase range must be finite and at least the attack reach");
        }
        if (cooldownTicks < 1) {
            throw new IllegalArgumentException("Melee cooldown must be at least 1 tick");
        }
        this.priority = priority;
        this.speed = speed;
        this.attackReach = attackReach;
        this.chaseRange = chaseRange;
        this.cooldownTicks = cooldownTicks;
        this.canEngage = Objects.requireNonNull(canEngage, "canEngage");
        this.action = Objects.requireNonNull(action, "action");
    }

    @Override
    public int priority() {
        return priority;
    }

    @Override
    public boolean canStart(AiContext context) {
        return eligible(context);
    }

    @Override
    public void start(AiContext context) {
        cooldown = 0;
    }

    @Override
    public boolean shouldContinue(AiContext context) {
        return eligible(context);
    }

    @Override
    public void tick(AiContext context) {
        Entity entity = context.entity();
        Entity target = context.targetOrNull();
        if (target == null) {
            return;
        }
        if (cooldown > 0) {
            cooldown--;
        }
        double distance = entity.position().distanceTo(target.position());
        if (distance > attackReach) {
            AiMovement.travelToward(context.world(), entity, target.position(), speed);
            return;
        }
        AiMovement.stop(context.world(), entity);
        if (cooldown == 0) {
            action.attack(context.world(), entity, target);
            cooldown = cooldownTicks;
        }
    }

    @Override
    public void stop(AiContext context) {
        cooldown = 0;
    }

    private boolean eligible(AiContext context) {
        Entity target = context.targetOrNull();
        if (target == null || !target.isAlive()) {
            return false;
        }
        double distance = context.entity().position().distanceTo(target.position());
        return distance <= chaseRange && canEngage.test(context.entity(), target);
    }
}
