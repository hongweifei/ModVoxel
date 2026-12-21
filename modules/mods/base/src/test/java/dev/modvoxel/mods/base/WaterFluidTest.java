package dev.modvoxel.mods.base;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.fluid.FluidSimulation;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaterFluidTest {

    @Test
    void waterPropertiesReachAndSettlingAreDeterministic() {
        waterPropertiesKeepSourceAsVariantZero();
        horizontalReachLevelsAreDeterministicAndDoNotReplaceSolids();
        twoSourcesSettleWithoutOscillation();
    }

    @Test
    void downwardFlowDrainsAndUpdatesStayBounded() {
        downwardFlowSetsFallingAndRemovingSourceDrainsAllFlow();
        fluidUpdatesAreBoundedPerTickAndHandleThousandCells();
    }

    @Test
    void flowingAndFallingStatesSurviveV3RoundTrip() throws IOException {
        flowingAndFallingStatesSurviveRoundTrip();
    }

    private void waterPropertiesKeepSourceAsVariantZero() {
        BaseTestHarness harness = BaseTestHarness.boot();
        Block water = harness.block("water");
        assertEquals(16, water.states().size());
        BlockState defaultState = water.defaultState();
        assertEquals(0, defaultState.variantIndex(), "variant 0 must remain a full water source state");
        assertEquals(8, defaultState.get(BaseMod.WATER_LEVEL));
        assertEquals(false, defaultState.get(BaseMod.WATER_FALLING));
        assertEquals(8, defaultState.values().get("level"));
        assertEquals(false, defaultState.values().get("falling"));
    }

    private void horizontalReachLevelsAreDeterministicAndDoNotReplaceSolids() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(5501L);
        fillFloor(world, 0, 15, 100, 0, 15, harness.block("stone"));
        Block water = harness.block("water");
        world.setBlockState(8, 101, 8, water.defaultState());
        tick(world, 80);
        assertWater(world, water, 8, 101, 8, 8, false);
        int[] levels = {7, 6, 5, 4, 3, 2, 1};
        for (int distance = 1; distance <= 7; distance++) {
            assertWater(world, water, 8 + distance, 101, 8, levels[distance - 1], false);
            assertWater(world, water, 8 - distance, 101, 8, levels[distance - 1], false);
            assertWater(world, water, 8, 101, 8 + distance, levels[distance - 1], false);
            assertWater(world, water, 8, 101, 8 - distance, levels[distance - 1], false);
        }
        assertEquals(harness.block("air"), world.getBlockState(0, 101, 8).block(), "distance 8 must remain air");
        assertEquals(harness.block("air"), world.getBlockState(8, 101, 0).block(), "distance 8 must remain air");
        assertWater(world, water, 9, 101, 9, 6, false);
        tick(world, 80);
        assertWater(world, water, 8 + 7, 101, 8, 1, false);
        assertEquals(harness.block("air"), world.getBlockState(0, 101, 8).block());

        World walled = harness.newWorld(5502L);
        fillFloor(walled, 0, 15, 100, 0, 15, harness.block("stone"));
        for (int[] wall : new int[][] {{7, 8}, {9, 8}, {8, 7}, {8, 9}}) {
            walled.setBlockState(wall[0], 101, wall[1], harness.block("stone").defaultState());
        }
        walled.setBlockState(8, 101, 8, water.defaultState());
        tick(walled, 80);
        for (int[] wall : new int[][] {{7, 8}, {9, 8}, {8, 7}, {8, 9}}) {
            assertEquals(harness.block("stone"), walled.getBlockState(wall[0], 101, wall[1]).block(),
                    "water must never replace solid blocks");
        }
        assertEquals(harness.block("air"), walled.getBlockState(6, 101, 8).block());
        assertWater(walled, water, 8, 101, 8, 8, false);
    }

    private void twoSourcesSettleWithoutOscillation() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(5503L);
        fillFloor(world, 0, 15, 100, 0, 15, harness.block("stone"));
        Block water = harness.block("water");
        world.setBlockState(5, 101, 5, water.defaultState());
        world.setBlockState(7, 101, 5, water.defaultState());
        tick(world, 80);
        assertWater(world, water, 5, 101, 5, 8, false);
        assertWater(world, water, 7, 101, 5, 8, false);
        assertWater(world, water, 6, 101, 5, 8, false);
        assertWater(world, water, 4, 101, 5, 7, false);
        assertWater(world, water, 8, 101, 5, 7, false);
        BlockState middle = world.getBlockState(6, 101, 5);
        BlockState left = world.getBlockState(4, 101, 5);
        tick(world, 40);
        assertEquals(middle, world.getBlockState(6, 101, 5), "two sources must settle without oscillation");
        assertEquals(left, world.getBlockState(4, 101, 5));
    }

    private void downwardFlowSetsFallingAndRemovingSourceDrainsAllFlow() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(5504L);
        fillFloor(world, 0, 15, 99, 0, 15, harness.block("stone"));
        Block water = harness.block("water");
        Block air = harness.block("air");
        BlockState wall = harness.block("stone").defaultState();
        world.setBlockState(7, 104, 8, wall);
        world.setBlockState(9, 104, 8, wall);
        world.setBlockState(8, 104, 7, wall);
        world.setBlockState(8, 104, 9, wall);
        world.setBlockState(8, 104, 8, water.defaultState());
        tick(world, 120);
        assertWater(world, water, 8, 104, 8, 8, false);
        for (int y = 103; y >= 100; y--) {
            assertWater(world, water, 8, y, 8, 8, true);
        }
        assertWater(world, water, 9, 100, 8, 7, false);
        assertWater(world, water, 10, 100, 8, 6, false);

        world.setBlockState(8, 104, 8, world.emptyState());
        tick(world, 400);
        for (int y = 99; y <= 105; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    BlockState state = world.getBlockState(x, y, z);
                    if (y == 99) {
                        assertEquals(harness.block("stone"), state.block(), "floor must remain stone");
                    } else {
                        assertNotEquals(water, state.block(), "flow should drain at " + x + "," + y + "," + z);
                    }
                }
            }
        }
    }

    private void fluidUpdatesAreBoundedPerTickAndHandleThousandCells() {
        BaseTestHarness harness = BaseTestHarness.boot();
        SimpleEventBus events = new SimpleEventBus();
        World world = new World(new WorldSettings(BaseTestHarness.STARTER_DIMENSION, 5505L),
                harness.registries, events, new DefaultWorldPipeline(events));
        Block water = harness.block("water");
        Block stone = harness.block("stone");
        FluidSimulation simulation = new FluidSimulation(events, water,
                harness.registries.registry(Registries.FLUID).getOrThrow(harness.id("water")).settings(), 64);
        // 25x40 = 1000 个源单元，被墙壁包围在地板上，横跨六个负载区块。
        for (int x = 0; x < 25; x++) {
            for (int z = 0; z < 40; z++) {
                world.setBlockState(x, 99, z, stone.defaultState());
            }
        }
        for (int x = -1; x <= 25; x++) {
            world.setBlockState(x, 100, -1, stone.defaultState());
            world.setBlockState(x, 100, 40, stone.defaultState());
        }
        for (int z = -1; z <= 40; z++) {
            world.setBlockState(-1, 100, z, stone.defaultState());
            world.setBlockState(25, 100, z, stone.defaultState());
        }
        long start = System.nanoTime();
        for (int x = 0; x < 25; x++) {
            for (int z = 0; z < 40; z++) {
                world.setBlockState(x, 100, z, water.defaultState());
            }
        }
        assertEquals(64, simulation.maxUpdatesPerTick());
        world.tick(5);
        long firstTickNs = System.nanoTime() - start;
        assertTrue(simulation.processedUpdatesThisTick() <= 64,
                "processed budget exceeded: " + simulation.processedUpdatesThisTick());
        assertTrue(simulation.deferredUpdatesThisTick() > 0, "excess fluid updates should be deferred");
        assertTrue(firstTickNs < 5_000_000_000L, "1000-cell fluid setup/tick was too slow: " + firstTickNs + "ns");
        tick(world, 40);
        assertEquals(0, simulation.pendingScheduledCount(), "bounded budget should eventually process all cells");
        for (int x = 0; x < 25; x++) {
            for (int z = 0; z < 40; z++) {
                assertWater(world, water, x, 100, z, 8, false);
            }
        }
    }

    private void flowingAndFallingStatesSurviveRoundTrip() throws IOException {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(5506L);
        fillFloor(world, 0, 15, 99, 0, 15, harness.block("stone"));
        Block water = harness.block("water");
        BlockState wall = harness.block("stone").defaultState();
        world.setBlockState(7, 104, 8, wall);
        world.setBlockState(9, 104, 8, wall);
        world.setBlockState(8, 104, 7, wall);
        world.setBlockState(8, 104, 9, wall);
        world.setBlockState(8, 104, 8, water.defaultState());
        tick(world, 80);
        BlockPos flowingPos = new BlockPos(9, 100, 8);
        BlockPos fallingPos = new BlockPos(8, 102, 8);
        BlockState flowing = world.getBlockState(flowingPos);
        BlockState falling = world.getBlockState(fallingPos);
        assertEquals(water, flowing.block());
        assertEquals(7, flowing.get(BaseMod.WATER_LEVEL));
        assertFalse(flowing.get(BaseMod.WATER_FALLING));
        assertEquals(water, falling.block());
        assertTrue(falling.get(BaseMod.WATER_FALLING));
        assertEquals(8, falling.get(BaseMod.WATER_LEVEL));

        Path dir = Files.createDirectories(Path.of(".work", "base-water-test"));
        Path file = dir.resolve("water.mvxw");
        BinaryWorldStorage storage = new BinaryWorldStorage();
        try {
            storage.save(world, file);
            World loaded = storage.load(file, harness.registries, harness.events,
                    new DefaultWorldPipeline(harness.events));
            assertEquals(flowing, loaded.getBlockState(flowingPos));
            assertEquals(falling, loaded.getBlockState(fallingPos));
            assertNotEquals(flowing, falling);
            assertEquals(7, loaded.getBlockState(flowingPos).get(BaseMod.WATER_LEVEL));
            assertTrue(loaded.getBlockState(fallingPos).get(BaseMod.WATER_FALLING));
        } finally {
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // 尽力清理.work 测试数据。
                    }
                });
            }
        }
    }

    private static void fillFloor(World world, int minX, int maxX, int y, int minZ, int maxZ, Block block) {
        BlockState state = block.defaultState();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                world.setBlockState(x, y, z, state);
            }
        }
    }

    private static void tick(World world, int count) {
        for (int index = 0; index < count; index++) {
            world.tick(world.currentTick() + 1);
        }
    }

    private static void assertWater(
            World world, Block water, int x, int y, int z, int level, boolean falling) {
        BlockState state = world.getBlockState(x, y, z);
        assertEquals(water, state.block(), "expected water at " + x + "," + y + "," + z);
        assertEquals(level, state.get(BaseMod.WATER_LEVEL), "level at " + x + "," + y + "," + z);
        assertEquals(falling, state.get(BaseMod.WATER_FALLING), "falling at " + x + "," + y + "," + z);
    }
}
