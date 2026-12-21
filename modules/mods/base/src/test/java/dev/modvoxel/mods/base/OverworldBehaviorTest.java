package dev.modvoxel.mods.base;

import dev.modvoxel.mods.base.BaseTestHarness;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.block.BlockRandomTickEvent;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityStepEvent;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverworldBehaviorTest {

    @Test
    void togglesAndNeighborConnectionsUpdateBlockStates() {
        doorsTrapdoorsFenceGatesButtonsAndPressurePlatesToggle();
        fencesAndWallsUpdateConnectionStates();
        bedsRequireHeadroomAndAreHandledByBlockUse();
    }

    @Test
    void plantsGrowOnFilteredRandomTicksAndGravityMovesSand() {
        plantsRequireSupportAndCropsAndSaplingsGrowOnRandomTicks();
        eligibleSectionDispatchesOneFilteredRandomTickPerWorldTick();
        sandGravityFallsToFirstSupport();
    }

    private void doorsTrapdoorsFenceGatesButtonsAndPressurePlatesToggle() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(101L);
        world.getOrCreateChunk(0, 0);

        Block door = harness.block("oak_door");
        BlockPos lower = new BlockPos(4, 100, 4);
        BlockPos upper = new BlockPos(4, 101, 4);
        world.setBlockState(lower, door.stateWith(Map.of("half", "bottom")));
        world.setBlockState(upper, door.stateWith(Map.of("half", "top")));
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, lower));
        assertTrue(open(world.getBlockState(lower)));
        assertTrue(open(world.getBlockState(upper)));
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, lower));
        assertFalse(open(world.getBlockState(lower)));
        assertFalse(open(world.getBlockState(upper)));

        Block trapdoor = harness.block("oak_trapdoor");
        BlockPos trapPos = new BlockPos(6, 100, 4);
        world.setBlockState(trapPos, trapdoor.defaultState());
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, trapPos));
        assertTrue(open(world.getBlockState(trapPos)));
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, trapPos));
        assertFalse(open(world.getBlockState(trapPos)));

        Block gate = harness.block("oak_fence_gate");
        BlockPos gatePos = new BlockPos(8, 100, 4);
        world.setBlockState(gatePos, gate.defaultState());
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, gatePos));
        assertTrue(open(world.getBlockState(gatePos)));
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, gatePos));
        assertFalse(open(world.getBlockState(gatePos)));

        Block button = harness.block("stone_button");
        BlockPos buttonPos = new BlockPos(10, 100, 4);
        world.setBlockState(buttonPos, button.defaultState());
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, buttonPos));
        assertTrue(Boolean.TRUE.equals(world.getBlockState(buttonPos).values().get("powered")));
        BaseTestHarness.tick(world, 10);
        assertFalse(Boolean.TRUE.equals(world.getBlockState(buttonPos).values().get("powered")));

        Block plate = harness.block("stone_pressure_plate");
        BlockPos platePos = new BlockPos(12, 100, 4);
        world.setBlockState(platePos, plate.defaultState());
        EntityType type = harness.registries.registry(Registries.ENTITY_TYPE).getOrThrow(harness.id("item"));
        Entity entity = new Entity(1, type, new Vec3(12.5, 100.0, 4.5));
        harness.events.post(new EntityStepEvent(world, entity, platePos, world.getBlockState(platePos)));
        assertTrue(Boolean.TRUE.equals(world.getBlockState(platePos).values().get("powered")));
        BaseTestHarness.tick(world, 10);
        assertFalse(Boolean.TRUE.equals(world.getBlockState(platePos).values().get("powered")));
    }

    private void bedsRequireHeadroomAndAreHandledByBlockUse() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(105L);
        world.getOrCreateChunk(0, 0);
        BlockPos bedPos = new BlockPos(4, 100, 4);
        world.setBlockState(new BlockPos(4, 99, 4), harness.block("stone").defaultState());
        world.setBlockState(bedPos, harness.block("red_bed").defaultState());
        world.setBlockState(new BlockPos(4, 101, 4), world.emptyState());
        world.setBlockState(new BlockPos(4, 102, 4), world.emptyState());
        assertTrue(BlockActions.useBlock(world, harness.events, null, -1, bedPos));

        world.setBlockState(new BlockPos(4, 101, 4), harness.block("stone").defaultState());
        assertFalse(BlockActions.useBlock(world, harness.events, null, -1, bedPos),
                "obstructed bed cannot be used");
    }

    private void fencesAndWallsUpdateConnectionStates() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(102L);
        world.getOrCreateChunk(0, 0);

        BlockPos fencePos = new BlockPos(5, 100, 5);
        world.setBlockState(fencePos, harness.block("oak_fence").defaultState());
        assertFalse(side(world.getBlockState(fencePos), "east"));
        world.setBlockState(new BlockPos(6, 100, 5), harness.block("stone").defaultState());
        assertTrue(side(world.getBlockState(fencePos), "east"), "fence should connect to full solid block");
        world.setBlockState(new BlockPos(6, 100, 5), world.emptyState());
        assertFalse(side(world.getBlockState(fencePos), "east"), "fence should disconnect after support removed");

        BlockPos otherFence = new BlockPos(5, 100, 6);
        world.setBlockState(otherFence, harness.block("oak_fence").defaultState());
        assertTrue(side(world.getBlockState(fencePos), "south"));
        assertTrue(side(world.getBlockState(otherFence), "north"));

        BlockPos wallPos = new BlockPos(8, 100, 5);
        world.setBlockState(wallPos, harness.block("cobblestone_wall").defaultState());
        world.setBlockState(new BlockPos(9, 100, 5), harness.block("stone").defaultState());
        assertTrue(side(world.getBlockState(wallPos), "east"));
    }

    private void plantsRequireSupportAndCropsAndSaplingsGrowOnRandomTicks() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(103L);
        world.getOrCreateChunk(0, 0);

        BlockPos ground = new BlockPos(6, 100, 6);
        BlockPos cropPos = new BlockPos(6, 101, 6);
        world.setBlockState(ground, harness.block("dirt").defaultState());
        world.setBlockState(cropPos, harness.block("wheat").defaultState());
        assertEquals(harness.block("wheat"), world.getBlockState(cropPos).block());
        world.setBlockState(ground, world.emptyState());
        assertEquals(world.emptyState(), world.getBlockState(cropPos), "crop should break when support is removed");

        BlockPos farm = new BlockPos(8, 100, 6);
        BlockPos growPos = new BlockPos(8, 101, 6);
        world.setBlockState(farm, harness.block("farmland").defaultState());
        world.setBlockState(growPos, harness.block("wheat").defaultState());
        for (int step = 1; step <= 7; step++) {
            assertTrue(world.triggerRandomTick(growPos));
            assertEquals(step, world.getBlockState(growPos).values().get("age"), "age after " + step + " ticks");
        }
        world.triggerRandomTick(growPos);
        assertEquals(7, world.getBlockState(growPos).values().get("age"), "crop growth caps at age 7");

        BlockPos saplingGround = new BlockPos(10, 100, 6);
        BlockPos saplingPos = new BlockPos(10, 101, 6);
        world.setBlockState(saplingGround, harness.block("grass_block").defaultState());
        world.setBlockState(saplingPos, harness.block("oak_sapling").defaultState());
        world.triggerRandomTick(saplingPos);
        assertEquals(1, world.getBlockState(saplingPos).values().get("stage"));
        world.triggerRandomTick(saplingPos);
        assertEquals(harness.block("oak_log"), world.getBlockState(new BlockPos(10, 102, 6)).block(),
                "mature sapling should grow a trunk");
        assertEquals(world.emptyState(), world.getBlockState(saplingPos),
                "sapling is replaced after tree growth");
    }

    private void eligibleSectionDispatchesOneFilteredRandomTickPerWorldTick() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(4242L);
        world.gameRules().setInt("randomTickSpeed", 1);
        var chunk = world.getOrCreateChunk(0, 0);
        int sectionIndex = chunk.sectionCount() - 2;
        BlockState matureWheat = harness.block("wheat").stateWith(Map.of("age", 7));
        chunk.section(sectionIndex).fill(matureWheat);
        assertEquals(4096, chunk.section(sectionIndex).randomTickableCount());

        AtomicInteger events = new AtomicInteger();
        AtomicInteger wheatEvents = new AtomicInteger();
        AtomicLong lastTick = new AtomicLong(-1L);
        var subscription = harness.events.subscribe(BlockRandomTickEvent.class, event -> {
            events.incrementAndGet();
            lastTick.set(event.currentTick());
            if (event.state().equals(matureWheat) && event.state().block() == harness.block("wheat")) {
                wheatEvents.incrementAndGet();
            }
        });
        for (int tick = 0; tick < 4; tick++) {
            world.tick(world.currentTick() + 1);
        }
        subscription.unsubscribe();

        assertEquals(4, events.get(), "one filtered random tick event per eligible section per tick");
        assertEquals(4, wheatEvents.get());
        assertEquals(4L, lastTick.get());
        assertEquals(matureWheat, chunk.section(sectionIndex).palette().get(0),
                "listener growth at age 7 should leave the crop unchanged");
    }

    private void sandGravityFallsToFirstSupport() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(104L);
        world.getOrCreateChunk(0, 0);
        BlockPos platform = new BlockPos(4, 80, 4);
        BlockPos sandPos = new BlockPos(4, 90, 4);
        world.setBlockState(platform, harness.block("stone").defaultState());
        world.setBlockState(sandPos, harness.block("sand").defaultState());
        world.tick(world.currentTick() + 1);
        assertEquals(world.emptyState(), world.getBlockState(sandPos), "source sand should be cleared");
        assertEquals(harness.block("sand"), world.getBlockState(new BlockPos(4, 81, 4)).block(),
                "sand should fall to the block above support");
    }

    private static boolean open(BlockState state) {
        return Boolean.TRUE.equals(state.values().get("open"));
    }

    private static boolean side(BlockState state, String side) {
        return Boolean.TRUE.equals(state.values().get(side));
    }
}
