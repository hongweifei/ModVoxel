package dev.modvoxel.engine.ai;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 由内置目标使用的简单确定性运动助手，可用于模组目标。
 */
public final class AiMovement {

    private static final double GRAVITY = 0.08;
    private static final double JUMP_VELOCITY = 0.42;

    private AiMovement() {
    }

    /** 水平走向某个位置，施加重力并在被阻挡时跳跃 1-方块。 */
    public static void travelToward(World world, Entity entity, Vec3 targetPosition, double speed) {
        Objects.requireNonNull(targetPosition, "targetPosition");
        travelToward(world, entity, targetPosition.x(), targetPosition.y(), targetPosition.z(), speed);
    }

    /** {@link #travelToward(World, Entity, Vec3, double)} 的原始目标变体。 */
    public static void travelToward(
            World world, Entity entity, double targetX, double targetY, double targetZ, double speed) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        if (!Double.isFinite(speed) || speed < 0.0) {
            throw new IllegalArgumentException("AI movement speed must be finite and non-negative");
        }
        Vec3 position = entity.position();
        double dx = targetX - position.x();
        double dz = targetZ - position.z();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double dirX = horizontal > 1.0e-6 ? dx / horizontal : 0.0;
        double dirZ = horizontal > 1.0e-6 ? dz / horizontal : 0.0;
        double velocityX = dirX * speed;
        double velocityZ = dirZ * speed;
        double velocityY;
        if (entity.isOnGround()) {
            velocityY = -GRAVITY;
            if (horizontal > 1.0e-6 && shouldJump(world, entity, position, dirX, dirZ)) {
                velocityY = JUMP_VELOCITY;
            }
        } else {
            velocityY = entity.velocity().y() - GRAVITY;
        }
        moveWithVelocity(world, entity, velocityX, velocityY, velocityZ);
        if (horizontal > 1.0e-6) {
            entity.setYaw((float) Math.toDegrees(Math.atan2(-dirX, dirZ)));
        }
    }

    /** 停止水平运动，同时仍垂直稳定实体。 */
    public static void stop(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        double velocityY = entity.isOnGround() ? -GRAVITY : entity.velocity().y() - GRAVITY;
        moveWithVelocity(world, entity, 0.0, velocityY, 0.0);
    }

    /** 水生实体向目标位置游动；在液体中使用阻力/浮力，离水时受重力下沉。 */
    public static void swimToward(World world, Entity entity, Vec3 targetPosition, double speed) {
        Objects.requireNonNull(targetPosition, "targetPosition");
        swimToward(world, entity, targetPosition.x(), targetPosition.y(), targetPosition.z(), speed);
    }

    /** {@link #swimToward(World, Entity, Vec3, double)} 的原始目标变体。 */
    public static void swimToward(
            World world, Entity entity, double targetX, double targetY, double targetZ, double speed) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        if (!Double.isFinite(speed) || speed < 0.0) {
            throw new IllegalArgumentException("Aquatic movement speed must be finite and non-negative");
        }
        Vec3 position = entity.position();
        double dx = targetX - position.x();
        double dy = targetY - position.y();
        double dz = targetZ - position.z();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double dirX = horizontal > 1.0e-6 ? dx / horizontal : 0.0;
        double dirZ = horizontal > 1.0e-6 ? dz / horizontal : 0.0;
        double horizontalSpeed = Math.min(speed, horizontal);
        Vec3 desired = new Vec3(dirX * horizontalSpeed, clamp(dy * 0.25, -0.18, 0.18), dirZ * horizontalSpeed);
        FluidContact contact = EntityPhysics.liquidContact(world, entity);
        if (contact.touching()) {
            double up = dy > 0.1 ? 0.55 : 0.0;
            double down = dy < -0.1 ? 0.55 : 0.0;
            desired = EntityPhysics.applyLiquidPhysics(world, entity, desired, 0.03, up, down);
        } else {
            desired = new Vec3(desired.x(), desired.y() - GRAVITY, desired.z());
        }
        moveWithVelocity(world, entity, desired.x(), desired.y(), desired.z());
        if (horizontal > 1.0e-6) {
            entity.setYaw((float) Math.toDegrees(Math.atan2(-dirX, dirZ)));
        }
        entity.setPitch((float) Math.toDegrees(-Math.atan2(dy, Math.max(horizontal, 1.0e-6))));
    }

    /** 在水生实体没有目标时以浮力悬停，避免直接下沉。 */
    public static void stopInWater(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        FluidContact contact = EntityPhysics.liquidContact(world, entity);
        if (contact.touching()) {
            double up = entity.position().y() < contact.surfaceY() - 0.2 ? 0.35 : 0.0;
            double down = entity.position().y() > contact.surfaceY() + 0.2 ? 0.25 : 0.0;
            Vec3 velocity = EntityPhysics.applyLiquidPhysics(
                    world, entity, Vec3.ZERO, 0.03, up, down);
            moveWithVelocity(world, entity, velocity.x(), velocity.y(), velocity.z());
        } else {
            stop(world, entity);
        }
    }

    /** 飞行实体向目标位置移动（无重力，带轻微垂直阻尼）。 */
    public static void flyToward(World world, Entity entity, Vec3 targetPosition, double speed) {
        Objects.requireNonNull(targetPosition, "targetPosition");
        flyToward(world, entity, targetPosition.x(), targetPosition.y(), targetPosition.z(), speed);
    }

    /** {@link #flyToward(World, Entity, Vec3, double)} 的原始目标变体。 */
    public static void flyToward(
            World world, Entity entity, double targetX, double targetY, double targetZ, double speed) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        if (!Double.isFinite(speed) || speed < 0.0) {
            throw new IllegalArgumentException("Flying speed must be finite and non-negative");
        }
        Vec3 position = entity.position();
        double dx = targetX - position.x();
        double dy = targetY - position.y();
        double dz = targetZ - position.z();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double scale = distance > 1.0e-6 ? Math.min(speed, distance) / distance : 0.0;
        Vec3 desired = new Vec3(dx * scale, dy * scale, dz * scale);
        moveWithVelocity(world, entity, desired.x(), desired.y(), desired.z());
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal > 1.0e-6) {
            entity.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        }
        entity.setPitch((float) Math.toDegrees(-Math.atan2(dy, Math.max(horizontal, 1.0e-6))));
    }

    /** 飞行实体悬停（停止移动并清空水平速度）。 */
    public static void hover(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Vec3 velocity = entity.velocity();
        moveWithVelocity(world, entity, 0.0, Math.max(-0.02, Math.min(0.02, -velocity.y() * 0.2)), 0.0);
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static void moveWithVelocity(
            World world, Entity entity, double desiredX, double desiredY, double desiredZ) {
        Vec3 applied = EntityPhysics.move(world, entity, desiredX, desiredY, desiredZ);
        double nextX = Math.abs(applied.x() - desiredX) > 1.0e-9 ? 0.0 : desiredX;
        double nextY = Math.abs(applied.y() - desiredY) > 1.0e-9 ? 0.0 : desiredY;
        double nextZ = Math.abs(applied.z() - desiredZ) > 1.0e-9 ? 0.0 : desiredZ;
        Vec3 velocity = entity.velocity();
        if (velocity.x() != nextX || velocity.y() != nextY || velocity.z() != nextZ) {
            entity.setVelocity(new Vec3(nextX, nextY, nextZ));
        }
    }

    private static boolean shouldJump(World world, Entity entity, Vec3 position, double dirX, double dirZ) {
        int aheadX = floor(position.x() + dirX * 0.45);
        int aheadZ = floor(position.z() + dirZ * 0.45);
        int feetY = floor(position.y() + 0.1);
        int headY = floor(position.y() + 1.1);
        BlockState feet = world.getLoadedBlockStateOrNull(aheadX, feetY, aheadZ);
        if (feet == null || !feet.block().settings().solid()) {
            return false;
        }
        if (world.containsY(headY)) {
            BlockState head = world.getLoadedBlockStateOrNull(aheadX, headY, aheadZ);
            return head != null && !head.block().settings().solid();
        }
        return false;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
