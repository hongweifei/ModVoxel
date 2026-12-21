package dev.modvoxel.engine;

import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.block.StationInteractions;
import dev.modvoxel.engine.crafting.CookingResult;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.crafting.StonecuttingResult;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StationTest {

    @Test
    void recipeIndexChestTransfersAndComparatorBehaviourStayDeterministic() {
        recipeIndexMatchesCookingMethodsAndStonecuttingDeterministically();
        chestBlockEntityComparatorAndStationTransfers();
    }

    @Test
    void furnaceTimingPausesOutputLimitsAndPersistenceStayCorrect() {
        furnacePausesPreservingProgressWhenFuelRunsOutAndResumes();
        furnaceCooksWithFuelStopsOnFullOutputResumesAndPersists();
    }

    void recipeIndexMatchesCookingMethodsAndStonecuttingDeterministically() {
        GameplayFixture fixture = new GameplayFixture();
        RecipeManager recipes = new RecipeManager(fixture.registries);
        assertEquals(5, recipes.size());
        assertEquals(4, recipes.cookingRecipeCount());
        assertEquals(1, recipes.stonecuttingRecipeCount());

        ItemStack raw = ItemStack.of(fixture.rawItem, 1);
        CookingResult smelting = recipes.findCooking(raw).orElseThrow();
        assertEquals(GameplayFixture.id("smelt_raw"), smelting.recipeId());
        assertEquals(5, smelting.cookTicks());
        assertEquals(CookingMethod.SMELTING, smelting.method());
        assertSame(fixture.cookedItem, smelting.result().item());

        CookingResult blasting = recipes.findCooking(raw, CookingMethod.BLASTING).orElseThrow();
        assertEquals(GameplayFixture.id("blast_raw"), blasting.recipeId());
        assertEquals(2, blasting.cookTicks());
        CookingResult smoking = recipes.findCooking(raw, CookingMethod.SMOKING).orElseThrow();
        assertEquals(GameplayFixture.id("smoke_raw"), smoking.recipeId());
        assertEquals(1, smoking.cookTicks());
        assertEquals(List.of(GameplayFixture.id("blast_raw"), GameplayFixture.id("smelt_raw"),
                        GameplayFixture.id("smoke_raw")),
                recipes.findCookingAll(raw).stream().map(CookingResult::recipeId).toList());
        assertTrue(recipes.findCooking(ItemStack.of(fixture.stoneItem, 1), CookingMethod.SMELTING).isEmpty());
        assertTrue(recipes.findCooking(ItemStack.EMPTY).isEmpty());

        ItemStack stone = ItemStack.of(fixture.stoneItem, 4);
        List<StonecuttingResult> cuts = recipes.findStonecutting(stone);
        assertEquals(1, cuts.size());
        assertEquals(GameplayFixture.id("cut_stone"), cuts.get(0).recipeId());
        assertSame(fixture.dirtItem, cuts.get(0).result().item());
        assertEquals(2, cuts.get(0).result().count());
        assertTrue(recipes.findStonecutting(stone, GameplayFixture.id("dirt")).isPresent());
        assertTrue(recipes.findStonecutting(stone, GameplayFixture.id("stone")).isEmpty());
        assertTrue(recipes.findStonecutting(ItemStack.of(fixture.rawItem, 1)).isEmpty());
        assertEquals(1, StationInteractions.stonecuttingOptions(recipes, stone).size());
        assertEquals(2, StationInteractions.stonecut(recipes, stone, GameplayFixture.id("dirt"))
                .orElseThrow().count());
        assertTrue(StationInteractions.stonecut(recipes, stone, GameplayFixture.id("stone")).isEmpty());
    }

    void furnacePausesPreservingProgressWhenFuelRunsOutAndResumes() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(23L);
        BlockPos position = new BlockPos(2, 60, 2);
        world.setBlockState(position, fixture.furnace.defaultState());
        FurnaceBlockEntity furnace = assertInstanceOf(
                FurnaceBlockEntity.class, world.createBlockEntity(GameplayFixture.id("furnace"), position));
        Inventory inventory = furnace.inventoryOrThrow();
        inventory.setStack(FurnaceBlockEntity.SLOT_INPUT, ItemStack.of(fixture.rawItem, 1));
        inventory.setStack(FurnaceBlockEntity.SLOT_FUEL, ItemStack.of(fixture.shortFuelItem, 1));
        world.tick(1);
        assertEquals(1, furnace.burnTimeRemaining());
        assertEquals(1, furnace.cookProgress());
        world.tick(2);
        assertEquals(0, furnace.burnTimeRemaining());
        assertEquals(2, furnace.cookProgress());
        world.tick(3);
        assertEquals(0, furnace.burnTimeRemaining());
        assertEquals(2, furnace.cookProgress(), "without fuel progress is kept for resuming");
        assertEquals(0, inventory.getStack(FurnaceBlockEntity.SLOT_OUTPUT).count());
        inventory.setStack(FurnaceBlockEntity.SLOT_FUEL, ItemStack.of(fixture.shortFuelItem, 2));
        for (long tick = 4; tick <= 7; tick++) {
            world.tick(tick);
        }
        assertEquals(1, inventory.getStack(FurnaceBlockEntity.SLOT_OUTPUT).count());
        assertSame(fixture.cookedItem, inventory.getStack(FurnaceBlockEntity.SLOT_OUTPUT).item());
        assertTrue(inventory.getStack(FurnaceBlockEntity.SLOT_INPUT).isEmpty());
    }

    void chestBlockEntityComparatorAndStationTransfers() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(21L);
        BlockPos position = new BlockPos(2, 60, 2);
        Inventory placer = new Inventory(1);
        placer.setStack(0, ItemStack.of(fixture.registries.registry(dev.modvoxel.api.registry.Registries.ITEM)
                .getOrThrow(GameplayFixture.id("chest")), 1));
        assertTrue(BlockActions.tryPlace(world, fixture.events, placer, 0, position));
        BlockEntity blockEntity = world.getBlockEntity(position).orElseThrow();
        ChestBlockEntity chest = assertInstanceOf(ChestBlockEntity.class, blockEntity);
        Inventory chestInventory = chest.inventoryOrThrow();
        assertEquals(27, chestInventory.size());
        assertEquals(0, chest.comparatorOutput());
        assertEquals(0.0, chest.fullness(), 1.0e-9);

        for (int slot = 0; slot < 14; slot++) {
            chestInventory.setStack(slot, ItemStack.of(fixture.stoneItem, 64));
        }
        assertEquals(14.0 / 27.0, chest.fullness(), 1.0e-9);
        assertEquals(8, chest.comparatorOutput());
        for (int slot = 0; slot < 27; slot++) {
            chestInventory.setStack(slot, ItemStack.of(fixture.dirtItem, 64));
        }
        assertEquals(1.0, chest.fullness(), 1.0e-9);
        assertEquals(15, chest.comparatorOutput());
        chestInventory.clear();
        assertEquals(0, chest.comparatorOutput());

        // 通过 BlockActions.useBlock 调度将持有的堆栈存入箱子。
        Inventory player = new Inventory(2);
        player.setStack(0, ItemStack.of(fixture.stoneItem, 5));
        assertTrue(BlockActions.useBlock(world, fixture.events, player, 0, position));
        assertTrue(player.getStack(0).isEmpty());
        assertEquals(5, chestInventory.getStack(0).count());
        assertSame(fixture.stoneItem, chestInventory.getStack(0).item());

        // 空手取出第一个非空宝箱槽位。
        chestInventory.clear();
        chestInventory.setStack(7, ItemStack.of(fixture.dirtItem, 3));
        player.setStack(0, ItemStack.EMPTY);
        assertTrue(BlockActions.useBlock(world, fixture.events, player, 0, position));
        assertEquals(3, player.getStack(0).count());
        assertSame(fixture.dirtItem, player.getStack(0).item());
        assertTrue(chestInventory.getStack(7).isEmpty());
        player.setStack(0, ItemStack.EMPTY);
        assertFalse(BlockActions.useBlock(world, fixture.events, player, 0, position),
                "empty chest and empty hand are not handled");

        // 通用容器插入合并然后填充槽位。
        Inventory target = new Inventory(2);
        target.setStack(0, ItemStack.of(fixture.stoneItem, 60));
        ItemStack remainder = StationInteractions.insertIntoContainer(target, ItemStack.of(fixture.stoneItem, 10));
        assertTrue(remainder.isEmpty());
        assertEquals(64, target.getStack(0).count());
        assertEquals(6, target.getStack(1).count());
    }

    void furnaceCooksWithFuelStopsOnFullOutputResumesAndPersists() {
        GameplayFixture fixture = new GameplayFixture();
        World world = fixture.newWorld(22L);
        BlockPos position = new BlockPos(3, 60, 3);
        Inventory placer = new Inventory(1);
        placer.setStack(0, ItemStack.of(fixture.registries.registry(dev.modvoxel.api.registry.Registries.ITEM)
                .getOrThrow(GameplayFixture.id("furnace")), 1));
        assertTrue(BlockActions.tryPlace(world, fixture.events, placer, 0, position));
        FurnaceBlockEntity furnace = assertInstanceOf(
                FurnaceBlockEntity.class, world.getBlockEntity(position).orElseThrow());
        Inventory inventory = furnace.inventoryOrThrow();
        assertEquals(3, inventory.size());

        // 否配方：不消耗燃料且不产生任何进度。
        inventory.setStack(FurnaceBlockEntity.SLOT_INPUT, ItemStack.of(fixture.dirtItem, 1));
        inventory.setStack(FurnaceBlockEntity.SLOT_FUEL, ItemStack.of(fixture.fuelItem, 1));
        world.tick(1);
        assertEquals(0, furnace.burnTimeRemaining());
        assertEquals(0, furnace.cookProgress());
        assertEquals(1, inventory.getStack(FurnaceBlockEntity.SLOT_FUEL).count());

        // 正常熔炼：5 刻做饭，燃料 100 刻。
        inventory.setStack(FurnaceBlockEntity.SLOT_INPUT, ItemStack.of(fixture.rawItem, 2));
        for (long tick = 2; tick <= 6; tick++) {
            world.tick(tick);
        }
        assertEquals(95, furnace.burnTimeRemaining());
        assertEquals(100, furnace.burnTimeTotal());
        assertEquals(0, furnace.cookProgress());
        assertEquals(1, inventory.getStack(FurnaceBlockEntity.SLOT_INPUT).count());
        assertEquals(1, inventory.getStack(FurnaceBlockEntity.SLOT_OUTPUT).count());
        assertSame(fixture.cookedItem, inventory.getStack(FurnaceBlockEntity.SLOT_OUTPUT).item());
        assertTrue(inventory.getStack(FurnaceBlockEntity.SLOT_FUEL).isEmpty());

        // 坚持煮到一半，然后继续加载世界。
        world.tick(7);
        assertEquals(1, furnace.cookProgress());
        assertEquals(94, furnace.burnTimeRemaining());
        try (EngineWorkspace workspace = EngineWorkspace.create()) {
            Path saveFile = workspace.path("furnace.mvxw");
            BinaryWorldStorage storage = new BinaryWorldStorage();
            storage.save(world, saveFile);
            World loaded = storage.load(saveFile, fixture.registries, fixture.events, fixture.newPipeline());
            FurnaceBlockEntity restored = assertInstanceOf(
                    FurnaceBlockEntity.class, loaded.getBlockEntity(position).orElseThrow());
            assertEquals(94, restored.burnTimeRemaining());
            assertEquals(100, restored.burnTimeTotal());
            assertEquals(1, restored.cookProgress());
            assertEquals(1, restored.inventoryOrThrow().getStack(FurnaceBlockEntity.SLOT_INPUT).count());
            long tick = loaded.currentTick();
            for (int step = 0; step < 4; step++) {
                loaded.tick(++tick);
            }
            assertEquals(2, restored.inventoryOrThrow().getStack(FurnaceBlockEntity.SLOT_OUTPUT).count());
            assertTrue(restored.inventoryOrThrow().getStack(FurnaceBlockEntity.SLOT_INPUT).isEmpty());
        }

        // 满输出停止烹饪并防止加油；清除输出恢复。
        BlockPos fullPosition = new BlockPos(5, 60, 5);
        Inventory placer2 = new Inventory(1);
        placer2.setStack(0, ItemStack.of(fixture.registries.registry(dev.modvoxel.api.registry.Registries.ITEM)
                .getOrThrow(GameplayFixture.id("furnace")), 1));
        assertTrue(BlockActions.tryPlace(world, fixture.events, placer2, 0, fullPosition));
        FurnaceBlockEntity blocked = assertInstanceOf(
                FurnaceBlockEntity.class, world.getBlockEntity(fullPosition).orElseThrow());
        Inventory blockedInv = blocked.inventoryOrThrow();
        blockedInv.setStack(FurnaceBlockEntity.SLOT_INPUT, ItemStack.of(fixture.rawItem, 2));
        blockedInv.setStack(FurnaceBlockEntity.SLOT_FUEL, ItemStack.of(fixture.fuelItem, 1));
        blockedInv.setStack(FurnaceBlockEntity.SLOT_OUTPUT, ItemStack.of(fixture.cookedItem, 64));
        world.tick(8);
        assertEquals(0, blocked.burnTimeRemaining());
        assertEquals(0, blocked.cookProgress());
        assertEquals(1, blockedInv.getStack(FurnaceBlockEntity.SLOT_FUEL).count());
        blockedInv.setStack(FurnaceBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
        world.tick(9);
        assertEquals(99, blocked.burnTimeRemaining());
        assertEquals(1, blocked.cookProgress());
        assertTrue(blockedInv.getStack(FurnaceBlockEntity.SLOT_FUEL).isEmpty());

        // 站点交互在玩家手中和熔炉之间移动燃料、输入和输出。
        Inventory player = new Inventory(2);
        FurnaceBlockEntity interactive = assertInstanceOf(
                FurnaceBlockEntity.class, world.getBlockEntity(fullPosition).orElseThrow());
        Inventory interactiveInv = interactive.inventoryOrThrow();
        interactiveInv.clear();
        player.setStack(0, ItemStack.of(fixture.fuelItem, 2));
        assertTrue(BlockActions.useBlock(world, fixture.events, player, 0, fullPosition));
        assertEquals(2, interactiveInv.getStack(FurnaceBlockEntity.SLOT_FUEL).count());
        assertTrue(player.getStack(0).isEmpty());
        player.setStack(0, ItemStack.of(fixture.rawItem, 2));
        assertTrue(BlockActions.useBlock(world, fixture.events, player, 0, fullPosition));
        assertEquals(2, interactiveInv.getStack(FurnaceBlockEntity.SLOT_INPUT).count());
        assertTrue(player.getStack(0).isEmpty());
        interactiveInv.setStack(FurnaceBlockEntity.SLOT_OUTPUT, ItemStack.of(fixture.cookedItem, 2));
        player.setStack(0, ItemStack.EMPTY);
        assertTrue(BlockActions.useBlock(world, fixture.events, player, 0, fullPosition));
        assertEquals(2, player.getStack(0).count());
        assertSame(fixture.cookedItem, player.getStack(0).item());
        assertTrue(interactiveInv.getStack(FurnaceBlockEntity.SLOT_OUTPUT).isEmpty());
    }
}
