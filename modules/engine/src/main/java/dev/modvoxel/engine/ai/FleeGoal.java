package dev.modvoxel.engine.ai;

import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.math.DeterministicRandom;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * 通用逃跑目标：当触发谓词成立时沿远离当前目标（没有目标时按确定性随机方向）奔跑，持续给定刻数。
 */
public final class FleeGoal implements Goal {

    private final int priority;
    private final double speed;
    private final double distance;
    private final int durationTicks;
    private final Predicate<AiContext> trigger;
    private final WanderGoal.Medium medium;
    private double targetX;
    private double targetY;
    private double targetZ;
    private int remainingTicks;
    private boolean active;

    public FleeGoal(
            int priority, double speed, double distance, int durationTicks, Predicate<AiContext> trigger) {
        this(priority, speed, distance, durationTicks, trigger, WanderGoal.Medium.LAND);
    }

    public FleeGoal(
            int priority,
            double speed,
            double distance,
            int durationTicks,
            Predicate<AiContext> trigger,
            WanderGoal.Medium medium) {
        if (!Double.isFinite(speed) || speed < 0.0) {
            throw new IllegalArgumentException("Flee speed must be finite and non-negative");
        }
        if (!Double.isFinite(distance) || distance <= 0.0) {
            throw new IllegalArgumentException("Flee distance must be finite and positive");
        }
        if (durationTicks < 1) {
            throw new IllegalArgumentException("Flee duration must be positive");
        }
        this.priority = priority;
        this.speed = speed;
        this.distance = distance;
        this.durationTicks = durationTicks;
        this.trigger = Objects.requireNonNull(trigger, "trigger");
        this.medium = Objects.requireNonNull(medium, "medium");
    }

    @Override
    public int priority() {
        return priority;
    }

    @Override
    public boolean canStart(AiContext context) {
        return context.entity().isAlive() && trigger.test(context);
    }

    @Override
    public void start(AiContext context) {
        active = true;
        remainingTicks = durationTicks;
        chooseDestination(context);
    }

    @Override
    public boolean shouldContinue(AiContext context) {
        return active && remainingTicks > 0 && context.entity().isAlive();
    }

    @Override
    public void tick(AiContext context) {
        if (remainingTicks > 0) {
            remainingTicks--;
        }
        Entity entity = context.entity();
        Entity threat = context.targetOrNull();
        if (threat != null) {
            chooseDestination(context);
        }
        switch (medium) {
            case LAND -> AiMovement.travelToward(
                    context.world(), entity, targetX, entity.position().y(), targetZ, speed);
            case AQUATIC -> AiMovement.swimToward(
                    context.world(), entity, targetX, targetY, targetZ, speed);
            case FLYING -> AiMovement.flyToward(
                    context.world(), entity, targetX, targetY, targetZ, speed);
        }
    }

    private void chooseDestination(AiContext context) {
        Entity entity = context.entity();
        Entity threat = context.targetOrNull();
        double dirX;
        double dirZ;
        if (threat != null) {
            dirX = entity.position().x() - threat.position().x();
            dirZ = entity.position().z() - threat.position().z();
            double length = Math.sqrt(dirX * dirX + dirZ * dirZ);
            if (length < 1.0e-6) {
                long mixed = DeterministicRandom.mix(context.world().seed() ^ entity.id());
                double angle = ((mixed >>> 11) & 0xFFFFL) / 65536.0 * Math.PI * 2.0;
                dirX = Math.cos(angle);
                dirZ = Math.sin(angle);
            } else {
                dirX /= length;
                dirZ /= length;
            }
        } else {
            long mixed = DeterministicRandom.mix(
                    context.world().seed() ^ ((long) entity.id() * 0x9E3779B97F4A7C15L)
                            ^ context.currentTick());
            double angle = ((mixed >>> 11) & 0xFFFFL) / 65536.0 * Math.PI * 2.0;
            dirX = Math.cos(angle);
            dirZ = Math.sin(angle);
        }
        targetX = entity.position().x() + dirX * distance;
        targetZ = entity.position().z() + dirZ * distance;
        targetY = entity.position().y();
    }

    @Override
    public void stop(AiContext context) {
        active = false;
        remainingTicks = 0;
        switch (medium) {
            case LAND -> AiMovement.stop(context.world(), context.entity());
            case AQUATIC -> AiMovement.stopInWater(context.world(), context.entity());
            case FLYING -> AiMovement.hover(context.world(), context.entity());
        }
    }
}
