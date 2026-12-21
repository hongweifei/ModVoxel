package dev.modvoxel.engine.inventory;

import dev.modvoxel.api.content.ItemStack;

/**
 * 最小索引物品容器。
 */
public interface Container {

    int size();

    /** 返回槽位中的堆栈；空槽位保持 {@link ItemStack#EMPTY}。 */
    ItemStack getStack(int slot);

    /** 替换槽位的堆栈。不得接受 null；使用 {@link ItemStack#EMPTY} 清除。 */
    void setStack(int slot, ItemStack stack);
}
