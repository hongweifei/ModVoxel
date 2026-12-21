package dev.modvoxel.mods.base;

import com.sun.management.ThreadMXBean;
import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.loot.LootTableRoller;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 引擎刻、AI、碰撞、流体、查找和启动路径的可重现微基准。 */
class EnginePerformanceTest {

    private static final ThreadMXBean BEAN = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    private static final class BenchEvent extends Event {
        private BenchEvent() {
            super(false);
        }
    }

    @Test
    void engineHotPathsBenchmarkSuite() {
        BaseTestHarness harness = startupAllBundledModsBenchmark();
        entityTickAndAiBenchmarkWithAllEntityTypes(harness);
        collisionMoveBenchmark(harness);
        blockQueryAndShapeBenchmark(harness);
        recipeAndLootLookupBenchmark(harness);
        fluidSimulationBenchmark(harness);
        eventBusDispatchBenchmark();
    }

    private static BaseTestHarness startupAllBundledModsBenchmark() {
        long before = BEAN.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        BaseTestHarness harness = BaseTestHarness.boot();
        long elapsed = System.nanoTime() - start;
        long allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("STARTUP_BENCH mods=8 blocks=%d items=%d ms=%.3f bytes=%d%n",
                harness.registries.registry(Registries.BLOCK).size(),
                harness.registries.registry(Registries.ITEM).size(),
                elapsed / 1_000_000.0, allocated);
        assertTrue(harness.registries.isFrozen());
        return harness;
    }

    private static void entityTickAndAiBenchmarkWithAllEntityTypes(BaseTestHarness harness) {
        World world = harness.newWorld(9101L);
        Block stone = harness.block("stone");
        for (int x = 0; x <= 31; x++) {
            for (int z = 0; z <= 31; z++) {
                world.setBlockState(x, 100, z, stone.defaultState());
            }
        }
        List<EntityType> types = new ArrayList<>(harness.registries.registry(Registries.ENTITY_TYPE).values());
        int spawned = 0;
        for (int copy = 0; copy < 2; copy++) {
            for (int index = 0; index < types.size(); index++) {
                int slot = copy * types.size() + index;
                double x = 1.5 + (slot % 16) * 1.8;
                double z = 1.5 + ((slot / 16) % 16) * 1.8;
                Entity entity = new Entity(world.allocateEntityId(), types.get(index), new Vec3(x, 101.0, z));
                if (world.addEntity(entity)) {
                    spawned++;
                }
            }
        }
        for (int tick = 0; tick < 5; tick++) {
            world.tick(world.currentTick() + 1);
        }
        long before = BEAN.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        int ticks = 20;
        for (int tick = 0; tick < ticks; tick++) {
            world.tick(world.currentTick() + 1);
        }
        long elapsed = System.nanoTime() - start;
        long allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("ENTITY_TICK_BENCH types=%d spawned=%d alive=%d ticks=%d avgMsPerTick=%.4f avgBytesPerTick=%.1f%n",
                types.size(), spawned, world.entityCount(), ticks,
                elapsed / 1_000_000.0 / ticks, allocated / (double) ticks);
        assertEquals(types.size(), harness.registries.registry(Registries.ENTITY_TYPE).size());
        assertTrue(world.entityCount() > 0);
        assertTrue(allocated / (double) ticks < 100_000.0,
                "entity tick allocation should stay below the regression guard");
    }

    private static void collisionMoveBenchmark(BaseTestHarness harness) {
        World world = harness.newWorld(9102L);
        Block stone = harness.block("stone");
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 10; z++) {
                world.setBlockState(x, 100, z, stone.defaultState());
            }
        }
        EntityType walker = harness.registries.registry(Registries.ENTITY_TYPE)
                .getOrThrow(ResourceLocation.of(BaseMod.NAMESPACE, "zombie"));
        Entity entity = new Entity(world.allocateEntityId(), walker, new Vec3(5.5, 101.0, 5.5));
        Vec3 down = new Vec3(0.0, -0.01, 0.0);
        for (int i = 0; i < 1000; i++) {
            EntityPhysics.move(world, entity, down);
        }
        long before = BEAN.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        int ops = 100_000;
        for (int i = 0; i < ops; i++) {
            EntityPhysics.move(world, entity, down);
        }
        long elapsed = System.nanoTime() - start;
        long allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("COLLISION_MOVE_BENCH ops=%d nsPerOp=%.2f bytesPerOp=%.2f%n",
                ops, elapsed / (double) ops, allocated / (double) ops);
        assertTrue(allocated / (double) ops < 8.0,
                "blocked collision movement should not allocate per move");
    }

    private static void blockQueryAndShapeBenchmark(BaseTestHarness harness) {
        World world = harness.newWorld(9103L);
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                world.getOrCreateChunk(cx, cz);
            }
        }
        int[] xs = new int[256];
        int[] zs = new int[256];
        for (int index = 0; index < xs.length; index++) {
            xs[index] = (index % 16 - 8) * 16 + 8;
            zs[index] = ((index / 16) % 16 - 8) * 16 + 8;
        }
        for (int index = 0; index < 1000; index++) {
            world.getLoadedBlockStateOrNull(xs[index & 255], 0, zs[index & 255]);
        }
        long before = BEAN.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        int queries = 1_000_000;
        int nonNull = 0;
        for (int index = 0; index < queries; index++) {
            int slot = index & 255;
            if (world.getLoadedBlockStateOrNull(xs[slot], 0, zs[slot]) != null) {
                nonNull++;
            }
        }
        long elapsed = System.nanoTime() - start;
        long allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("BLOCK_QUERY_BENCH ops=%d nsPerOp=%.2f bytesPerOp=%.2f nonNull=%d%n",
                queries, elapsed / (double) queries, allocated / (double) queries, nonNull);
        assertTrue(allocated / (double) queries < 1.0,
                "chunk cache must avoid boxed-key allocations for loaded and unloaded lookups");
        assertTrue(nonNull > 0);

        List<BlockState> allStates = new ArrayList<>();
        for (Block block : harness.registries.registry(Registries.BLOCK).values()) {
            allStates.addAll(block.states());
        }
        // 温暖慵懒造型缓存。
        for (BlockState state : allStates) {
            state.collisionShape();
            state.outlineShape();
        }
        before = BEAN.getCurrentThreadAllocatedBytes();
        start = System.nanoTime();
        int shapeOps = 200;
        double sink = 0.0;
        for (int round = 0; round < shapeOps; round++) {
            for (BlockState state : allStates) {
                sink += state.collisionShape().maxY() + state.outlineShape().maxY();
            }
        }
        elapsed = System.nanoTime() - start;
        allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("SHAPE_QUERY_BENCH states=%d rounds=%d nsPerShapeQuery=%.2f bytesPerOp=%.2f sink=%.1f%n",
                allStates.size(), shapeOps,
                elapsed / (double) (shapeOps * allStates.size() * 2),
                allocated / (double) (shapeOps * allStates.size() * 2), sink);
        assertTrue(allocated / (double) (shapeOps * allStates.size() * 2) < 1.0,
                "cached shape queries must not allocate per query");
    }

    private static void recipeAndLootLookupBenchmark(BaseTestHarness harness) {
        RecipeManager recipes = harness.recipes;
        ItemStack stone = ItemStack.of(harness.item("stone"), 1);
        CraftingGrid grid = new CraftingGrid(3, 3);
        grid.set(0, 0, stone);
        for (int i = 0; i < 100; i++) {
            recipes.find(grid);
        }
        long before = BEAN.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        int craftOps = 10_000;
        for (int i = 0; i < craftOps; i++) {
            recipes.find(grid);
        }
        long elapsed = System.nanoTime() - start;
        long allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("RECIPE_CRAFT_BENCH recipes=%d ops=%d nsPerOp=%.2f bytesPerOp=%.2f%n",
                recipes.size(), craftOps, elapsed / (double) craftOps, allocated / (double) craftOps);
        assertTrue(allocated / (double) craftOps < 2048.0,
                "crafting miss lookup must use the item candidate index");

        ItemStack dirt = ItemStack.of(harness.item("dirt"), 1);
        for (int i = 0; i < 100; i++) {
            recipes.findCooking(dirt);
            recipes.findStonecutting(dirt);
        }
        before = BEAN.getCurrentThreadAllocatedBytes();
        start = System.nanoTime();
        int cookOps = 50_000;
        for (int i = 0; i < cookOps; i++) {
            recipes.findCooking(dirt);
        }
        elapsed = System.nanoTime() - start;
        allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("RECIPE_COOKING_MISS_BENCH recipes=%d ops=%d nsPerOp=%.2f bytesPerOp=%.2f%n",
                recipes.cookingRecipeCount(), cookOps, elapsed / (double) cookOps, allocated / (double) cookOps);
        assertTrue(allocated / (double) cookOps < 1.0, "cooking miss lookup must not allocate per call");

        before = BEAN.getCurrentThreadAllocatedBytes();
        start = System.nanoTime();
        int stoneOps = 20_000;
        for (int i = 0; i < stoneOps; i++) {
            recipes.findStonecutting(dirt);
        }
        elapsed = System.nanoTime() - start;
        allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("RECIPE_STONECUTTING_MISS_BENCH recipes=%d ops=%d nsPerOp=%.2f bytesPerOp=%.2f%n",
                recipes.stonecuttingRecipeCount(), stoneOps, elapsed / (double) stoneOps,
                allocated / (double) stoneOps);
        assertTrue(allocated / (double) stoneOps < 1.0,
                "stonecutting miss lookup must not allocate per call");

        LootTable loot = harness.registries.registry(Registries.LOOT_TABLE)
                .getOrThrow(ResourceLocation.of(BaseMod.NAMESPACE, "blocks/sulfur"));
        DeterministicRandom random = new DeterministicRandom(123L);
        for (int i = 0; i < 100; i++) {
            LootTableRoller.roll(loot, harness.registries, random);
        }
        before = BEAN.getCurrentThreadAllocatedBytes();
        start = System.nanoTime();
        int lootOps = 100_000;
        for (int i = 0; i < lootOps; i++) {
            LootTableRoller.roll(loot, harness.registries, random);
        }
        elapsed = System.nanoTime() - start;
        allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("LOOT_ROLL_BENCH ops=%d nsPerOp=%.2f bytesPerOp=%.2f%n",
                lootOps, elapsed / (double) lootOps, allocated / (double) lootOps);
        assertTrue(allocated / (double) lootOps < 160.0,
                "loot rolls should avoid Optional/list-copy overhead");
    }

    private static void fluidSimulationBenchmark(BaseTestHarness harness) {
        World world = harness.newWorld(9104L);
        Block stone = harness.block("stone");
        Block water = harness.block("water");
        for (int x = 0; x <= 25; x++) {
            for (int z = 0; z <= 40; z++) {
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
        for (int x = 0; x < 25; x++) {
            for (int z = 0; z < 40; z++) {
                world.setBlockState(x, 100, z, water.defaultState());
            }
        }
        for (int tick = 0; tick < 10; tick++) {
            world.tick(world.currentTick() + 1);
        }
        long before = BEAN.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        int ticks = 30;
        for (int tick = 0; tick < ticks; tick++) {
            world.tick(world.currentTick() + 1);
        }
        long elapsed = System.nanoTime() - start;
        long allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("FLUID_SIM_BENCH cells=1000 ticks=%d avgMsPerTick=%.4f avgBytesPerTick=%.1f%n",
                ticks, elapsed / 1_000_000.0 / ticks, allocated / (double) ticks);
        assertTrue(world.pendingBlockTicks() >= 0);
        assertTrue(allocated / (double) ticks < 10_000.0,
                "stable fluid basin simulation should not allocate per cell update");
    }

    private static void eventBusDispatchBenchmark() {
        SimpleEventBus empty = new SimpleEventBus();
        BenchEvent event = new BenchEvent();
        for (int i = 0; i < 1000; i++) {
            empty.post(event);
        }
        long before = BEAN.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        int ops = 500_000;
        for (int i = 0; i < ops; i++) {
            empty.post(event);
        }
        long elapsed = System.nanoTime() - start;
        long allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("EVENT_BUS_NO_LISTENER_BENCH ops=%d nsPerOp=%.2f bytesPerOp=%.2f%n",
                ops, elapsed / (double) ops, allocated / (double) ops);

        SimpleEventBus busy = new SimpleEventBus();
        for (int i = 0; i < 4; i++) {
            busy.subscribe(BenchEvent.class, ignored -> {
            });
        }
        for (int i = 0; i < 1000; i++) {
            busy.post(event);
        }
        before = BEAN.getCurrentThreadAllocatedBytes();
        start = System.nanoTime();
        for (int i = 0; i < ops; i++) {
            busy.post(event);
        }
        elapsed = System.nanoTime() - start;
        allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("EVENT_BUS_FOUR_LISTENER_BENCH ops=%d nsPerOp=%.2f bytesPerOp=%.2f%n",
                ops, elapsed / (double) ops, allocated / (double) ops);

        before = BEAN.getCurrentThreadAllocatedBytes();
        start = System.nanoTime();
        for (int i = 0; i < ops; i++) {
            busy.hasListeners(BenchEvent.class);
        }
        elapsed = System.nanoTime() - start;
        allocated = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("EVENT_BUS_HAS_LISTENERS_BENCH ops=%d nsPerOp=%.2f bytesPerOp=%.2f%n",
                ops, elapsed / (double) ops, allocated / (double) ops);
        assertTrue(allocated / (double) ops < 1.0,
                "event bus dispatch/presence checks must not allocate per call");
    }
}
