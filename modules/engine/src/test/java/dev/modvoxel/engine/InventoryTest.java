package dev.modvoxel.engine;

import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.engine.inventory.Inventory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryTest {

    @Test
    void inventoryInsertRemoveSplitStackingAndValidationAreDeterministic() {
        insertMergesIntoExistingStacksBeforeUsingEmptySlots();
        splitAndRemoveReturnTakenStacksAndUpdateSlots();
        unstackableToolsOccupySeparateSlots();
        validatesSlotsAndClears();
        componentBearingStacksOnlyMergeWithIdenticalComponents();
    }

    void insertMergesIntoExistingStacksBeforeUsingEmptySlots() {
        TestContent content = TestContent.create();
        Inventory inventory = new Inventory(3);

        assertTrue(inventory.isEmpty());
        assertEquals(ItemStack.EMPTY, inventory.insert(ItemStack.of(content.stoneItem, 60)));
        assertEquals(60, inventory.getStack(0).count());
        assertEquals(ItemStack.EMPTY, inventory.insert(ItemStack.of(content.stoneItem, 10)));
        assertEquals(64, inventory.getStack(0).count());
        assertEquals(6, inventory.getStack(1).count());
        assertTrue(inventory.getStack(2).isEmpty());

        // 只有一个槽位，第二次插入剩下 6。
        Inventory tiny = new Inventory(1);
        assertEquals(ItemStack.EMPTY, tiny.insert(ItemStack.of(content.stoneItem, 64)));
        ItemStack remainder = tiny.insert(ItemStack.of(content.stoneItem, 6));
        assertEquals(64, tiny.getStack(0).count());
        assertEquals(6, remainder.count());
        assertSame(content.stoneItem, remainder.item());

        // 与早期的空槽位相比，合并更喜欢兼容的非空堆栈。
        Inventory merge = new Inventory(2);
        merge.setStack(0, ItemStack.EMPTY);
        merge.setStack(1, ItemStack.of(content.stoneItem, 10));
        assertEquals(ItemStack.EMPTY, merge.insert(ItemStack.of(content.stoneItem, 20)));
        assertEquals(30, merge.getStack(1).count());
        assertTrue(merge.getStack(0).isEmpty());
    }

    void splitAndRemoveReturnTakenStacksAndUpdateSlots() {
        TestContent content = TestContent.create();
        Inventory inventory = new Inventory(2);
        inventory.setStack(0, ItemStack.of(content.stoneItem, 10));

        ItemStack taken = inventory.split(0, 4);
        assertSame(content.stoneItem, taken.item());
        assertEquals(4, taken.count());
        assertEquals(6, inventory.getStack(0).count());

        ItemStack removed = inventory.remove(0, 6);
        assertEquals(6, removed.count());
        assertTrue(inventory.getStack(0).isEmpty());
        assertTrue(inventory.remove(0, 0).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> inventory.remove(0, 1));
        assertThrows(IllegalArgumentException.class, () -> inventory.split(0, 0));
        assertThrows(IllegalArgumentException.class, () -> inventory.remove(0, -1));

        inventory.setStack(1, ItemStack.of(content.stoneItem, 5));
        assertThrows(IllegalArgumentException.class, () -> inventory.split(1, 6));
        assertEquals(5, inventory.getStack(1).count());
    }

    void unstackableToolsOccupySeparateSlots() {
        TestContent content = TestContent.create();
        Inventory inventory = new Inventory(2);

        assertEquals(ItemStack.EMPTY, inventory.insert(ItemStack.of(content.pickaxeItem, 1)));
        assertEquals(ItemStack.EMPTY, inventory.insert(ItemStack.of(content.pickaxeItem, 1)));

        assertEquals(1, inventory.getStack(0).count());
        assertEquals(1, inventory.getStack(1).count());
        assertEquals(0, inventory.findSlot(ItemStack.of(content.pickaxeItem, 1)));
        ItemStack overflow = inventory.insert(ItemStack.of(content.pickaxeItem, 1));
        assertEquals(1, overflow.count());
    }

    void componentBearingStacksOnlyMergeWithIdenticalComponents() {
        TestContent content = TestContent.create();
        Inventory inventory = new Inventory(2);
        ItemStack namedA = ItemStack.of(content.stoneItem, 10)
                .withComponent(DataComponents.CUSTOM_NAME, "Batch A");
        assertEquals(ItemStack.EMPTY, inventory.insert(namedA));
        assertEquals(ItemStack.EMPTY, inventory.insert(
                ItemStack.of(content.stoneItem, 5).withComponent(DataComponents.CUSTOM_NAME, "Batch A")));
        assertEquals(15, inventory.getStack(0).count());
        assertEquals("Batch A", inventory.getStack(0)
                .getComponent(DataComponents.CUSTOM_NAME).orElseThrow());

        ItemStack namedB = ItemStack.of(content.stoneItem, 7)
                .withComponent(DataComponents.CUSTOM_NAME, "Batch B");
        assertEquals(ItemStack.EMPTY, inventory.insert(namedB));
        assertEquals(7, inventory.getStack(1).count());
        assertEquals("Batch B", inventory.getStack(1)
                .getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
        assertEquals(1, inventory.findSlot(ItemStack.of(content.stoneItem, 1)
                .withComponent(DataComponents.CUSTOM_NAME, "Batch B")));
        assertEquals(0, inventory.findSlot(ItemStack.of(content.stoneItem, 1)
                .withComponent(DataComponents.CUSTOM_NAME, "Batch A")));
        assertEquals(-1, inventory.findSlot(ItemStack.of(content.stoneItem, 1)));

        ItemStack split = inventory.split(0, 4);
        assertEquals(4, split.count());
        assertEquals("Batch A", split.getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
        assertEquals(11, inventory.getStack(0).count());
        assertEquals("Batch A", inventory.getStack(0)
                .getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
    }

    void validatesSlotsAndClears() {
        TestContent content = TestContent.create();
        Inventory inventory = new Inventory(2);
        inventory.setStack(0, ItemStack.of(content.dirtItem, 3));
        assertFalse(inventory.isEmpty());
        assertEquals(2, inventory.snapshot().size());

        inventory.clear();
        assertTrue(inventory.isEmpty());
        assertTrue(inventory.getStack(0).isEmpty());
        assertThrows(IndexOutOfBoundsException.class, () -> inventory.getStack(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> inventory.getStack(2));
        assertThrows(IndexOutOfBoundsException.class, () -> inventory.setStack(2, ItemStack.EMPTY));
        assertThrows(NullPointerException.class, () -> inventory.setStack(0, null));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(0));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(Inventory.MAX_SIZE + 1));
    }
}
