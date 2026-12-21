package dev.modvoxel.engine.ai;

import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * 当目标位于配置的距离范围内且模组提供的弹药谓词成立时，发射远程攻击回调。
 *
 * <p>目标在激活后立即攻击，然后每隔 {@code intervalTicks}刻。当 {@code approachSpeed} 为正值时，实体向目标行走，同时超过 {@code minRange}。模式决策是通过在不同的优先级和谓词下将该目标与 {@link MeleeAttackGoal} 相结合来表达的。</p>
 */
public final class RangedAttackGoal implements Goal {

    /** 执行实际的远程攻击，通常是生成射弹。 */
    @FunctionalInterface
    public interface FireAction {
        void fire(World world, Entity attacker, Entity target);
    }

    private final int priority;
    private final double minRange;
    private final double maxRange;
    private final double approachSpeed;
    private final int intervalTicks;
    private final Predicate<Entity> hasAmmo;
    private final FireAction action;
    private int cooldown;

    public RangedAttackGoal(
            int priority,
            double minRange,
            double maxRange,
            double approachSpeed,
            int intervalTicks,
            Predicate<Entity> hasAmmo,
            FireAction action) {
        if (!Double.isFinite(minRange) || minRange < 0.0) {
            throw new IllegalArgumentException("minRange must be finite and non-negative");
        }
        if (!Double.isFinite(maxRange) || maxRange <= minRange) {
            throw new IllegalArgumentException("maxRange must be finite and greater than minRange");
        }
        if (!Double.isFinite(approachSpeed) || approachSpeed < 0.0) {
            throw new IllegalArgumentException("approachSpeed must be finite and non-negative");
        }
        if (intervalTicks < 1) {
            throw new IllegalArgumentException("Ranged interval must be at least 1 tick");
        }
        this.priority = priority;
        this.minRange = minRange;
        this.maxRange = maxRange;
        this.approachSpeed = approachSpeed;
        this.intervalTicks = intervalTicks;
        this.hasAmmo = Objects.requireNonNull(hasAmmo, "hasAmmo");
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
        if (cooldown == 0) {
            action.fire(context.world(), entity, target);
            cooldown = intervalTicks;
        }
        if (distance > minRange) {
            if (approachSpeed > 0.0) {
                AiMovement.travelToward(context.world(), entity, target.position(), approachSpeed);
            }
        } else {
            AiMovement.stop(context.world(), entity);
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
        if (!hasAmmo.test(context.entity())) {
            return false;
        }
        double distance = context.entity().position().distanceTo(target.position());
        return distance <= maxRange && distance > minRange;
    }
}
