package dev.modvoxel.client.player;

import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.world.World;

/** 飞行、行走、攀爬和游泳物理为 {@link PlayerBody}。 */
final class PlayerMotion {
    private static final double CLIMB_SPEED = 3.5;
    private static final double SCAFFOLD_SPEED = 4.5;
    private static final double SINK_TERMINAL_SPEED = 1.5;
    private static final double SWIM_CONTROL = 8.0;
    private static final FluidSettings FALLBACK_FLUID =
            FluidSettings.builder().drowns(true).build();

    private PlayerMotion() {
    }

    static void updateFlying(
            PlayerBody body, float deltaSeconds, PlayerBody.MoveInput input, double moveX, double moveZ) {
        World world = body.world();
        Entity entity = body.entity();
        double vertical = (input.jump() ? 1.0 : 0.0) - (input.descend() ? 1.0 : 0.0);
        double step = PlayerBody.FLY_SPEED * deltaSeconds;
        Vec3 position = entity.position().add(moveX * step, vertical * step, moveZ * step);
        double minY = world.minY() + 0.25;
        double maxY = world.maxYExclusive() + 64.0;
        if (position.y() < minY) {
            position = new Vec3(position.x(), minY, position.z());
        } else if (position.y() > maxY) {
            position = new Vec3(position.x(), maxY, position.z());
        }
        entity.setPosition(position);
        entity.setOnGround(false);
        body.setVelocityInternal(new Vec3(moveX * PlayerBody.FLY_SPEED, vertical * PlayerBody.FLY_SPEED, moveZ * PlayerBody.FLY_SPEED));
        body.setSprintingInternal(false);
        body.setSneakingInternal(false);
    }

    static void updateWalking(
            PlayerBody body, float deltaSeconds, PlayerBody.MoveInput input, double moveX, double moveZ) {
        FluidContact fluid = body.fluidContact();
        if (fluid.touching()) {
            updateSwimming(body, deltaSeconds, input, moveX, moveZ, fluid);
            return;
        }
        World world = body.world();
        Entity entity = body.entity();
        Vec3 velocity = body.velocity();
        boolean grounded = entity.isOnGround();
        boolean climbing = EntityPhysics.isInClimbable(world, entity);
        boolean scaffold = EntityPhysics.isInScaffolding(world, entity);
        boolean sinking = EntityPhysics.isInSinking(world, entity);
        boolean sneaking = input.sneak() && grounded && !scaffold;
        boolean sprinting = input.sprint() && input.forward() > 0.0f && !sneaking;
        body.setSneakingInternal(sneaking);
        body.setSprintingInternal(sprinting);
        double speed = sneaking ? PlayerBody.SNEAK_SPEED : (sprinting ? PlayerBody.SPRINT_SPEED : PlayerBody.WALK_SPEED);
        double speedFactor = EntityPhysics.speedFactor(world, entity);
        if (sinking) {
            speedFactor = Math.min(speedFactor, 0.4);
        }
        double targetX = moveX * speed * speedFactor;
        double targetZ = moveZ * speed * speedFactor;
        double slipperiness = EntityPhysics.groundSlipperiness(world, entity);
        double friction = Math.max(0.0, Math.min(1.0, (1.0 - slipperiness) / 0.4));
        double control = grounded ? 14.0 * friction : (climbing || scaffold ? 6.0 : 3.0);
        double blend = Math.min(1.0, control * deltaSeconds);
        double velX = velocity.x() + (targetX - velocity.x()) * blend;
        double velZ = velocity.z() + (targetZ - velocity.z()) * blend;
        if (EntityPhysics.isInSticky(world, entity)) {
            velX *= 0.5;
            velZ *= 0.5;
        }
        if (Math.abs(velX) < 1.0e-4 && targetX == 0.0) {
            velX = 0.0;
        }
        if (Math.abs(velZ) < 1.0e-4 && targetZ == 0.0) {
            velZ = 0.0;
        }

        double velY = velocity.y();
        if (climbing || scaffold) {
            if (scaffold) {
                if (input.jump()) {
                    velY = SCAFFOLD_SPEED;
                } else if (input.sneak() || input.descend()) {
                    velY = -SCAFFOLD_SPEED;
                } else {
                    velY = Math.max(velY, -1.0);
                }
            } else if (input.jump()) {
                velY = CLIMB_SPEED;
            } else if (input.sneak() || input.descend()) {
                velY = -CLIMB_SPEED;
            } else if (Math.abs(moveX) > 0.01 || Math.abs(moveZ) > 0.01) {
                velY = 0.0;
            } else {
                velY = Math.max(velY - PlayerBody.GRAVITY * deltaSeconds, -2.0);
            }
        } else if (input.jump() && grounded) {
            velY = PlayerBody.JUMP_VELOCITY;
        } else {
            velY -= PlayerBody.GRAVITY * deltaSeconds;
            double terminal = sinking ? SINK_TERMINAL_SPEED : PlayerBody.TERMINAL_FALL_SPEED;
            if (velY < -terminal) {
                velY = -terminal;
            }
        }
        boolean passScaffold = scaffold && (input.sneak() || input.descend());
        EntityPhysics.MoveResult verticalMove = EntityPhysics.moveWithCollision(
                world, entity, new Vec3(0.0, velY * deltaSeconds, 0.0), passScaffold);
        boolean bounced = false;
        if (verticalMove.collidedY()) {
            double bounce = velY < 0.0 ? EntityPhysics.bounceBelow(world, entity) : 0.0;
            if (bounce > 0.0) {
                velY = -velY * bounce;
                bounced = true;
            } else {
                velY = 0.0;
            }
        }
        boolean onGround = entity.isOnGround() && !bounced;
        if (!verticalMove.collidedY() && velY > 0.0) {
            onGround = false;
        }

        double dx = velX * deltaSeconds;
        double dz = velZ * deltaSeconds;
        if (sneaking && onGround && (dx != 0.0 || dz != 0.0)) {
            double[] guarded = PlayerSupport.guardEdge(world, entity, dx, dz);
            dx = guarded[0];
            dz = guarded[1];
        }

        Vec3 beforeHorizontal = entity.position();
        if (dx != 0.0 || dz != 0.0) {
            EntityPhysics.MoveResult horizontal = EntityPhysics.moveWithCollision(
                    world, entity, new Vec3(dx, 0.0, dz));
            entity.setOnGround(onGround);
            if (onGround && horizontal.collided()) {
                if (!PlayerSupport.tryStepUp(world, entity, beforeHorizontal, dx, dz, horizontal)) {
                    entity.setPosition(beforeHorizontal.add(horizontal.applied()));
                    entity.setOnGround(onGround);
                } else {
                    onGround = entity.isOnGround();
                    velY = 0.0;
                }
            }
        }
        if (!body.isFlying()) {
            EntityPhysics.pushApart(world, entity);
        }
        if (entity.position().y() < world.minY()) {
            entity.setPosition(new Vec3(entity.position().x(), world.minY(), entity.position().z()));
            entity.setOnGround(true);
            onGround = true;
            velY = 0.0;
        }
        entity.setOnGround(onGround);
        body.setVelocityInternal(new Vec3(velX, velY, velZ));
    }

    static void updateSwimming(
            PlayerBody body,
            float deltaSeconds,
            PlayerBody.MoveInput input,
            double moveX,
            double moveZ,
            FluidContact fluid) {
        World world = body.world();
        Entity entity = body.entity();
        Vec3 velocity = body.velocity();
        boolean grounded = entity.isOnGround();
        boolean sneaking = input.sneak() && grounded;
        boolean sprinting = input.sprint() && input.forward() > 0.0f && !sneaking;
        body.setSneakingInternal(sneaking);
        body.setSprintingInternal(sprinting);
        double speed = sneaking ? PlayerBody.SNEAK_SPEED : (sprinting ? PlayerBody.SPRINT_SPEED : PlayerBody.WALK_SPEED);
        FluidSettings settings = fluid.fluid()
                .map(FluidState::settings)
                .orElse(FALLBACK_FLUID);
        double speedFactor = EntityPhysics.speedFactor(world, entity);
        double swimSpeed = speed * settings.swimSpeed() * speedFactor;
        double targetX = moveX * swimSpeed;
        double targetZ = moveZ * swimSpeed;
        double blend = Math.min(1.0, SWIM_CONTROL * deltaSeconds);
        double velX = velocity.x() + (targetX - velocity.x()) * blend;
        double velZ = velocity.z() + (targetZ - velocity.z()) * blend;
        if (Math.abs(velX) < 1.0e-4 && targetX == 0.0) {
            velX = 0.0;
        }
        if (Math.abs(velZ) < 1.0e-4 && targetZ == 0.0) {
            velZ = 0.0;
        }
        double swimUp = input.jump() ? 1.0 : 0.0;
        double swimDown = input.descend() ? 1.0 : 0.0;
        Vec3 liquidVelocity = EntityPhysics.applyLiquidPhysicsStep(
                world,
                entity,
                new Vec3(velX, velocity.y(), velZ),
                PlayerBody.GRAVITY,
                swimUp,
                swimDown,
                deltaSeconds);
        velX = liquidVelocity.x();
        double velY = liquidVelocity.y();
        velZ = liquidVelocity.z();

        EntityPhysics.MoveResult verticalMove = EntityPhysics.moveWithCollision(
                world, entity, new Vec3(0.0, velY * deltaSeconds, 0.0));
        if (verticalMove.collidedY()) {
            velY = 0.0;
        }
        boolean onGround = entity.isOnGround();
        if (!verticalMove.collidedY() && velY > 0.0) {
            onGround = false;
        }
        double dx = velX * deltaSeconds;
        double dz = velZ * deltaSeconds;
        if (sneaking && onGround && (dx != 0.0 || dz != 0.0)) {
            double[] guarded = PlayerSupport.guardEdge(world, entity, dx, dz);
            dx = guarded[0];
            dz = guarded[1];
        }
        Vec3 beforeHorizontal = entity.position();
        if (dx != 0.0 || dz != 0.0) {
            EntityPhysics.MoveResult horizontal = EntityPhysics.moveWithCollision(
                    world, entity, new Vec3(dx, 0.0, dz));
            entity.setOnGround(onGround);
            if (onGround && horizontal.collided()) {
                if (!PlayerSupport.tryStepUp(world, entity, beforeHorizontal, dx, dz, horizontal)) {
                    entity.setPosition(beforeHorizontal.add(horizontal.applied()));
                    entity.setOnGround(onGround);
                } else {
                    onGround = entity.isOnGround();
                    velY = 0.0;
                }
            }
        }
        if (entity.position().y() < world.minY()) {
            entity.setPosition(new Vec3(entity.position().x(), world.minY(), entity.position().z()));
            entity.setOnGround(true);
            onGround = true;
            velY = 0.0;
        }
        entity.setOnGround(onGround);
        body.setVelocityInternal(new Vec3(velX, velY, velZ));
    }
}
