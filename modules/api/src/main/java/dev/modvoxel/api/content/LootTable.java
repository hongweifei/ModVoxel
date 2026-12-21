package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 不可变的加权战利品表。滚动桌子会根据其池产生物品堆栈。
 */
public record LootTable(List<LootPool> pools) {

    public LootTable {
        Objects.requireNonNull(pools, "pools");
        List<LootPool> copy = new ArrayList<>(pools.size());
        for (LootPool pool : pools) {
            if (pool == null) {
                throw new IllegalArgumentException("LootTable pools must not contain null");
            }
            copy.add(pool);
        }
        pools = List.copyOf(copy);
    }

    /** 便利桌，配备 1 个池子、1 个卷轴和 1 个保证入场。 */
    public static LootTable single(ResourceLocation item, int count) {
        return new LootTable(List.of(new LootPool(1, 1, List.of(new LootEntry(item, count, count, 1)))));
    }

    /**
     * 1 个独立的辊组。
     *
     * @param minRolls 最小卷数，至少 1
     * @param maxRolls 最大卷数，最多 16 次且至少 minRolls
     * @param entries 加权条目；至少一个
     */
    public record LootPool(int minRolls, int maxRolls, List<LootEntry> entries) {

        public LootPool {
            if (minRolls < 1 || maxRolls < minRolls || maxRolls > 16) {
                throw new IllegalArgumentException("Loot pool rolls must satisfy 1 <= minRolls <= maxRolls <= 16");
            }
            Objects.requireNonNull(entries, "entries");
            if (entries.isEmpty()) {
                throw new IllegalArgumentException("Loot pool must contain at least one entry");
            }
            List<LootEntry> copy = new ArrayList<>(entries.size());
            for (LootEntry entry : entries) {
                if (entry == null) {
                    throw new IllegalArgumentException("Loot pool entries must not contain null");
                }
                copy.add(entry);
            }
            entries = List.copyOf(copy);
        }
    }

    /**
     * 加权战利品条目。
     *
     * @param item 要删除的物品注册表 id
     * @param minCount 最小堆栈计数，以 {@code [1, 99]} 为单位
     * @param maxCount 最大堆栈数，以 {@code [minCount, 99]} 为单位
     * @param weight 选择权重，正值
     */
    public record LootEntry(ResourceLocation item, int minCount, int maxCount, int weight) {

        public LootEntry {
            Objects.requireNonNull(item, "item");
            if (minCount < 1 || maxCount < minCount || maxCount > 99) {
                throw new IllegalArgumentException("Loot entry counts must satisfy 1 <= minCount <= maxCount <= 99");
            }
            if (weight < 1 || weight > 1_000_000) {
                throw new IllegalArgumentException("Loot entry weight must be in [1, 1000000]");
            }
        }
    }
}
