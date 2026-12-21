package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponentMap;
import dev.modvoxel.api.content.DataComponents;

import java.util.Objects;

/**
 * 注册表无关的库存槽位快照。
 *
 * <p>空槽位具有 {@code null} 物品 id、计数 0 和空组件映射；非空槽位携带物品 id、正计数和
 * 规范化的数据组件映射。耐久损伤等所有可变物品状态都位于组件中，线路只在非空槽位后写入
 * 组件二进制负载。</p>
 */
public record WireSlot(ResourceLocation item, int count, DataComponentMap components) {

    public static final WireSlot EMPTY = new WireSlot(null, 0, DataComponentMap.empty());

    public WireSlot {
        Objects.requireNonNull(components, "components");
        if (item == null) {
            if (count != 0 || !components.isEmpty()) {
                throw new IllegalArgumentException("An empty slot must have count 0 and no components");
            }
            components = DataComponentMap.empty();
        } else if (count < 1) {
            throw new IllegalArgumentException("Slot count must be positive: " + count);
        }
    }

    /** 以旧式伤害参数构造槽位，将正伤害规范化为 DAMAGE 组件。 */
    public WireSlot(ResourceLocation item, int count, int damage) {
        this(item, count, componentsForDamage(damage));
    }

    public boolean isEmpty() {
        return item == null;
    }

    public int damage() {
        return components.get(DataComponents.DAMAGE).orElse(0);
    }

    public static WireSlot of(ResourceLocation item, int count, DataComponentMap components) {
        return new WireSlot(Objects.requireNonNull(item, "item"), count, components);
    }

    public static WireSlot of(ResourceLocation item, int count, int damage) {
        return new WireSlot(Objects.requireNonNull(item, "item"), count, componentsForDamage(damage));
    }

    private static DataComponentMap componentsForDamage(int damage) {
        if (damage < 0) {
            throw new IllegalArgumentException("Slot damage must not be negative: " + damage);
        }
        if (damage == 0) {
            return DataComponentMap.empty();
        }
        return DataComponentMap.builder().put(DataComponents.DAMAGE, damage).build();
    }
}
