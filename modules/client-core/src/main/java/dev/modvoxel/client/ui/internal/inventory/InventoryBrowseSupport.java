package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.InventoryScreen.SlotTarget;
import dev.modvoxel.client.ui.InventoryScreenView;
import dev.modvoxel.client.ui.UiStrings;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** 纯存储-槽位搜索、方块/物品过滤和确定性排序规则。 */
public final class InventoryBrowseSupport {

    private InventoryBrowseSupport() {
    }

    public static List<SlotTarget> filteredStorage(InventoryScreen model, UiStrings strings, String rawSearch,
            InventoryScreenView.FilterMode filterMode, InventoryScreenView.SortMode sortMode) {
        String query = rawSearch == null ? "" : rawSearch.trim().toLowerCase(Locale.ROOT);
        List<SlotTarget> targets = new ArrayList<>();
        for (int index = InventoryScreen.HOTBAR_SLOTS; index < InventoryScreen.INVENTORY_SIZE; index++) {
            SlotTarget target = SlotTarget.inventory(index);
            ItemStack stack = model.inventory().getStack(index);
            boolean isBlock = !stack.isEmpty() && stack.item().settings().placeableBlock().isPresent();
            if (filterMode == InventoryScreenView.FilterMode.BLOCKS && !isBlock) {
                continue;
            }
            if (filterMode == InventoryScreenView.FilterMode.ITEMS && (stack.isEmpty() || isBlock)) {
                continue;
            }
            if (!query.isEmpty()) {
                if (stack.isEmpty()) {
                    continue;
                }
                String name = InventoryItemSupport.itemName(model, stack.item(), strings).toLowerCase(Locale.ROOT);
                String id = model.itemId(stack.item()).toString().toLowerCase(Locale.ROOT);
                if (!name.contains(query) && !id.contains(query)) {
                    continue;
                }
            }
            targets.add(target);
        }
        switch (sortMode) {
            case NAME -> targets.sort(Comparator
                    .comparing((SlotTarget target) -> model.slotStack(target).isEmpty())
                    .thenComparing(target -> model.slotStack(target).isEmpty() ? ""
                            : InventoryItemSupport.itemName(model, model.slotStack(target).item(), strings),
                            String.CASE_INSENSITIVE_ORDER));
            case COUNT -> targets.sort(Comparator
                    .comparingInt((SlotTarget target) -> model.slotStack(target).count()).reversed()
                    .thenComparing(target -> target.index()));
            default -> {
                // 槽位顺序已经是确定的。
            }
        }
        return targets;
    }
}
