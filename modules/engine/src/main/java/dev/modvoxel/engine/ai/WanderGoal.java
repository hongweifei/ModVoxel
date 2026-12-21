package dev.modvoxel.engine.ai;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 通用确定性游荡目标。目标点由世界种子、实体 id 与决策刻派生，支持陆地、水生与飞行移动介质。
 */
public final class WanderGoal implements Goal {

    /** 游荡移动介质。 */
    public enum Medium {
        LAND,
        AQUATIC,
        FLYING
    }

    private final int priority;
    private final double speed;
    private final double radius;
    private final int intervalTicks;
    private final Medium medium;
    private Vec3 home;
    private double targetX;
    private double targetY;
    private double targetZ;
    private long nextDecisionTick;
    private boolean hasTarget;

    public WanderGoal(int priority, double speed, double radius, int intervalTicks, Medium medium) {
        if (!Double.isFinite(speed) || speed < 0.0) {
            throw new IllegalArgumentException("Wander speed must be finite and non-negative");
        }
        if (!Double.isFinite(radius) || radius <= 0.0) {
            throw new IllegalArgumentException("Wander radius must be finite and positive");
        }
        if (intervalTicks < 1) {
            throw new IllegalArgumentException("Wander interval must be positive");
        }
        this.priority = priority;
        this.speed = speed;
        this.radius = radius;
        this.intervalTicks = intervalTicks;
        this.medium = Objects.requireNonNull(medium, "medium");
    }

    @Override
    public int priority() {
        return priority;
    }

    @Override
    public boolean canStart(AiContext context) {
        return true;
    }

    @Override
    public void start(AiContext context) {
        home = context.entity().position();
        hasTarget = false;
        nextDecisionTick = 0L;
    }

    @Override
    public void tick(AiContext context) {
        Entity entity = context.entity();
        long tick = context.currentTick();
        if (home == null) {
            home = entity.position();
        }
        if (!hasTarget || tick >= nextDecisionTick) {
            chooseTarget(context, entity, tick);
        }
        Vec3 position = entity.position();
        double dx = targetX - position.x();
        double dy = targetY - position.y();
        double dz = targetZ - position.z();
        if (dx * dx + dy * dy + dz * dz < 0.25 || entity.position().distanceTo(home) > radius * 2.5) {
            hasTarget = false;
            stopForMedium(context.world(), entity);
            return;
        }
        switch (medium) {
            case LAND -> AiMovement.travelToward(context.world(), entity, targetX, targetY, targetZ, speed);
            case AQUATIC -> AiMovement.swimToward(context.world(), entity, targetX, targetY, targetZ, speed);
            case FLYING -> AiMovement.flyToward(context.world(), entity, targetX, targetY, targetZ, speed);
        }
    }

    private void chooseTarget(AiContext context, Entity entity, long tick) {
        long mixed = DeterministicRandom.mix(
                context.world().seed()
                        ^ ((long) entity.id() * 0x9E3779B97F4A7C15L)
                        ^ (tick * 0xBF58476D1CE4E5B9L));
        double angle = ((mixed >>> 11) & 0xFFFFL) / 65536.0 * Math.PI * 2.0;
        double distance = 2.0 + ((mixed >>> 35) & 0xFFL) / 255.0 * Math.max(0.0, radius - 2.0);
        Vec3 anchor = home != null ? home : entity.position();
        targetX = anchor.x() + Math.cos(angle) * distance;
        targetZ = anchor.z() + Math.sin(angle) * distance;
        targetY = anchor.y();
        if (medium == Medium.AQUATIC) {
            targetY = anchor.y() + (((mixed >>> 43) & 7L) - 3L) * 0.5;
        } else if (medium == Medium.FLYING) {
            targetY = anchor.y() + (((mixed >>> 43) & 7L) - 2L) * 0.5;
        }
        nextDecisionTick = tick + intervalTicks;
        hasTarget = true;
    }

    @Override
    public void stop(AiContext context) {
        hasTarget = false;
        stopForMedium(context.world(), context.entity());
    }

    private void stopForMedium(World world, Entity entity) {
        if (medium == Medium.AQUATIC) {
            AiMovement.stopInWater(world, entity);
        } else if (medium == Medium.FLYING) {
            AiMovement.hover(world, entity);
        } else {
            AiMovement.stop(world, entity);
        }
    }
}
