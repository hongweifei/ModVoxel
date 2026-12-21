package dev.modvoxel.tools;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.action.BreakResult;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.CraftingResult;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 运行捆绑内容演示：地形挖掘、放置、制作链、工具损坏和保存/加载往返。
 */
final class DemoCommand {

    private DemoCommand() {
    }

    static void run(ToolOptions.Demo options) {
        Path workDirectory = options.workDirectory().toAbsolutePath().normalize();
        try {
            Files.createDirectories(workDirectory);
        } catch (IOException failure) {
            throw new IllegalStateException("Failed to create demo work directory " + workDirectory, failure);
        }
        Path saveFile = workDirectory.resolve("demo-world.mvxw");
        RuntimeOptions runtimeOptions = RuntimeOptions.of(options.modsDirectory(), 42L)
                .withDimension(ResourceLocation.parse("modvoxel.base:starter"));

        ResourceLocation airId = DemoSupport.id(DemoSupport.BASE, "air");
        ResourceLocation oakLogId = DemoSupport.id(DemoSupport.WOOD, "oak_log");
        ResourceLocation oakPlanksId = DemoSupport.id(DemoSupport.WOOD, "oak_planks");
        ResourceLocation stoneId = DemoSupport.id(DemoSupport.STONE, "stone");
        ResourceLocation pickaxeId = DemoSupport.id(DemoSupport.EQUIPMENT, "stone_pickaxe");
        ResourceLocation axeId = DemoSupport.id(DemoSupport.EQUIPMENT, "stone_axe");
        BlockPos placePosition = new BlockPos(8, 122, 8);
        BlockPos markerPosition = placePosition.above();

        System.out.println("== ModVoxel bundled-content headless demo ==");
        System.out.printf("mods=%s work=%s%n", options.modsDirectory().toAbsolutePath(), workDirectory);

        BlockPos stonePosition;
        try (GameRuntime runtime = GameRuntime.open(runtimeOptions, List.of(), null)) {
            RegistryAccess registries = runtime.registries();
            Registry<Block> blocks = registries.registry(Registries.BLOCK);
            Registry<Item> items = registries.registry(Registries.ITEM);
            World world = runtime.world();
            Inventory inventory = new Inventory(36);

            Block stone = blocks.getOrThrow(stoneId);
            Block oakPlanks = blocks.getOrThrow(oakPlanksId);
            Item logItem = items.getOrThrow(oakLogId);
            Item planksItem = items.getOrThrow(oakPlanksId);
            Item stickItem = items.getOrThrow(DemoSupport.id(DemoSupport.BASE, "stick"));
            Item cobblestoneItem = items.getOrThrow(DemoSupport.id(DemoSupport.STONE, "cobblestone"));
            Item pickaxeItem = items.getOrThrow(pickaxeId);
            Item axeItem = items.getOrThrow(axeId);

            inventory.insert(ItemStack.of(logItem, 8));
            inventory.insert(ItemStack.of(axeItem, 1));
            int starterPickaxeSlot = 2;
            inventory.setStack(starterPickaxeSlot, ItemStack.of(pickaxeItem, 1));
            inventory.insert(ItemStack.of(cobblestoneItem, 3));
            System.out.printf("loaded: %d mod(s), blocks=%d, items=%d, recipes=%d, dimension=%s%n",
                    runtime.mods().size(), blocks.size(), items.size(), runtime.recipes().size(),
                    world.settings().dimensionId());

            MiningOutcome mining = mineStone(world, runtime, inventory, stone, starterPickaxeSlot);
            stonePosition = mining.position();
            inventory.setStack(starterPickaxeSlot, ItemStack.EMPTY);
            System.out.printf("mining: broke 3 stone blocks, collected %d stone item(s) (first at %s)%n",
                    mining.collected(), stonePosition);

            placeAndMineLog(world, runtime, inventory, logItem, axeItem, placePosition);
            System.out.printf("placement: placed and mined oak_log at %s; log count=%d%n",
                    placePosition, DemoSupport.totalCount(inventory, logItem));

            CraftingResult planksResult = craftFromLog(runtime, inventory, logItem);
            System.out.printf("crafting: %s -> %d %s%n",
                    planksResult.recipeId(), planksResult.result().count(), oakPlanksId);

            CraftingResult sticksResult = craftSticks(runtime, inventory, planksItem);
            System.out.printf("crafting: %s -> %d sticks%n",
                    sticksResult.recipeId(), sticksResult.result().count());

            CraftingResult pickaxeResult = craftPickaxe(runtime, inventory, cobblestoneItem, stickItem);
            System.out.printf("crafting: %s -> stone_pickaxe%n", pickaxeResult.recipeId());

            BlockPos toolMineTarget = DemoSupport.below(stonePosition, 3);
            int toolDamage = usePickaxe(world, runtime, inventory, stone, pickaxeItem, toolMineTarget);
            System.out.printf("tool use: mined stone at %s with stone_pickaxe, damage=%d%n",
                    toolMineTarget, toolDamage);

            int plankSlot = inventory.findSlot(ItemStack.of(planksItem, 1));
            if (!BlockActions.tryPlace(world, runtime.events(), inventory, plankSlot, markerPosition)) {
                throw new IllegalStateException("Could not place roundtrip marker at " + markerPosition);
            }
            if (world.getBlockState(markerPosition).block() != oakPlanks) {
                throw new IllegalStateException("Roundtrip marker was not placed as oak_planks");
            }
            long tick = runtime.tick(5);
            runtime.save(saveFile);
            System.out.printf("save: tick=%d chunks=%d file=%s%n", tick, world.loadedChunkCount(), saveFile);
        }

        verifyRoundtrip(runtimeOptions, saveFile, markerPosition, stonePosition, placePosition,
                airId, stoneId, oakPlanksId);
        System.out.println("== demo complete ==");
    }

    private record MiningOutcome(BlockPos position, int collected) {
    }

    private static MiningOutcome mineStone(
            World world, GameRuntime runtime, Inventory inventory, Block stone, int toolSlot) {
        ChunkColumn originChunk = world.getOrCreateChunk(0, 0);
        int topStoneLocalY = -1;
        for (int localY = originChunk.height() - 1; localY >= 0; localY--) {
            if (originChunk.getBlock(8, localY, 8).block() == stone) {
                topStoneLocalY = localY;
                break;
            }
        }
        if (topStoneLocalY < 3) {
            throw new IllegalStateException("Generated terrain did not contain a stone column at (8, *, 8)");
        }
        BlockPos stonePosition = new BlockPos(8, world.minY() + topStoneLocalY, 8);
        int minedStone = 0;
        for (int offset = 0; offset < 3; offset++) {
            BlockPos target = DemoSupport.below(stonePosition, offset);
            if (world.getBlockState(target).block() != stone) {
                throw new IllegalStateException("Expected stone at " + target);
            }
            BreakResult result = BlockActions.breakBlock(world, runtime.events(), inventory, toolSlot, target);
            if (!result.broken() || result.drops().isEmpty()) {
                throw new IllegalStateException("Mining stone at " + target + " did not produce a drop");
            }
            minedStone += result.drops().stream().mapToInt(ItemStack::count).sum();
        }
        return new MiningOutcome(stonePosition, minedStone);
    }

    private static void placeAndMineLog(
            World world,
            GameRuntime runtime,
            Inventory inventory,
            Item logItem,
            Item axeItem,
            BlockPos placePosition) {
        int logSlot = inventory.findSlot(ItemStack.of(logItem, 1));
        if (!BlockActions.tryPlace(world, runtime.events(), inventory, logSlot, placePosition)) {
            throw new IllegalStateException("Could not place oak_log at " + placePosition);
        }
        int axeSlot = inventory.findSlot(ItemStack.of(axeItem, 1));
        if (axeSlot < 0) {
            throw new IllegalStateException("No stone_axe available to harvest oak_log");
        }
        BreakResult minedLog = BlockActions.breakBlock(world, runtime.events(), inventory, axeSlot, placePosition);
        if (!minedLog.broken() || minedLog.drops().isEmpty()) {
            throw new IllegalStateException("Could not mine the placed oak_log at " + placePosition);
        }
    }

    private static CraftingResult craftFromLog(
            GameRuntime runtime, Inventory inventory, Item logItem) {
        CraftingGrid grid = new CraftingGrid(3, 3);
        DemoSupport.placeFromInventory(inventory, grid, 0, 0, logItem, 1);
        CraftingResult result = runtime.recipes().craft(grid)
                .orElseThrow(() -> new IllegalStateException("No recipe matched a single oak_log"));
        DemoSupport.expectRecipe(result, DemoSupport.id(DemoSupport.WOOD, "oak_planks"));
        DemoSupport.insertAll(inventory, result.result());
        return result;
    }

    private static CraftingResult craftSticks(GameRuntime runtime, Inventory inventory, Item planksItem) {
        CraftingGrid grid = new CraftingGrid(3, 3);
        DemoSupport.placeFromInventory(inventory, grid, 0, 0, planksItem, 1);
        DemoSupport.placeFromInventory(inventory, grid, 1, 0, planksItem, 1);
        CraftingResult result = runtime.recipes().craft(grid)
                .orElseThrow(() -> new IllegalStateException("No recipe matched two vertical planks"));
        DemoSupport.expectRecipe(result, DemoSupport.id(DemoSupport.BASE, "stick_from_planks"));
        DemoSupport.insertAll(inventory, result.result());
        return result;
    }

    private static CraftingResult craftPickaxe(
            GameRuntime runtime,
            Inventory inventory,
            Item cobblestoneItem,
            Item stickItem) {
        int materialCount = DemoSupport.totalCount(inventory, cobblestoneItem);
        if (materialCount < 3) {
            throw new IllegalStateException(
                    "Expected 3 cobblestone for the pickaxe recipe, found " + materialCount);
        }
        CraftingGrid grid = new CraftingGrid(3, 3);
        DemoSupport.placeFromInventory(inventory, grid, 0, 0, cobblestoneItem, 1);
        DemoSupport.placeFromInventory(inventory, grid, 0, 1, cobblestoneItem, 1);
        DemoSupport.placeFromInventory(inventory, grid, 0, 2, cobblestoneItem, 1);
        DemoSupport.placeFromInventory(inventory, grid, 1, 1, stickItem, 1);
        DemoSupport.placeFromInventory(inventory, grid, 2, 1, stickItem, 1);
        CraftingResult result = runtime.recipes().craft(grid)
                .orElseThrow(() -> new IllegalStateException("No recipe matched the stone pickaxe layout"));
        DemoSupport.expectRecipe(result, DemoSupport.id(DemoSupport.EQUIPMENT, "stone_pickaxe"));
        DemoSupport.insertAll(inventory, result.result());
        return result;
    }

    private static int usePickaxe(
            World world,
            GameRuntime runtime,
            Inventory inventory,
            Block stone,
            Item pickaxeItem,
            BlockPos target) {
        int pickaxeSlot = inventory.findSlot(ItemStack.of(pickaxeItem, 1));
        if (world.getBlockState(target).block() != stone) {
            throw new IllegalStateException("Expected stone at " + target);
        }
        BreakResult result = BlockActions.breakBlock(world, runtime.events(), inventory, pickaxeSlot, target);
        if (!result.broken()) {
            throw new IllegalStateException("Pickaxe mining failed at " + target);
        }
        return inventory.getStack(pickaxeSlot).damage();
    }

    private static void verifyRoundtrip(
            RuntimeOptions runtimeOptions,
            Path saveFile,
            BlockPos markerPosition,
            BlockPos stonePosition,
            BlockPos placePosition,
            ResourceLocation airId,
            ResourceLocation stoneId,
            ResourceLocation oakPlanksId) {
        try (GameRuntime reloaded = GameRuntime.load(runtimeOptions, saveFile, List.of(), null)) {
            World world = reloaded.world();
            if (!world.isChunkLoaded(0, 0)) {
                throw new IllegalStateException("Saved chunk (0, 0) was not restored");
            }
            Registry<Block> blocks = reloaded.registries().registry(Registries.BLOCK);
            Block air = blocks.getOrThrow(airId);
            Block stone = blocks.getOrThrow(stoneId);
            Block oakPlanks = blocks.getOrThrow(oakPlanksId);
            DemoSupport.requireBlock(world, markerPosition, oakPlanks);
            DemoSupport.requireBlock(world, placePosition, air);
            DemoSupport.requireBlock(world, stonePosition, air);
            DemoSupport.requireBlock(world, DemoSupport.below(stonePosition, 1), air);
            DemoSupport.requireBlock(world, DemoSupport.below(stonePosition, 2), air);
            System.out.printf("save roundtrip: OK (chunks=%d, marker at %s is %s, mined stone at %s is %s)%n",
                    world.loadedChunkCount(), markerPosition, oakPlanksId, stonePosition, airId);
        }
    }
}
