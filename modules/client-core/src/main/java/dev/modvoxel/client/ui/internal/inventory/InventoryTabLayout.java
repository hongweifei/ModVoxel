package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;
import dev.modvoxel.client.ui.UiAlign;
import dev.modvoxel.client.ui.UiColumn;
import dev.modvoxel.client.ui.UiGrid;
import dev.modvoxel.client.ui.UiLabel;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiRow;
import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.ui.UiTone;
import dev.modvoxel.client.ui.UiTextRole;

/** 用于库存和设备选项卡的共享存储/热栏网格组合。 */
public final class InventoryTabLayout {

    private InventoryTabLayout() {
    }

    public static void addStorageSection(UiColumn column, UiStrings strings, UiTheme theme, float slotSize,
            float gap, InventorySlotFactory slots) {
        column.add(new UiLabel(strings.text("inv.storage"), UiTextRole.LABEL).tone(UiTone.MUTED).singleLine());
        column.add(slotGridRow(9, gap, slotSize, strings, InventoryScreen.HOTBAR_SLOTS,
                InventoryScreen.STORAGE_SLOTS, slots));
        column.add(new UiLabel(strings.text("inv.hotbar"), UiTextRole.LABEL).tone(UiTone.MUTED).singleLine());
        column.add(slotGridRow(9, gap, slotSize, strings, 0, InventoryScreen.HOTBAR_SLOTS, slots));
    }

    public static UiGrid inventoryGrid(int columns, float gap, float slotSize, UiStrings strings,
            int fromInclusive, int count, InventorySlotFactory slots) {
        UiGrid grid = new UiGrid(columns, gap);
        for (int offset = 0; offset < count; offset++) {
            grid.add(slots.slotWidget(strings, SlotTarget.inventory(fromInclusive + offset), slotSize, ""));
        }
        return grid;
    }

    private static UiNode slotGridRow(int columns, float gap, float slotSize, UiStrings strings,
            int fromInclusive, int count, InventorySlotFactory slots) {
        UiGrid grid = inventoryGrid(columns, gap, slotSize, strings, fromInclusive, count, slots);
        grid.width(slotSize * columns + gap * (columns - 1));
        UiRow row = new UiRow().mainAlign(UiAlign.START).crossAlign(UiAlign.START);
        row.add(grid);
        return row;
    }
}
