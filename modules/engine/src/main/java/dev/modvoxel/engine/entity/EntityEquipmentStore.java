package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 设备 - 槽位存储和原始槽位验证一个 {@link Entity}。
 *
 * <p>发动机内部和世界螺纹限制。公共装备/取消装备事件语义存在于 {@link Equipment}；本店仅执行槽位限制和申报设备-槽位规则。</p>
 */
final class EntityEquipmentStore {

    private final EnumMap<EquipmentSlot, ItemStack> equipment = new EnumMap<>(EquipmentSlot.class);

    ItemStack equipment(EquipmentSlot slot) {
        Objects.requireNonNull(slot, "slot");
        return equipment.getOrDefault(slot, ItemStack.EMPTY);
    }

    boolean hasEquipment(EquipmentSlot slot) {
        return !equipment(slot).isEmpty();
    }

    void setEquipment(EquipmentSlot slot, ItemStack stack) {
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            equipment.remove(slot);
            return;
        }
        if (stack.count() > slot.slotLimit()) {
            throw new IllegalArgumentException(
                    "Stack count " + stack.count() + " exceeds slot limit " + slot.slotLimit() + " for " + slot);
        }
        Optional<EquipmentSlot> declared = stack.item().settings().equipmentSlot();
        if (declared.isPresent() && declared.get() != slot) {
            throw new IllegalArgumentException(
                    "Item declares equipment slot " + declared.get() + " and cannot be placed in " + slot);
        }
        if (slot.isArmorSlot() && stack.item().settings().isArmor()
                && declared.isPresent() && declared.get() != slot) {
            throw new IllegalArgumentException("Armour item does not match slot " + slot);
        }
        equipment.put(slot, stack);
    }

    Map<EquipmentSlot, ItemStack> snapshot() {
        if (equipment.isEmpty()) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(new EnumMap<>(equipment));
    }
}
