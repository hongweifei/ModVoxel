package dev.modvoxel.engine.entity;

import dev.modvoxel.engine.inventory.Inventory;

/** 由可持久化实体库存支持的实体（船箱、运输矿车、带箱子的坐骑）。 */
public interface EntityInventoryHolder {

    /** 实体库存，或没有可存储容器时为 {@code null}。 */
    Inventory inventory();

    default boolean hasInventory() {
        return inventory() != null;
    }

    default int inventorySize() {
        Inventory inventory = inventory();
        return inventory == null ? 0 : inventory.size();
    }
}
