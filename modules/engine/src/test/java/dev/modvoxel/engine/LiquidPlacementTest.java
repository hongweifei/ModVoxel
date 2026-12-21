package dev.modvoxel.engine;

import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.action.BlockPlaceEvent;
import dev.modvoxel.engine.fluid.FluidSimulation;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiquidPlacementTest {

    @Test
    void placementReplacesSourceFlowingAndUnregisteredLiquids() {
        TestContent content = TestContent.create();
        World world = content.newWorld(31L);
        Inventory inventory = new Inventory(2);
        inventory.setStack(0, ItemStack.of(content.stoneItem, 8));

        BlockProperty<Integer> level = intProperty(content, "level");
        BlockProperty<Boolean> falling = boolProperty(content, "falling");
        BlockState flowingWater = content.water.defaultState()
                .with(level, 7)
                .with(falling, false);
        BlockPos sourcePosition = new BlockPos(4, 20, 4);
        BlockPos flowingPosition = new BlockPos(4, 20, 6);
        BlockPos unregisteredPosition = new BlockPos(4, 20, 8);
        world.setBlockState(sourcePosition, content.water.defaultState());
        world.setBlockState(flowingPosition, flowingWater);
        world.setBlockState(unregisteredPosition, content.unregisteredLiquid.defaultState());

        List<BlockState> replacedStates = new ArrayList<>();
        dev.modvoxel.api.event.Subscription subscription = content.events.subscribe(BlockPlaceEvent.class,
                event -> replacedStates.add(event.previousState()));
        try {
            assertTrue(BlockActions.tryPlace(world, content.events, inventory, 0, sourcePosition));
            assertTrue(BlockActions.tryPlace(world, content.events, inventory, 0, flowingPosition));
            assertTrue(BlockActions.tryPlace(world, content.events, inventory, 0, unregisteredPosition));
        } finally {
            subscription.unsubscribe();
        }

        assertEquals(List.of(content.water.defaultState(), flowingWater, content.unregisteredLiquid.defaultState()),
                replacedStates);
        assertEquals(content.stone.defaultState(), world.getBlockState(sourcePosition));
        assertEquals(content.stone.defaultState(), world.getBlockState(flowingPosition));
        assertEquals(content.stone.defaultState(), world.getBlockState(unregisteredPosition));
        assertEquals(5, inventory.getStack(0).count());
    }

    @Test
    void replacingFluidSourceUpdatesAdjacentFluidOnScheduledTick() {
        TestContent content = TestContent.create();
        World world = content.newWorld(32L);
        FluidSettings settings = content.registries.registry(Registries.FLUID)
                .getOrThrow(TestContent.id("water")).settings();
        new FluidSimulation(content.events, content.water, settings, FluidSimulation.DEFAULT_MAX_UPDATES_PER_TICK);

        BlockPos sourcePosition = new BlockPos(4, 20, 4);
        BlockPos eastPosition = new BlockPos(5, 20, 4);
        world.setBlockState(4, 19, 4, content.stone.defaultState());
        world.setBlockState(sourcePosition, content.water.defaultState());
        tick(world, 5);

        BlockProperty<Integer> level = intProperty(content, "level");
        assertEquals(content.water, world.getBlockState(eastPosition).block());
        assertEquals(7, world.getBlockState(eastPosition).get(level));

        Inventory inventory = new Inventory(1);
        inventory.setStack(0, ItemStack.of(content.stoneItem, 1));
        assertTrue(BlockActions.tryPlace(world, content.events, inventory, 0, sourcePosition));
        assertEquals(content.stone.defaultState(), world.getBlockState(sourcePosition));
        assertEquals(content.water, world.getBlockState(eastPosition).block(),
                "adjacent water remains until its scheduled fluid tick");

        tick(world, 5);
        assertEquals(content.air.defaultState(), world.getBlockState(eastPosition),
                "removing the source must drain adjacent flowing water");
        assertEquals(content.stone.defaultState(), world.getBlockState(sourcePosition));
    }

    @SuppressWarnings("unchecked")
    private static BlockProperty<Integer> intProperty(TestContent content, String name) {
        return (BlockProperty<Integer>) content.water.property(name).orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private static BlockProperty<Boolean> boolProperty(TestContent content, String name) {
        return (BlockProperty<Boolean>) content.water.property(name).orElseThrow();
    }

    private static void tick(World world, int count) {
        for (int index = 0; index < count; index++) {
            world.tick(world.currentTick() + 1);
        }
    }
}
