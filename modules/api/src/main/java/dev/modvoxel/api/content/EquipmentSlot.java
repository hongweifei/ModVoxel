package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.TagKey;

import java.util.Locale;
import java.util.Objects;

/**
 * 设备槽位被实体暴露。装甲槽位接受一个物品，其 {@link ItemSettings#equipmentSlot()} 与槽位匹配（或其物品标记有槽位的标签）。手槽位接受任何物品堆叠，直至槽位限制。
 */
public enum EquipmentSlot {
    HEAD(true, 1),
    CHEST(true, 1),
    LEGS(true, 1),
    FEET(true, 1),
    MAIN_HAND(false, 64),
    OFF_HAND(false, 64);

    /** 用于生成设备槽位标签的命名空间。 */
    public static final String TAG_NAMESPACE = "modvoxel";

    private final boolean armorSlot;
    private final int slotLimit;
    private final TagKey<Item> tag;

    EquipmentSlot(boolean armorSlot, int slotLimit) {
        this.armorSlot = armorSlot;
        this.slotLimit = slotLimit;
        this.tag = TagKey.of(Registries.ITEM, ResourceLocation.of(
                TAG_NAMESPACE, "equipment/" + name().toLowerCase(Locale.ROOT)));
    }

    public boolean isArmorSlot() {
        return armorSlot;
    }

    /** 一台设备允许的最大数量物品槽位。 */
    public int slotLimit() {
        return slotLimit;
    }

    /** 除了明确声明槽位的物品之外，该槽位还接受物品标记。 */
    public TagKey<Item> tag() {
        return tag;
    }

    public static EquipmentSlot parse(String name) {
        Objects.requireNonNull(name, "name");
        return valueOf(name.toUpperCase(Locale.ROOT));
    }
}
