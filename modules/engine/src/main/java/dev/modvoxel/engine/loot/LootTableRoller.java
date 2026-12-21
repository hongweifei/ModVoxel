package dev.modvoxel.engine.loot;

import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.math.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 针对已注册的物品集的 {@link LootTable}s 的确定性滚动评估器。
 */
public final class LootTableRoller {

    private LootTableRoller() {
    }

    /**
     * 滚动表的每个池并返回结果堆栈，拆分为每个物品的最大堆栈大小。缺少物品 id 失败，并使用 {@link IllegalStateException} 命名该 id。
     */
    public static List<ItemStack> roll(LootTable table, RegistryAccess registries, RandomSource random) {
        Objects.requireNonNull(table, "table");
        Objects.requireNonNull(registries, "registries");
        Objects.requireNonNull(random, "random");
        Registry<Item> items = registries.registry(Registries.ITEM);
        List<ItemStack> drops = null;
        ItemStack first = null;
        for (LootTable.LootPool pool : table.pools()) {
            int rolls = pool.minRolls()
                    + random.nextInt(pool.maxRolls() - pool.minRolls() + 1);
            for (int roll = 0; roll < rolls; roll++) {
                LootTable.LootEntry entry = chooseEntry(pool.entries(), random);
                Item item;
                try {
                    item = items.getOrThrow(entry.item());
                } catch (java.util.NoSuchElementException missing) {
                    throw new IllegalStateException(
                            "Loot table references unregistered item '" + entry.item() + "'", missing);
                }
                int count = entry.minCount()
                        + random.nextInt(entry.maxCount() - entry.minCount() + 1);
                while (count > 0) {
                    int stackCount = Math.min(count, item.maxStackSize());
                    ItemStack stack = ItemStack.of(item, stackCount);
                    if (drops != null) {
                        drops.add(stack);
                    } else if (first == null) {
                        first = stack;
                    } else {
                        drops = new ArrayList<>(4);
                        drops.add(first);
                        drops.add(stack);
                    }
                    count -= stackCount;
                }
            }
        }
        if (drops != null) {
            return List.copyOf(drops);
        }
        return first == null ? List.of() : List.of(first);
    }

    private static LootTable.LootEntry chooseEntry(List<LootTable.LootEntry> entries, RandomSource random) {
        if (entries.size() == 1) {
            return entries.get(0);
        }
        long totalWeight = 0L;
        for (LootTable.LootEntry entry : entries) {
            totalWeight += entry.weight();
        }
        long target = (long) (random.nextDouble() * totalWeight);
        if (target >= totalWeight) {
            target = totalWeight - 1;
        }
        long cumulative = 0L;
        for (LootTable.LootEntry entry : entries) {
            cumulative += entry.weight();
            if (target < cumulative) {
                return entry;
            }
        }
        return entries.get(entries.size() - 1);
    }
}
