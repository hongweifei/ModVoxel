package dev.modvoxel.engine;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.action.BlockBreakEvent;
import dev.modvoxel.engine.action.BlockPlaceEvent;
import dev.modvoxel.engine.action.BreakResult;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockActionsTest {

    private static int totalCount(Inventory inventory, dev.modvoxel.api.content.Item item) {
        int total = 0;
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (!stack.isEmpty() && stack.item() == item) {
                total += stack.count();
            }
        }
        return total;
    }

    @Test
    void placementBreakingCancelationAndToolRulesStayStrict() {
        placementConsumesItemHonorsReplaceabilityAndCanBeCanceled();
        breakingProducesLootConsumesBlockAndCanBeCanceled();
        requiredToolControlsLootWithoutPreventingBlockRemoval();
    }

    void placementConsumesItemHonorsReplaceabilityAndCanBeCanceled() {
        TestContent content = TestContent.create();
        World world = content.newWorld(3L);
        Inventory inventory = new Inventory(3);
        inventory.setStack(0, ItemStack.of(content.stoneItem, 2));
        inventory.setStack(1, ItemStack.of(content.stickItem, 1));
        BlockPos position = new BlockPos(4, 10, 4);

        assertFalse(BlockActions.tryPlace(world, content.events, inventory, 1, position),
                "unplaceable items must be rejected");
        assertEquals(content.air.defaultState(), world.getBlockState(position));
        assertEquals(1, inventory.getStack(1).count());

        Subscription cancelPlacement = content.events.subscribe(BlockPlaceEvent.class, event -> {
            assertEquals(position, event.position());
            assertEquals(content.air.defaultState(), event.previousState());
            assertEquals(content.stone.defaultState(), event.newState());
            event.cancel();
        });
        assertFalse(BlockActions.tryPlace(world, content.events, inventory, 0, position));
        assertEquals(content.air.defaultState(), world.getBlockState(position));
        assertEquals(2, inventory.getStack(0).count());
        cancelPlacement.unsubscribe();

        assertTrue(BlockActions.tryPlace(world, content.events, inventory, 0, position));
        assertEquals(content.stone.defaultState(), world.getBlockState(position));
        assertEquals(1, inventory.getStack(0).count());

        assertFalse(BlockActions.tryPlace(world, content.events, inventory, 0, position),
                "non-replaceable occupied cells must reject placement");
        assertEquals(1, inventory.getStack(0).count());
    }

    void breakingProducesLootConsumesBlockAndCanBeCanceled() {
        TestContent content = TestContent.create();
        World world = content.newWorld(4L);
        Inventory inventory = new Inventory(3);
        inventory.setStack(0, ItemStack.of(content.stoneItem, 1));
        BlockPos position = new BlockPos(4, 10, 4);
        assertTrue(BlockActions.tryPlace(world, content.events, inventory, 0, position));
        assertEquals(0, totalCount(inventory, content.stoneItem));

        Subscription cancelBreak = content.events.subscribe(BlockBreakEvent.class, event -> event.cancel());
        BreakResult canceled = BlockActions.breakBlock(world, content.events, inventory, -1, position);
        assertFalse(canceled.broken());
        assertEquals(content.stone.defaultState(), world.getBlockState(position));
        assertTrue(canceled.drops().isEmpty());
        cancelBreak.unsubscribe();

        BreakResult broken = BlockActions.breakBlock(world, content.events, inventory, -1, position);
        assertTrue(broken.broken());
        assertEquals(content.stone.defaultState(), broken.previousState());
        assertEquals(1, broken.drops().size());
        assertEquals(1, broken.drops().get(0).count());
        assertSame(content.stoneItem, broken.drops().get(0).item());
        assertTrue(broken.overflow().isEmpty());
        assertEquals(content.air.defaultState(), world.getBlockState(position));
        assertEquals(1, totalCount(inventory, content.stoneItem));

        BreakResult airBreak = BlockActions.breakBlock(world, content.events, inventory, -1, position);
        assertFalse(airBreak.broken());
        assertTrue(airBreak.drops().isEmpty());
    }

    void requiredToolControlsLootWithoutPreventingBlockRemoval() {
        TestContent content = TestContent.create();
        World world = content.newWorld(6L);
        Inventory inventory = new Inventory(4);
        BlockPos position = new BlockPos(5, 10, 4);
        world.setBlockState(position, content.ore.defaultState());

        BreakResult bareHanded = BlockActions.breakBlock(world, content.events, inventory, -1, position);
        assertTrue(bareHanded.broken());
        assertTrue(bareHanded.drops().isEmpty(), "ore requires a pickaxe for drops");
        assertEquals(content.air.defaultState(), world.getBlockState(position));
        assertEquals(0, totalCount(inventory, content.oreItem));

        world.setBlockState(position, content.ore.defaultState());
        inventory.setStack(2, ItemStack.of(content.pickaxeItem, 1));
        BreakResult withPickaxe = BlockActions.breakBlock(world, content.events, inventory, 2, position);

        assertTrue(withPickaxe.broken());
        assertEquals(1, withPickaxe.drops().size());
        assertSame(content.oreItem, withPickaxe.drops().get(0).item());
        assertEquals(1, totalCount(inventory, content.oreItem));
        assertEquals(1, inventory.getStack(2).damage(), "tool should gain one damage point");
        assertSame(content.pickaxeItem, inventory.getStack(2).item());
    }
}
