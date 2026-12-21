package dev.modvoxel.client.ui;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;

/** 对玩家装备槽位进行最少的访问以进行库存 UI 显示和编辑。 */
public interface EquipmentHolder {

    /** 当前装备在 {@code slot} 或 {@link ItemStack#EMPTY} 的堆栈。 */
    ItemStack get(EquipmentSlot slot);

    /**
     * 验证并存储 {@code stack}（清空槽位）。当物品不被槽位接受时，返回 false 而不发生变异。
     */
    boolean set(EquipmentSlot slot, ItemStack stack);
}
