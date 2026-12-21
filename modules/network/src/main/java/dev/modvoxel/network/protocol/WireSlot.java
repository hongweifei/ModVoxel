package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 注册表-独立库存槽位快照。空的槽位有 {@code null} 物品 id，计数为 0，伤害为 0。
 */
public record WireSlot(ResourceLocation item, int count, int damage) {

    public static final WireSlot EMPTY = new WireSlot(null, 0, 0);

    public WireSlot {
        if (item == null) {
            if (count != 0 || damage != 0) {
                throw new IllegalArgumentException("An empty slot must have count 0 and damage 0");
            }
        } else {
            if (count < 1) {
                throw new IllegalArgumentException("Slot count must be positive: " + count);
            }
            if (damage < 0) {
                throw new IllegalArgumentException("Slot damage must not be negative: " + damage);
            }
        }
    }

    public boolean isEmpty() {
        return item == null;
    }

    public static WireSlot of(ResourceLocation item, int count, int damage) {
        return new WireSlot(Objects.requireNonNull(item, "item"), count, damage);
    }
}
