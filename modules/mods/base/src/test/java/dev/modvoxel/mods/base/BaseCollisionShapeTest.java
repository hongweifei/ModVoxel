package dev.modvoxel.mods.base;

import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Direction;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BaseCollisionShapeTest {

    @Test
    void baseContentBlocksExposeCollisionShapesAndPhysicsSettings() {
        BaseTestHarness harness = BaseTestHarness.boot();

        Block slab = harness.block("oak_slab");
        assertEquals(0.5, slab.defaultState().collisionShape().maxY(), 1.0e-9);
        assertEquals(0.5, slab.stateWith(Map.of("type", "top")).collisionShape().minY(), 1.0e-9);

        Block stairs = harness.block("oak_stairs");
        BlockState east = stairs.stateWith(Map.of("facing", Direction.EAST, "half", "bottom"));
        assertTrue(east.collisionShape().boxCount() >= 2);
        assertEquals(1.0, east.collisionShape().maxY(), 1.0e-9);

        Block fence = harness.block("oak_fence");
        assertTrue(fence.stateWith(Map.of("north", true)).collisionShape().boxCount()
                > fence.defaultState().collisionShape().boxCount());
        Block gate = harness.block("oak_fence_gate");
        assertFalse(gate.defaultState().collisionShape().isEmpty());
        assertTrue(gate.stateWith(Map.of("open", true)).collisionShape().isEmpty());

        Block door = harness.block("oak_door");
        assertFalse(door.defaultState().collisionShape().isEmpty());
        assertFalse(door.defaultState().outlineShape().isEmpty());
        Block trapdoor = harness.block("oak_trapdoor");
        assertEquals(0.1875, trapdoor.defaultState().collisionShape().maxY(), 1.0e-9);

        Block pane = harness.block("glass_pane");
        assertFalse(pane.defaultState().collisionShape().isEmpty());
        Block bed = harness.block("red_bed");
        assertEquals(0.5625, bed.defaultState().collisionShape().maxY(), 1.0e-9);
        Block carpet = harness.block("red_carpet");
        assertEquals(0.0625, carpet.defaultState().collisionShape().maxY(), 1.0e-9);

        Block chest = harness.block("chest");
        assertEquals(0.875, chest.defaultState().collisionShape().maxY(), 1.0e-9);
        Block cactus = harness.block("cactus");
        assertEquals(0.0625, cactus.defaultState().collisionShape().minX(), 1.0e-9);
        Block torch = harness.block("torch");
        assertTrue(torch.defaultState().collisionShape().isEmpty());
        assertFalse(torch.defaultState().outlineShape().isEmpty());
        Block poppy = harness.block("poppy");
        assertTrue(poppy.defaultState().collisionShape().isEmpty());
        assertFalse(poppy.defaultState().outlineShape().isEmpty());

        assertEquals(0.98, harness.block("ice").defaultState().block().settings().slipperiness(), 1.0e-9);
        assertEquals(0.6, harness.block("slime_block").defaultState().block().settings().bounce(), 1.0e-9);
        assertTrue(harness.block("honey_block").defaultState().block().settings().sticky());
        assertEquals(0.4, harness.block("honey_block").defaultState().block().settings().speedFactor(), 1.0e-9);
        assertTrue(harness.block("ladder").defaultState().block().settings().climbable());
        assertTrue(harness.block("vine").defaultState().block().settings().climbable());

        for (Block block : harness.registries.registry(dev.modvoxel.api.registry.Registries.BLOCK).values()) {
            for (BlockState state : block.states()) {
                VoxelShape collision = state.collisionShape();
                VoxelShape outline = state.outlineShape();
                for (VoxelShape.Box box : collision.boxes()) {
                    assertTrue(box.minX() >= 0.0 && box.maxX() <= 1.0);
                    assertTrue(box.minY() >= 0.0 && box.maxY() <= 1.0);
                    assertTrue(box.minZ() >= 0.0 && box.maxZ() <= 1.0);
                }
                for (VoxelShape.Box box : outline.boxes()) {
                    assertTrue(box.minX() >= 0.0 && box.maxX() <= 1.0);
                    assertTrue(box.minY() >= 0.0 && box.maxY() <= 1.0);
                    assertTrue(box.minZ() >= 0.0 && box.maxZ() <= 1.0);
                }
            }
        }
    }
}
