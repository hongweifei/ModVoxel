package dev.modvoxel.engine;

import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityPhysicsWaterTest {

    @Test
    void liquidDetectionDryMotionAndValidationStayLoadedChunkOnly() {
        detectsLiquidInsideEntityBoxAndDryOutside();
        dryMotionIsUnchangedAndWaterAppliesDragReducedGravityBuoyancyAndSwim();
        liquidPhysicsValidatesInputsAndUsesLoadedChunksOnly();
    }

    void detectsLiquidInsideEntityBoxAndDryOutside() {
        TestContent content = TestContent.create();
        World world = content.newWorld(11L);
        world.setBlockState(2, 20, 2, content.water.defaultState());
        Entity wet = new Entity(1, content.walker, new Vec3(2.5, 20.0, 2.5));
        Entity dry = new Entity(2, content.walker, new Vec3(6.5, 20.0, 6.5));
        assertTrue(EntityPhysics.isInLiquid(world, wet));
        assertFalse(EntityPhysics.isInLiquid(world, dry));
        assertTrue(EntityPhysics.isInLiquid(world, new Aabb(2.1, 20.1, 2.1, 2.9, 21.5, 2.9)));
        assertFalse(EntityPhysics.isInLiquid(world, new Aabb(6.1, 20.1, 6.1, 6.9, 21.5, 6.9)));
    }

    void dryMotionIsUnchangedAndWaterAppliesDragReducedGravityBuoyancyAndSwim() {
        TestContent content = TestContent.create();
        World world = content.newWorld(12L);
        world.setBlockState(2, 20, 2, content.water.defaultState());
        Entity wet = new Entity(1, content.walker, new Vec3(2.5, 20.0, 2.5));
        Entity dry = new Entity(2, content.walker, new Vec3(6.5, 20.0, 6.5));
        Vec3 initial = new Vec3(1.0, -1.0, -0.5);

        Vec3 dryResult = EntityPhysics.applyLiquidPhysics(world, dry, initial, 0.08, 1.0);
        assertSame(initial, dryResult, "dry physics must be a no-op with no allocation");

        Vec3 waterResult = EntityPhysics.applyLiquidPhysics(world, wet, initial, 0.08, 0.0);
        assertEquals(1.0 * EntityPhysics.WATER_DRAG, waterResult.x(), 1.0e-9);
        assertEquals(-0.5 * EntityPhysics.WATER_DRAG, waterResult.z(), 1.0e-9);
        assertEquals(-0.81, waterResult.y(), 1.0e-9);
        assertTrue(waterResult.y() > initial.y(), "water drag/reduced gravity slows descent");

        Vec3 zeroGravityWater = EntityPhysics.applyLiquidPhysics(world, wet, Vec3.ZERO, 0.08, 0.0);
        assertEquals(EntityPhysics.WATER_BUOYANCY - 0.08 * EntityPhysics.WATER_GRAVITY_FACTOR,
                zeroGravityWater.y(), 1.0e-9);
        assertTrue(zeroGravityWater.y() < 0.0 && zeroGravityWater.y() > -0.08,
                "neutral fall in water must be slower than dry gravity");

        Vec3 swim = EntityPhysics.applyLiquidPhysics(world, wet, Vec3.ZERO, 0.08, 1.0);
        assertEquals(EntityPhysics.WATER_BUOYANCY - 0.08 * EntityPhysics.WATER_GRAVITY_FACTOR
                + EntityPhysics.SWIM_UP_ACCELERATION, swim.y(), 1.0e-9);
        assertTrue(swim.y() > 0.0, "full upward swim input must produce upward velocity");
        Vec3 halfSwim = EntityPhysics.applyLiquidPhysics(world, wet, Vec3.ZERO, 0.08, 0.5);
        assertTrue(halfSwim.y() > zeroGravityWater.y() && halfSwim.y() < swim.y());
        Vec3 clamped = EntityPhysics.applyLiquidPhysics(world, wet, Vec3.ZERO, 0.08, 9.0);
        assertEquals(swim, clamped, "swim input clamps to [0, 1]");
    }

    void liquidPhysicsValidatesInputsAndUsesLoadedChunksOnly() {
        TestContent content = TestContent.create();
        World world = content.newWorld(13L);
        Entity entity = new Entity(1, content.walker, new Vec3(2.5, 20.0, 2.5));
        assertThrows(IllegalArgumentException.class,
                () -> EntityPhysics.applyLiquidPhysics(world, entity, Vec3.ZERO, -1.0, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> EntityPhysics.applyLiquidPhysics(world, entity, Vec3.ZERO, 0.08, Double.NaN));
        // 尚未为此实体生成区块，并且检测不得生成区块。
        assertFalse(EntityPhysics.isInLiquid(world, entity));
        assertEquals(0, world.loadedChunkCount());
    }
}
