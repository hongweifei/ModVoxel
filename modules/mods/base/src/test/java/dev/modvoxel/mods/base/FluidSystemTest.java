package dev.modvoxel.mods.base;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.fluid.FluidEnterEvent;
import dev.modvoxel.engine.fluid.FluidExitEvent;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FluidSystemTest {

    @Test
    void fluidsRegisterFlowAndReactDeterministically() {
        registersWaterAndLavaFluidsWithSettingsAndTags();
        lavaFlowsThreeBlocksAndKeepsItsLevels();
        waterAndLavaInteractionsProduceObsidianStoneAndCobblestone();
    }

    @Test
    void fluidContactDrowningDamageAndTransitionEvents() {
        fluidContactUsesSurfaceHeightAndReportsEyeSubmersion();
        waterDrowningLavaDamageAndFluidTransitionEventsAreDeterministic();
    }

    @Test
    void fluidPhysicsFollowsConfiguredSettings() {
        fluidPhysicsReadsSettingsForDragBuoyancyAndSwimSpeed();
    }

    private void registersWaterAndLavaFluidsWithSettingsAndTags() {
        BaseTestHarness harness = BaseTestHarness.boot();
        var fluids = harness.registries.registry(Registries.FLUID);
        assertEquals(2, fluids.size());
        Fluid water = fluids.getOrThrow(harness.id("water"));
        Fluid lava = fluids.getOrThrow(harness.id("lava"));
        assertEquals(harness.id("water"), water.block());
        assertEquals(harness.id("lava"), lava.block());
        assertEquals(7, water.settings().flowDistance());
        assertEquals(5, water.settings().tickDelay());
        assertTrue(water.settings().drowns());
        assertTrue(water.settings().infiniteSource());
        assertEquals(0.0, water.settings().damagePerSecond(), 0.0);
        assertEquals(3, lava.settings().flowDistance());
        assertEquals(30, lava.settings().tickDelay());
        assertEquals(15, lava.settings().lightEmission());
        assertEquals(4.0, lava.settings().damagePerSecond(), 0.0);
        assertFalse(lava.settings().drowns());
        assertFalse(lava.settings().translucent());
        assertTrue(harness.registries.tags().members(BaseMod.WATER_FLUID_TAG)
                .contains(fluids.keyOfOrThrow(water)));
        assertTrue(harness.registries.tags().members(BaseMod.LAVA_FLUID_TAG)
                .contains(fluids.keyOfOrThrow(lava)));
        assertEquals(16, harness.block("lava").states().size());
    }

    private void lavaFlowsThreeBlocksAndKeepsItsLevels() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(8101L);
        Block stone = harness.block("stone");
        Block air = harness.block("air");
        Block lava = harness.block("lava");
        for (int x = 0; x <= 16; x++) {
            for (int z = 0; z <= 16; z++) {
                world.setBlockState(x, 100, z, stone.defaultState());
            }
        }
        world.setBlockState(8, 101, 8, lava.defaultState());
        BaseTestHarness.tick(world, 240);
        assertLava(world, lava, 8, 101, 8, 8);
        assertLava(world, lava, 9, 101, 8, 7);
        assertLava(world, lava, 10, 101, 8, 6);
        assertLava(world, lava, 11, 101, 8, 5);
        assertEquals(air, world.getBlockState(12, 101, 8).block(), "lava reach is limited to three blocks");
        assertLava(world, lava, 8, 101, 9, 7);
        assertLava(world, lava, 8, 101, 10, 6);
        assertLava(world, lava, 8, 101, 11, 5);
        assertEquals(air, world.getBlockState(8, 101, 12).block());
    }

    private void waterAndLavaInteractionsProduceObsidianStoneAndCobblestone() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(8102L);
        Block stone = harness.block("stone");
        Block cobblestone = harness.block("cobblestone");
        Block obsidian = harness.block("obsidian");
        Block water = harness.block("water");
        Block lava = harness.block("lava");
        for (int x = 0; x <= 16; x++) {
            for (int z = 0; z <= 16; z++) {
                world.setBlockState(x, 100, z, stone.defaultState());
            }
        }
        // 源熔岩 + 源水 -> 邻近单元的黑曜石。
        world.setBlockState(5, 101, 5, water.defaultState());
        world.setBlockState(6, 101, 5, lava.defaultState());
        assertEquals(obsidian, world.getBlockState(5, 101, 5).block());
        assertEquals(lava, world.getBlockState(6, 101, 5).block());

        // 流动的熔岩 + 源水 -> 转换后的细胞处的石头。
        BlockState flowingLava = lava.defaultState()
                .with(BaseMod.WATER_LEVEL, 7)
                .with(BaseMod.WATER_FALLING, false);
        world.setBlockState(3, 101, 3, water.defaultState());
        world.setBlockState(4, 101, 3, flowingLava);
        assertEquals(stone, world.getBlockState(3, 101, 3).block());
        assertEquals(lava, world.getBlockState(4, 101, 3).block());

        // 流动的熔岩 + 流动的水 -> 改造后的牢房处的鹅卵石。
        BlockState flowingWater = water.defaultState()
                .with(BaseMod.WATER_LEVEL, 7)
                .with(BaseMod.WATER_FALLING, false);
        world.setBlockState(10, 101, 10, flowingWater);
        world.setBlockState(11, 101, 10, flowingLava);
        assertEquals(cobblestone, world.getBlockState(10, 101, 10).block());
        assertEquals(lava, world.getBlockState(11, 101, 10).block());
        assertEquals(stone, world.getBlockState(3, 101, 3).block());
    }

    private void fluidContactUsesSurfaceHeightAndReportsEyeSubmersion() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(8103L);
        Block water = harness.block("water");
        world.setBlockState(3, 101, 3, water.defaultState());
        FluidState state = world.fluidAt(3, 101, 3).orElseThrow();
        assertEquals(8, state.level());
        assertFalse(state.falling());
        assertTrue(state.source());
        assertEquals(8.0 / 9.0, state.surfaceHeight(), 1.0e-9);
        Entity submerged = new Entity(1, walker(harness), new Vec3(3.5, 101.0, 3.5));
        Entity above = new Entity(2, walker(harness), new Vec3(3.5, 102.5, 3.5));
        FluidContact wet = EntityPhysics.liquidContact(world, submerged);
        assertTrue(wet.touching());
        assertTrue(wet.eyeSubmerged());
        assertTrue(wet.isFluid());
        assertEquals(8.0 / 9.0, wet.surfaceY() - 101.0, 1.0e-9);
        assertTrue(wet.submergedFraction(0.8) > 0.9);
        FluidContact dry = EntityPhysics.liquidContact(world, above);
        assertFalse(dry.touching());
        assertFalse(dry.eyeSubmerged());
    }

    private void waterDrowningLavaDamageAndFluidTransitionEventsAreDeterministic() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(8104L);
        List<FluidEnterEvent> enters = new ArrayList<>();
        List<FluidExitEvent> exits = new ArrayList<>();
        harness.events.subscribe(FluidEnterEvent.class, event -> {
            if (event.world() == world) {
                enters.add(event);
            }
        });
        harness.events.subscribe(FluidExitEvent.class, event -> {
            if (event.world() == world) {
                exits.add(event);
            }
        });
        Block water = harness.block("water");
        Block lava = harness.block("lava");
        world.setBlockState(4, 100, 4, harness.block("stone").defaultState());
        world.setBlockState(4, 101, 4, water.defaultState());
        Entity swimmer = new Entity(world.allocateEntityId(), walker(harness), new Vec3(4.5, 101.0, 4.5));
        swimmer.setAirSupply(0);
        world.addEntity(swimmer);
        BaseTestHarness.advanceTo(world, 20);
        assertEquals(18.0, swimmer.health(), 1.0e-9, "drowning deals 2 damage every 20 ticks");
        assertEquals(1, enters.size());
        assertNotNull(swimmer.activeFluidState());
        assertEquals(BaseMod.NAMESPACE, swimmer.activeFluidState().fluid().block().namespace());
        assertEquals("water", swimmer.activeFluidState().fluid().block().path());

        world.setBlockState(4, 101, 4, world.emptyState());
        world.tick(21);
        assertEquals(1, exits.size());
        assertTrue(swimmer.airSupply() > 0);
        assertEquals(null, swimmer.activeFluidState());

        World lavaWorld = harness.newWorld(8204L);
        lavaWorld.setBlockState(8, 100, 8, harness.block("stone").defaultState());
        lavaWorld.setBlockState(8, 101, 8, lava.defaultState());
        Entity burning = new Entity(lavaWorld.allocateEntityId(), walker(harness), new Vec3(8.5, 101.0, 8.5));
        lavaWorld.addEntity(burning);
        BaseTestHarness.advanceTo(lavaWorld, 20);
        assertEquals(16.0, burning.health(), 1.0e-9, "lava contact deals 4 damage per second");
        assertFalse(burning.isDead());
    }

    private void fluidPhysicsReadsSettingsForDragBuoyancyAndSwimSpeed() {
        BaseTestHarness harness = BaseTestHarness.boot();
        World world = harness.newWorld(8105L);
        Block water = harness.block("water");
        Block lava = harness.block("lava");
        world.setBlockState(2, 101, 2, water.defaultState());
        world.setBlockState(6, 101, 6, lava.defaultState());
        Entity wet = new Entity(1, walker(harness), new Vec3(2.5, 101.0, 2.5));
        Entity hot = new Entity(2, walker(harness), new Vec3(6.5, 101.0, 6.5));
        assertEquals(0.55, EntityPhysics.liquidSwimSpeed(world, wet), 1.0e-9);
        assertEquals(0.25, EntityPhysics.liquidSwimSpeed(world, hot), 1.0e-9);
        Vec3 initial = new Vec3(1.0, 0.0, 0.0);
        Vec3 waterStep = EntityPhysics.applyLiquidPhysicsStep(
                world, wet, initial, 28.0, 1.0, 0.0, 0.05);
        Vec3 lavaStep = EntityPhysics.applyLiquidPhysicsStep(
                world, hot, initial, 28.0, 1.0, 0.0, 0.05);
        assertEquals(1.0 * 0.8, waterStep.x(), 1.0e-9);
        assertEquals(1.0 * 0.5, lavaStep.x(), 1.0e-9);
        assertTrue(waterStep.y() > lavaStep.y(), "water swim acceleration exceeds lava");
        FluidSettings waterSettings = waterFluid(harness).settings();
        assertEquals(0.55, waterSettings.swimSpeed(), 0.0);
    }

    private static Fluid waterFluid(BaseTestHarness harness) {
        return harness.registries.registry(Registries.FLUID).getOrThrow(harness.id("water"));
    }

    private static EntityType walker(BaseTestHarness harness) {
        return harness.registries.registry(Registries.ENTITY_TYPE).getOrThrow(harness.id("drift_cube"));
    }

    private static void assertLava(World world, Block lava, int x, int y, int z, int level) {
        BlockState state = world.getBlockState(x, y, z);
        assertEquals(lava, state.block(), "expected lava at " + x + "," + y + "," + z);
        assertEquals(level, state.get(BaseMod.WATER_LEVEL));
        assertFalse(state.get(BaseMod.WATER_FALLING));
    }
}
