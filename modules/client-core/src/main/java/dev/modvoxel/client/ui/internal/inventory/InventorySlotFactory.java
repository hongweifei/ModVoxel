package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiStrings;

/** 为目标和大小创建绑定库存/容器槽位控件。 */
@FunctionalInterface
public interface InventorySlotFactory {
    UiNode slotWidget(UiStrings strings, SlotTarget target, float size, String placeholder);
}
