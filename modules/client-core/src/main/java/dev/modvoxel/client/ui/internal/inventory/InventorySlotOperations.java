package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.client.ui.EquipmentHolder;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.InventoryScreen.ClickButton;
import dev.modvoxel.client.ui.InventoryScreen.SlotKind;
import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.CraftingResult;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.inventory.Inventory;

import java.util.Objects;
import java.util.Optional;

/** 库存的点击、分割、快速移动、收集、拖动和装备槽位语义。 */
public final class InventorySlotOperations {

    private final Inventory inventory;
    private final RecipeManager recipes;
    private final EquipmentHolder equipment;
    private final CraftingGrid craftingGrid;
    private final InventoryCursorState cursor;

    public InventorySlotOperations(Inventory inventory, RecipeManager recipes, EquipmentHolder equipment,
            CraftingGrid craftingGrid, InventoryCursorState cursor) {
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.recipes = Objects.requireNonNull(recipes, "recipes");
        this.equipment = equipment;
        this.craftingGrid = Objects.requireNonNull(craftingGrid, "craftingGrid");
        this.cursor = Objects.requireNonNull(cursor, "cursor");
    }

    public boolean click(SlotTarget target, ClickButton button, boolean shift) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(button, "button");
        return switch (target.kind()) {
            case OUTPUT -> clickOutput(shift);
            case EQUIPMENT -> clickEquipment(target.index(), button, shift);
            case INVENTORY, CRAFTING -> clickItemSlot(target, button, shift);
        };
    }

    public boolean collectMatching(SlotTarget target) {
        Objects.requireNonNull(target, "target");
        if (cursor.stack.isEmpty()) {
            ItemStack slot = slotStack(target);
            if (slot.isEmpty()) {
                return false;
            }
            if (!click(target, ClickButton.LEFT, false)) {
                return false;
            }
        }
        int max = cursor.stack.maxStackSize();
        for (int index = 0; index < InventoryScreen.INVENTORY_SIZE && cursor.stack.count() < max; index++) {
            ItemStack candidate = inventory.getStack(index);
            if (candidate.isEmpty() || !candidate.canStackWith(cursor.stack)) {
                continue;
            }
            int moved = Math.min(max - cursor.stack.count(), candidate.count());
            if (moved <= 0) {
                continue;
            }
            cursor.stack = cursor.stack.grow(moved);
            inventory.setStack(index, candidate.shrink(moved));
        }
        return true;
    }

    public ItemStack returnCursorToInventory() {
        if (cursor.stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        cursor.stack = inventory.insert(cursor.stack);
        return cursor.stack;
    }

    private ItemStack craftingPreview() {
        Optional<CraftingResult> result = recipes.find(craftingGrid);
        return result.map(CraftingResult::result).orElse(ItemStack.EMPTY);
    }

    private boolean clickOutput(boolean shift) {
        if (shift) {
            boolean changed = false;
            for (int guard = 0; guard < 64; guard++) {
                Optional<ItemStack> preview = craftingPreviewOptional();
                if (preview.isEmpty()) {
                    break;
                }
                ItemStack result = preview.get();
                if (!canInsertIntoInventory(result)) {
                    break;
                }
                Optional<CraftingResult> crafted = recipes.craft(craftingGrid);
                if (crafted.isEmpty()) {
                    break;
                }
                inventory.insert(crafted.get().result());
                cursor.craftedCount++;
                changed = true;
            }
            return changed;
        }
        Optional<ItemStack> preview = craftingPreviewOptional();
        if (preview.isEmpty()) {
            return false;
        }
        ItemStack result = preview.get();
        if (!canAcceptIntoCursor(result)) {
            return false;
        }
        Optional<CraftingResult> crafted = recipes.craft(craftingGrid);
        if (crafted.isEmpty()) {
            return false;
        }
        cursor.stack = mergeStacks(cursor.stack, crafted.get().result());
        cursor.craftedCount++;
        return true;
    }

    private Optional<ItemStack> craftingPreviewOptional() {
        return recipes.find(craftingGrid).map(CraftingResult::result);
    }

    private boolean clickItemSlot(SlotTarget target, ClickButton button, boolean shift) {
        if (shift) {
            return shiftMove(target);
        }
        ItemStack slot = slotStack(target);
        if (button == ClickButton.LEFT) {
            if (cursor.stack.isEmpty()) {
                if (slot.isEmpty()) {
                    return false;
                }
                cursor.stack = slot;
                writeSlot(target, ItemStack.EMPTY);
                return true;
            }
            if (slot.isEmpty()) {
                writeSlot(target, cursor.stack);
                cursor.stack = ItemStack.EMPTY;
                return true;
            }
            if (slot.canStackWith(cursor.stack)) {
                int capacity = slot.maxStackSize() - slot.count();
                if (capacity > 0) {
                    int moved = Math.min(capacity, cursor.stack.count());
                    writeSlot(target, slot.grow(moved));
                    cursor.stack = cursor.stack.shrink(moved);
                    return true;
                }
            }
            writeSlot(target, cursor.stack);
            cursor.stack = slot;
            return true;
        }
        if (cursor.stack.isEmpty()) {
            if (slot.isEmpty()) {
                return false;
            }
            int take = (slot.count() + 1) / 2;
            cursor.stack = slot.withCount(take);
            writeSlot(target, slot.shrink(take));
            return true;
        }
        if (slot.isEmpty() || slot.canStackWith(cursor.stack) && slot.count() < slot.maxStackSize()) {
            ItemStack one = cursor.stack.withCount(1);
            writeSlot(target, slot.isEmpty() ? one : slot.grow(1));
            cursor.stack = cursor.stack.shrink(1);
            return true;
        }
        return false;
    }

    private ItemStack slotStack(SlotTarget target) {
        return switch (target.kind()) {
            case INVENTORY -> inventory.getStack(target.index());
            case CRAFTING -> craftingGrid.get(target.index() / InventoryScreen.CRAFTING_SIZE,
                    target.index() % InventoryScreen.CRAFTING_SIZE);
            case OUTPUT -> craftingPreview();
            case EQUIPMENT -> equipment == null
                    ? ItemStack.EMPTY
                    : equipment.get(InventoryScreen.EQUIPMENT_ORDER.get(target.index()));
        };
    }

    private boolean shiftMove(SlotTarget target) {
        if (target.kind() == SlotKind.CRAFTING) {
            ItemStack source = craftingGrid.get(target.index() / InventoryScreen.CRAFTING_SIZE,
                    target.index() % InventoryScreen.CRAFTING_SIZE);
            if (source.isEmpty()) {
                return false;
            }
            ItemStack remainder = insertIntoRange(0, InventoryScreen.INVENTORY_SIZE, source);
            if (remainder.equals(source)) {
                return false;
            }
            writeSlot(target, remainder);
            return true;
        }
        int index = target.index();
        int start = index < InventoryScreen.HOTBAR_SLOTS ? InventoryScreen.HOTBAR_SLOTS : 0;
        int end = index < InventoryScreen.HOTBAR_SLOTS ? InventoryScreen.INVENTORY_SIZE : InventoryScreen.HOTBAR_SLOTS;
        ItemStack source = inventory.getStack(index);
        if (source.isEmpty()) {
            return false;
        }
        ItemStack remainder = insertIntoRange(start, end, source);
        if (remainder.equals(source)) {
            return false;
        }
        inventory.setStack(index, remainder);
        return true;
    }

    private boolean clickEquipment(int equipmentIndex, ClickButton button, boolean shift) {
        if (equipment == null) {
            return false;
        }
        EquipmentSlot slot = InventoryScreen.EQUIPMENT_ORDER.get(equipmentIndex);
        ItemStack current = equipment.get(slot);
        if (shift) {
            if (!cursor.stack.isEmpty() || current.isEmpty()) {
                return false;
            }
            if (!canInsertIntoInventory(current)) {
                return false;
            }
            if (!equipment.set(slot, ItemStack.EMPTY)) {
                return false;
            }
            inventory.insert(current);
            return true;
        }
        if (button == ClickButton.LEFT) {
            if (cursor.stack.isEmpty()) {
                if (current.isEmpty()) {
                    return false;
                }
                cursor.stack = current;
                return equipment.set(slot, ItemStack.EMPTY);
            }
            if (current.isEmpty()) {
                if (!equipment.set(slot, cursor.stack)) {
                    return false;
                }
                cursor.stack = ItemStack.EMPTY;
                return true;
            }
            if (current.canStackWith(cursor.stack) && current.count() < cursor.stack.maxStackSize()) {
                int capacity = Math.min(cursor.stack.maxStackSize(), slot.slotLimit()) - current.count();
                if (capacity > 0) {
                    int moved = Math.min(capacity, cursor.stack.count());
                    if (!equipment.set(slot, current.grow(moved))) {
                        return false;
                    }
                    cursor.stack = cursor.stack.shrink(moved);
                    return true;
                }
            }
            if (!equipment.set(slot, cursor.stack)) {
                return false;
            }
            cursor.stack = current;
            return true;
        }
        if (cursor.stack.isEmpty()) {
            if (current.isEmpty()) {
                return false;
            }
            int take = Math.min(1, current.count());
            cursor.stack = current.withCount(take);
            return equipment.set(slot, current.shrink(take));
        }
        if (current.isEmpty()) {
            if (!equipment.set(slot, cursor.stack.withCount(1))) {
                return false;
            }
            cursor.stack = cursor.stack.shrink(1);
            return true;
        }
        if (current.canStackWith(cursor.stack) && current.count() < slot.slotLimit()) {
            if (!equipment.set(slot, current.grow(1))) {
                return false;
            }
            cursor.stack = cursor.stack.shrink(1);
            return true;
        }
        return false;
    }

    private boolean canAcceptIntoCursor(ItemStack result) {
        if (cursor.stack.isEmpty()) {
            return true;
        }
        return cursor.stack.canStackWith(result)
                && (long) cursor.stack.count() + result.count() <= cursor.stack.maxStackSize();
    }

    public boolean canInsertIntoInventory(ItemStack stack) {
        Inventory copy = new Inventory(inventory.size());
        for (int slot = 0; slot < inventory.size(); slot++) {
            copy.setStack(slot, inventory.getStack(slot));
        }
        return copy.insert(stack).isEmpty();
    }

    private ItemStack insertIntoRange(int startInclusive, int endExclusive, ItemStack stack) {
        ItemStack remainder = stack;
        for (int slot = startInclusive; slot < endExclusive && !remainder.isEmpty(); slot++) {
            ItemStack existing = inventory.getStack(slot);
            if (existing.isEmpty() || !existing.canStackWith(remainder)) {
                continue;
            }
            int capacity = existing.maxStackSize() - existing.count();
            if (capacity <= 0) {
                continue;
            }
            int moved = Math.min(capacity, remainder.count());
            inventory.setStack(slot, existing.grow(moved));
            remainder = remainder.shrink(moved);
        }
        for (int slot = startInclusive; slot < endExclusive && !remainder.isEmpty(); slot++) {
            if (!inventory.getStack(slot).isEmpty()) {
                continue;
            }
            int moved = Math.min(remainder.maxStackSize(), remainder.count());
            inventory.setStack(slot, remainder.withCount(moved));
            remainder = remainder.shrink(moved);
        }
        return remainder;
    }

    private static ItemStack mergeStacks(ItemStack first, ItemStack second) {
        if (first.isEmpty()) {
            return second;
        }
        if (second.isEmpty()) {
            return first;
        }
        return first.grow(second.count());
    }

    private void writeSlot(SlotTarget target, ItemStack stack) {
        switch (target.kind()) {
            case INVENTORY -> inventory.setStack(target.index(), stack);
            case CRAFTING -> craftingGrid.set(target.index() / InventoryScreen.CRAFTING_SIZE,
                    target.index() % InventoryScreen.CRAFTING_SIZE, stack);
            default -> throw new IllegalArgumentException("Slot kind " + target.kind() + " is read-only");
        }
    }
}
