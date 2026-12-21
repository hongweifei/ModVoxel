package dev.modvoxel.engine.inventory;

import dev.modvoxel.api.content.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * 具有确定性合并、删除和拆分操作的固定大小库存。
 *
 * <p>堆栈是不可变的，因此操作会替换槽位条目。不是线程安全的；旨在由一个玩家或模拟线程拥有。</p>
 */
public final class Inventory implements Container {

    public static final int MAX_SIZE = 1024;

    private final ItemStack[] slots;

    public Inventory(int size) {
        if (size < 1 || size > MAX_SIZE) {
            throw new IllegalArgumentException("Inventory size must be in [1, " + MAX_SIZE + "], got " + size);
        }
        this.slots = new ItemStack[size];
        Arrays.fill(this.slots, ItemStack.EMPTY);
    }

    @Override
    public int size() {
        return slots.length;
    }

    @Override
    public ItemStack getStack(int slot) {
        return slots[requireSlot(slot)];
    }

    @Override
    public void setStack(int slot, ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        slots[requireSlot(slot)] = stack;
    }

    /**
     * 插入尽可能多的 {@code stack}，首先按槽位顺序合并到兼容的现有堆栈中，然后按槽位顺序填充空槽位。
     *
     * @return 剩下的不适合的，或者 {@link ItemStack#EMPTY}
     */
    public ItemStack insert(ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        ItemStack remainder = stack;
        if (remainder.isEmpty()) {
            return ItemStack.EMPTY;
        }
        for (int slot = 0; slot < slots.length && !remainder.isEmpty(); slot++) {
            ItemStack existing = slots[slot];
            if (existing.isEmpty() || !existing.canStackWith(remainder)) {
                continue;
            }
            int capacity = existing.maxStackSize() - existing.count();
            if (capacity <= 0) {
                continue;
            }
            int moved = Math.min(capacity, remainder.count());
            slots[slot] = existing.grow(moved);
            remainder = remainder.shrink(moved);
        }
        for (int slot = 0; slot < slots.length && !remainder.isEmpty(); slot++) {
            if (!slots[slot].isEmpty()) {
                continue;
            }
            int moved = Math.min(remainder.maxStackSize(), remainder.count());
            slots[slot] = remainder.withCount(moved);
            remainder = remainder.shrink(moved);
        }
        return remainder;
    }

    /**
     * 从槽位中删除最多 {@code amount} 物品并将它们作为新堆栈返回。
     *
     * @throws IllegalArgumentException 如果金额为负数，则超过槽位计数，或者是
     * 空槽位为正
     */
    public ItemStack remove(int slot, int amount) {
        int index = requireSlot(slot);
        ItemStack current = slots[index];
        if (amount < 0) {
            throw new IllegalArgumentException("Removal amount must not be negative");
        }
        if (current.isEmpty()) {
            if (amount == 0) {
                return ItemStack.EMPTY;
            }
            throw new IllegalArgumentException("Cannot remove " + amount + " items from empty slot " + slot);
        }
        if (amount > current.count()) {
            throw new IllegalArgumentException(
                    "Cannot remove " + amount + " items from stack of " + current.count() + " in slot " + slot);
        }
        if (amount == 0) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = current.withCount(amount);
        slots[index] = current.shrink(amount);
        return removed;
    }

    /**
     * 从槽位中分割出正数，相当于 {@link #remove(int, int)} 具有所需的正数。
     */
    public ItemStack split(int slot, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Split amount must be positive, got " + amount);
        }
        return remove(slot, amount);
    }

    /** 返回第一个持有 {@code stack} 的物品和伤害的槽位，或 -1。 */
    public int findSlot(ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            return -1;
        }
        for (int slot = 0; slot < slots.length; slot++) {
            if (slots[slot].matches(stack)) {
                return slot;
            }
        }
        return -1;
    }

    /** 按索引顺序返回所有槽位的不可变快照。 */
    public List<ItemStack> snapshot() {
        return List.copyOf(new ArrayList<>(Arrays.asList(slots)));
    }

    public boolean isEmpty() {
        for (ItemStack stack : slots) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public void clear() {
        Arrays.fill(slots, ItemStack.EMPTY);
    }

    private int requireSlot(int slot) {
        if (slot < 0 || slot >= slots.length) {
            throw new IndexOutOfBoundsException("Inventory slot " + slot + " outside [0, " + slots.length + ")");
        }
        return slot;
    }
}
