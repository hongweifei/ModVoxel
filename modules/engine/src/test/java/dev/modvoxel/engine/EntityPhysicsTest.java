package dev.modvoxel.engine;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityPhysicsTest {

    private static void assertVec(Vec3 expected, Vec3 actual) {
        assertEquals(expected.x(), actual.x(), 1.0e-9, "x");
        assertEquals(expected.y(), actual.y(), 1.0e-9, "y");
        assertEquals(expected.z(), actual.z(), 1.0e-9, "z");
    }

    private static World worldWithFloor(TestContent content) {
        World world = content.newWorld(1L);
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                world.setBlockState(x, 0, z, content.stone.defaultState());
            }
        }
        return world;
    }

    @Test
    void movementResolvesFloorsCeilingsWallsSlidingAndNonSolidBlocks() {
        fallingEntityLandsOnSolidFloorAndStaysGrounded();
        risingEntityStopsAtSolidCeiling();
        horizontalMovementSlidesAlongWallWithoutTunneling();
        entityPassesThroughNonSolidBlocksAndUnobstructedAir();
    }

    void fallingEntityLandsOnSolidFloorAndStaysGrounded() {
        TestContent content = TestContent.create();
        World world = worldWithFloor(content);
        Entity entity = new Entity(1, content.walker, new Vec3(2.5, 2.0, 2.5));

        Vec3 applied = EntityPhysics.move(world, entity, new Vec3(0.0, -5.0, 0.0));

        assertVec(new Vec3(0.0, -1.0, 0.0), applied);
        assertVec(new Vec3(2.5, 1.0, 2.5), entity.position());
        assertTrue(entity.isOnGround());

        Vec3 resting = EntityPhysics.move(world, entity, new Vec3(0.0, -1.0, 0.0));
        assertVec(Vec3.ZERO, resting);
        assertVec(new Vec3(2.5, 1.0, 2.5), entity.position());
        assertTrue(entity.isOnGround());
    }

    void risingEntityStopsAtSolidCeiling() {
        TestContent content = TestContent.create();
        World world = worldWithFloor(content);
        world.setBlockState(2, 4, 2, content.stone.defaultState());
        Entity entity = new Entity(2, content.walker, new Vec3(2.5, 1.0, 2.5));

        Vec3 applied = EntityPhysics.move(world, entity, new Vec3(0.0, 5.0, 0.0));

        // 头部从 y = 2.8 开始，上限方块从 y = 4.0 开始。
        assertVec(new Vec3(0.0, 1.2, 0.0), applied);
        assertVec(new Vec3(2.5, 2.2, 2.5), entity.position());
        assertFalse(entity.isOnGround());
        assertEquals(4.0, entity.boundingBox().maxY(), 1.0e-9);
    }

    void horizontalMovementSlidesAlongWallWithoutTunneling() {
        TestContent content = TestContent.create();
        World world = worldWithFloor(content);
        world.setBlockState(3, 1, 2, content.stone.defaultState());
        world.setBlockState(3, 2, 2, content.stone.defaultState());
        Entity entity = new Entity(3, content.walker, new Vec3(2.4, 1.0, 2.4));

        Vec3 applied = EntityPhysics.move(world, entity, new Vec3(5.0, 0.0, 5.0));

        // 框右边缘从 2.8 开始，因此在 x = 3.0 之前仅适合 X 运动的 0.2 方块。
        assertVec(new Vec3(0.2, 0.0, 5.0), applied);
        assertVec(new Vec3(2.6, 1.0, 7.4), entity.position());
        assertFalse(entity.isOnGround());
        assertEquals(3.0, entity.boundingBox().maxX(), 1.0e-9);
    }

    void entityPassesThroughNonSolidBlocksAndUnobstructedAir() {
        TestContent content = TestContent.create();
        World world = content.newWorld(2L);
        world.setBlockState(2, 20, 2, content.water.defaultState());
        Entity entity = new Entity(4, content.walker, new Vec3(2.5, 20.0, 2.5));

        Vec3 applied = EntityPhysics.move(world, entity, new Vec3(1.0, 0.0, 0.0));

        assertVec(new Vec3(1.0, 0.0, 0.0), applied);
        assertVec(new Vec3(3.5, 20.0, 2.5), entity.position());
        assertFalse(entity.isOnGround());
    }
}
