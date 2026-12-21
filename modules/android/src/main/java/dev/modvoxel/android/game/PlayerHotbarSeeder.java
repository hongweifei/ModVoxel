package dev.modvoxel.android.game;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/** 使用确定的可放置内容为 Android 播放器的热键栏和存储播种。 */
final class PlayerHotbarSeeder {

    private PlayerHotbarSeeder() {
    }

    static void populate(World world, Inventory inventory, int hotbarSize) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(inventory, "inventory");
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        int displayedHotbar = Math.min(hotbarSize, SceneState.HOTBAR_SLOTS);
        int overallCapacity = Math.min(items.size(), inventory.size() + displayedHotbar);
        int placeableCapacity = Math.min(items.size(), displayedHotbar);
        ItemEntry[] overall = new ItemEntry[overallCapacity];
        ItemEntry[] placeables = new ItemEntry[placeableCapacity];
        int overallCount = 0;
        int placeableCount = 0;
        for (Item item : items.values()) {
            ResourceLocation id = items.keyOfOrThrow(item).location();
            boolean placeable = item.settings().placeableBlock().isPresent();
            boolean enterOverall = overallCount < overallCapacity
                    || id.compareTo(overall[overallCount - 1].id()) < 0;
            boolean enterPlaceable = placeable && (placeableCount < placeableCapacity
                    || id.compareTo(placeables[placeableCount - 1].id()) < 0);
            if (!enterOverall && !enterPlaceable) {
                continue;
            }
            ItemEntry entry = new ItemEntry(id, item);
            if (enterOverall) {
                overallCount = insertSorted(overall, overallCount, overallCapacity, entry);
            }
            if (enterPlaceable) {
                placeableCount = insertSorted(placeables, placeableCount, placeableCapacity, entry);
            }
        }
        int hotbarFilled = 0;
        for (int index = 0; index < placeableCount; index++) {
            Item item = placeables[index].item();
            inventory.setStack(index, ItemStack.of(item, Math.min(64, item.maxStackSize())));
            hotbarFilled++;
        }
        // 用剩余的排序内容填充存储，以便库存界面具有真实的物品。
        int storageSlot = 9;
        for (int entryIndex = 0; entryIndex < overallCount && storageSlot < inventory.size();
                entryIndex++) {
            Item item = overall[entryIndex].item();
            boolean alreadyHotbar = false;
            for (int index = 0; index < hotbarFilled; index++) {
                if (inventory.getStack(index).item() == item) {
                    alreadyHotbar = true;
                    break;
                }
            }
            if (alreadyHotbar) {
                continue;
            }
            int count = item.isDamageable() ? 1 : Math.min(64, item.maxStackSize());
            inventory.setStack(storageSlot++, ItemStack.of(item, count));
        }
    }

    private static int insertSorted(ItemEntry[] entries, int count, int capacity, ItemEntry candidate) {
        int position = count;
        while (position > 0 && candidate.id().compareTo(entries[position - 1].id()) < 0) {
            position--;
        }
        if (count < capacity) {
            count++;
        }
        for (int index = count - 1; index > position; index--) {
            entries[index] = entries[index - 1];
        }
        entries[position] = candidate;
        return count;
    }

    private record ItemEntry(ResourceLocation id, Item item) {
    }
}
