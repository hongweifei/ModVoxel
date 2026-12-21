package dev.modvoxel.client.player;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityStepEvent;
import dev.modvoxel.engine.fluid.FluidEnterEvent;
import dev.modvoxel.engine.fluid.FluidExitEvent;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerBodyTest {

    private static final float DT = 1.0f / 60.0f;

    private static void simulate(PlayerBody body, int frames, PlayerBody.MoveInput input) {
        for (int index = 0; index < frames; index++) {
            body.update(DT, input);
        }
    }

    @Test
    void gravityJumpAndGroundStepsFollowMovementState() {
        fallsUnderGravityLandsAndStaysGrounded();
        jumpingRisesAndReturnsToGround();
        walkingEmitsBoundedGroundStepEvents();
    }

    @Test
    void horizontalCollisionSneakSprintAndFlightRespectMovementBounds() {
        wallsBlockHorizontalMovement();
        sneakPreventsWalkingOffEdges();
        sprintIsFasterThanWalking();
        flyToggleProvidesCollisionFreeFlightAndGravityReturns();
    }

    @Test
    void fluidsYawAndRespawnDriveSwimmingDrowningDamageAndSurfaceSpawn() {
        swimmingSlowsHorizontalMovementAndAllowsSwimmingUp();
        drowningDrainsAirPostsTransitionsAndRespawnsAtSpawn();
        damagingFluidReducesHealthAndRespawns();
        movementIsRelativeToYawAndSpawnFindsSurface();
    }

    private void fallsUnderGravityLandsAndStaysGrounded() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 10, 10);
        PlayerBody body = new PlayerBody(world, new Vec3(2.5, 4.0, 2.5));
        assertFalse(body.isOnGround());
        double startY = body.feetPosition().y();
        simulate(body, 120, PlayerBody.MoveInput.NONE);
        assertTrue(body.isOnGround());
        assertEquals(1.0, body.feetPosition().y(), 1.0e-6);
        assertTrue(body.feetPosition().y() < startY);
        assertEquals(0.0, body.velocity().y(), 1.0e-6);
        // 眼睛是眼睛高于脚的高度。
        assertEquals(1.0 + PlayerBody.EYE_HEIGHT, body.eyePosition().y(), 1.0e-9);
    }

    private void jumpingRisesAndReturnsToGround() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 10, 10);
        PlayerBody body = new PlayerBody(world, new Vec3(2.5, 1.0, 2.5));
        assertTrue(body.isOnGround());
        body.update(DT, new PlayerBody.MoveInput(0, 0, true, false, false, false));
        assertTrue(body.feetPosition().y() > 1.0);
        assertTrue(body.velocity().y() > 0.0);
        assertFalse(body.isOnGround());
        double peak = body.feetPosition().y();
        for (int index = 0; index < 120; index++) {
            body.update(DT, PlayerBody.MoveInput.NONE);
            peak = Math.max(peak, body.feetPosition().y());
        }
        assertTrue(peak > 2.0, "single jump should clear a one-block step; peak=" + peak);
        assertTrue(body.isOnGround());
        assertEquals(1.0, body.feetPosition().y(), 1.0e-5);
    }

    private void walkingEmitsBoundedGroundStepEvents() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 40, 10);
        List<EntityStepEvent> steps = new ArrayList<>();
        fixture.events.subscribe(EntityStepEvent.class, steps::add);
        PlayerBody body = new PlayerBody(world, new Vec3(2.5, 1.0, 2.5));
        body.setYawDegrees(-90.0f);
        simulate(body, 120, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        assertTrue(steps.size() >= 2 && steps.size() <= 15,
                "walking should emit about one ground step per block, got " + steps.size());
        simulate(body, 10, PlayerBody.MoveInput.NONE);
        int settledEvents = steps.size();
        simulate(body, 120, PlayerBody.MoveInput.NONE);
        assertEquals(settledEvents, steps.size(), "standing still must not emit ground step events");
    }

    private void wallsBlockHorizontalMovement() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 10, 10);
        for (int y = 1; y <= 2; y++) {
            for (int z = 0; z <= 10; z++) {
                world.setBlockState(3, y, z, fixture.stone.defaultState());
            }
        }
        PlayerBody body = new PlayerBody(world, new Vec3(2.5, 1.0, 2.5));
        body.setYawDegrees(-90.0f); // 向前 = +X
        simulate(body, 90, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        assertTrue(body.feetPosition().x() > 2.69, "should move up to the wall");
        assertTrue(body.feetPosition().x() <= 3.0 - PlayerBody.DEFAULT_WIDTH * 0.5 + 1.0e-3,
                "must not penetrate the wall: " + body.feetPosition());
        assertEquals(1.0, body.feetPosition().y(), 1.0e-6);
        assertTrue(body.isOnGround());
    }

    private void sneakPreventsWalkingOffEdges() {
        TestWorld fixture = TestWorld.create();
        World safeWorld = fixture.newWorld();
        fixture.fillFloor(safeWorld, 0, 2, 10);
        PlayerBody sneaking = new PlayerBody(safeWorld, new Vec3(2.5, 1.0, 2.5));
        sneaking.setYawDegrees(-90.0f);
        simulate(sneaking, 90, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, true));
        assertTrue(sneaking.isSneaking());
        assertTrue(sneaking.feetPosition().x() <= 2.85, "sneak should not leave the edge: " + sneaking.feetPosition());
        assertEquals(1.0, sneaking.feetPosition().y(), 1.0e-4);
        assertTrue(sneaking.isOnGround());

        World openWorld = fixture.newWorld();
        fixture.fillFloor(openWorld, 0, 2, 10);
        PlayerBody walking = new PlayerBody(openWorld, new Vec3(2.5, 1.0, 2.5));
        walking.setYawDegrees(-90.0f);
        simulate(walking, 90, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        assertTrue(walking.feetPosition().x() > 3.0, "walking should leave the edge: " + walking.feetPosition());
        assertTrue(walking.feetPosition().y() < 0.9, "walking off an edge should fall: " + walking.feetPosition());
    }

    private void sprintIsFasterThanWalking() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 30, 30);
        PlayerBody walker = new PlayerBody(world, new Vec3(1.5, 1.0, 2.5));
        PlayerBody sprinter = new PlayerBody(world, new Vec3(1.5, 1.0, 2.5));
        walker.setYawDegrees(-90.0f);
        sprinter.setYawDegrees(-90.0f);
        simulate(walker, 60, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        simulate(sprinter, 60, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, true, false));
        double walked = walker.feetPosition().x() - 1.5;
        double sprinted = sprinter.feetPosition().x() - 1.5;
        assertTrue(walked > 3.0, "walked distance=" + walked);
        assertTrue(sprinted > walked * 1.25, "sprint=" + sprinted + " walk=" + walked);
        assertTrue(sprinter.isSprinting());
        assertFalse(walker.isSprinting());
        assertEquals(1.0, sprinter.feetPosition().y(), 1.0e-5);
    }

    private void flyToggleProvidesCollisionFreeFlightAndGravityReturns() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 20, 20);
        PlayerBody body = new PlayerBody(world, new Vec3(2.5, 1.0, 2.5));
        body.setYawDegrees(-90.0f);
        body.setFlying(true);
        assertTrue(body.isFlying());
        simulate(body, 60, new PlayerBody.MoveInput(1.0f, 0.0f, true, false, false, false));
        assertTrue(body.feetPosition().y() > 6.0, "flying should ascend: " + body.feetPosition());
        assertTrue(body.feetPosition().x() > 8.0, "flying should move forward: " + body.feetPosition());
        assertFalse(body.isOnGround());

        double flyY = body.feetPosition().y();
        body.toggleFlying();
        assertFalse(body.isFlying());
        simulate(body, 30, PlayerBody.MoveInput.NONE);
        assertTrue(body.feetPosition().y() < flyY - 1.0, "gravity should resume after disabling flight");
    }

    private void swimmingSlowsHorizontalMovementAndAllowsSwimmingUp() {
        TestWorld fixture = TestWorld.create();
        World dryWorld = fixture.newWorld();
        fixture.fillFloor(dryWorld, 0, 12, 12);
        PlayerBody dry = new PlayerBody(dryWorld, new Vec3(2.5, 1.0, 2.5));
        dry.setYawDegrees(-90.0f);
        simulate(dry, 30, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        double dryDistance = dry.feetPosition().x() - 2.5;

        World waterWorld = fixture.newWorld();
        fixture.fillFloor(waterWorld, 0, 12, 12);
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 10; z++) {
                for (int y = 1; y <= 7; y++) {
                    waterWorld.setBlockState(x, y, z, fixture.water.defaultState());
                }
            }
        }
        PlayerBody swimmer = new PlayerBody(waterWorld, new Vec3(2.5, 1.0, 2.5));
        swimmer.setYawDegrees(-90.0f);
        assertTrue(swimmer.isInFluid());
        assertTrue(swimmer.isEyeSubmerged());
        assertNotNull(swimmer.fluidContact().fluidState());
        simulate(swimmer, 30, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        double swimDistance = swimmer.feetPosition().x() - 2.5;
        assertTrue(swimDistance > 0.05, "swimming should move forward: " + swimDistance);
        assertTrue(swimDistance < dryDistance * 0.85,
                "water should slow horizontal movement: swim=" + swimDistance + " dry=" + dryDistance);
        assertEquals(1.0, swimmer.feetPosition().y(), 1.0e-3, "floor collision still works while swimming");
        assertTrue(swimmer.airSupply() < Entity.MAX_AIR_SUPPLY, "submerged eye drains air");

        PlayerBody diver = new PlayerBody(waterWorld, new Vec3(2.5, 1.0, 2.5));
        double startY = diver.feetPosition().y();
        simulate(diver, 45, new PlayerBody.MoveInput(0.0f, 0.0f, true, false, false, false));
        assertTrue(diver.feetPosition().y() > startY + 0.5,
                "holding jump while submerged should swim upward: " + diver.feetPosition().y());
    }

    private void drowningDrainsAirPostsTransitionsAndRespawnsAtSpawn() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 10, 10);
        world.setBlockState(3, 1, 3, fixture.water.defaultState());
        world.setBlockState(3, 2, 3, fixture.water.defaultState());
        List<FluidEnterEvent> enters = new ArrayList<>();
        List<FluidExitEvent> exits = new ArrayList<>();
        fixture.events.subscribe(FluidEnterEvent.class, event -> {
            if (event.world() == world) {
                enters.add(event);
            }
        });
        fixture.events.subscribe(FluidExitEvent.class, event -> {
            if (event.world() == world) {
                exits.add(event);
            }
        });
        PlayerBody body = new PlayerBody(world, new Vec3(3.5, 1.0, 3.5));
        assertTrue(body.isEyeSubmerged());
        body.setAirSupply(0);
        simulate(body, 62, PlayerBody.MoveInput.NONE);
        assertEquals(18.0, body.health(), 1.0e-9, "drowning deals 2 damage after 20 submerged ticks");
        assertEquals(1, enters.size());
        assertTrue(body.activeFluidState().isPresent());

        body.teleport(new Vec3(7.5, 1.0, 7.5));
        simulate(body, 4, PlayerBody.MoveInput.NONE);
        assertEquals(1, exits.size());
        assertTrue(body.activeFluidState().isEmpty());

        PlayerBody drowning = new PlayerBody(world, new Vec3(3.5, 1.0, 3.5));
        drowning.setAirSupply(0);
        int frames = 0;
        while (drowning.respawnCount() == 0 && frames < 2000) {
            drowning.update(DT, PlayerBody.MoveInput.NONE);
            frames++;
        }
        assertEquals(1, drowning.respawnCount(), "drowning to zero health must respawn");
        assertEquals(drowning.maxHealth(), drowning.health(), 1.0e-9);
        assertEquals(Entity.MAX_AIR_SUPPLY, drowning.airSupply());
        assertEquals(PlayerBody.findSpawnFeet(world), drowning.feetPosition());
        assertFalse(drowning.isEyeSubmerged());
    }

    private void damagingFluidReducesHealthAndRespawns() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 10, 10);
        world.setBlockState(5, 1, 5, fixture.lava.defaultState());
        world.setBlockState(5, 2, 5, fixture.lava.defaultState());
        PlayerBody body = new PlayerBody(world, new Vec3(5.5, 1.0, 5.5));
        assertTrue(body.isEyeSubmerged());
        simulate(body, 62, PlayerBody.MoveInput.NONE);
        assertEquals(16.0, body.health(), 1.0e-9, "lava deals 4 damage per second");
        assertEquals(0, body.respawnCount());
        int frames = 0;
        while (body.respawnCount() == 0 && frames < 2000) {
            body.update(DT, PlayerBody.MoveInput.NONE);
            frames++;
        }
        assertEquals(1, body.respawnCount(), "lava damage to zero health must respawn");
        assertEquals(body.maxHealth(), body.health(), 1.0e-9);
        assertEquals(PlayerBody.findSpawnFeet(world), body.feetPosition());
    }

    private void movementIsRelativeToYawAndSpawnFindsSurface() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        fixture.fillFloor(world, 0, 10, 10);
        PlayerBody body = new PlayerBody(world, new Vec3(5.5, 1.0, 5.5));
        body.setYawDegrees(0.0f); // 向前=-Z
        simulate(body, 30, new PlayerBody.MoveInput(1.0f, 0.0f, false, false, false, false));
        assertTrue(body.feetPosition().z() < 5.5 - 1.0, "yaw 0 should walk toward -Z");
        assertEquals(5.5, body.feetPosition().x(), 1.0e-6);

        world.setBlockState(8, 3, 8, fixture.stone.defaultState());
        Vec3 spawn = PlayerBody.findSpawnFeet(world);
        assertEquals(8.5, spawn.x(), 1.0e-9);
        assertEquals(4.0, spawn.y(), 1.0e-9);
        assertEquals(8.5, spawn.z(), 1.0e-9);
        PlayerBody spawned = PlayerBody.spawn(world);
        assertEquals(4.0, spawned.feetPosition().y(), 1.0e-9);
        assertEquals(35.0f, spawned.yawDegrees());
        assertEquals(-18.0f, spawned.pitchDegrees());
        spawned.addLook(10.0f, -100.0f);
        assertEquals(-89.0f, spawned.pitchDegrees());
        spawned.teleport(new Vec3(2.5, 1.0, 2.5));
        assertEquals(Vec3.ZERO, spawned.velocity());
    }
}
