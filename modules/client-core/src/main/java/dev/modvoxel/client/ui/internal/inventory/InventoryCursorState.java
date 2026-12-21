package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.api.content.ItemStack;

/** {@code InventoryScreen} 模型会话拥有的可变光标/制作计数器。 */
public final class InventoryCursorState {
    public ItemStack stack = ItemStack.EMPTY;
    public int craftedCount;
}
