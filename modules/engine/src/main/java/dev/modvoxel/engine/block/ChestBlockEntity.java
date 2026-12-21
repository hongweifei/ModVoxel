package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.inventory.Inventory;

/**
 * 通用 27-槽位胸部方块实体具有确定性比较器式丰满度输出。
 */
public class ChestBlockEntity extends BlockEntity {

    public static final int SLOTS = 27;

    public ChestBlockEntity(BlockEntityType type, BlockPos position) {
        super(type, position);
        if (type.settings().inventorySlots() != SLOTS) {
            throw new IllegalArgumentException(
                    "ChestBlockEntity requires a block entity type with exactly " + SLOTS
                            + " inventory slots, got " + type.settings().inventorySlots());
        }
    }

    @Override
    public int persistenceKind() {
        return 1;
    }

    /** 使用每个堆栈的最大堆栈大小的分数来计算 {@code [0, 1]} 中的加权填充度。 */
    public double fullness() {
        Inventory inventory = inventoryOrThrow();
        double occupied = 0.0;
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (!stack.isEmpty()) {
                occupied += stack.count() / (double) stack.maxStackSize();
            }
        }
        return occupied / SLOTS;
    }

    public boolean isEmpty() {
        return inventoryOrThrow().isEmpty();
    }

    /**
     * {@code [0, 15]} 中的比较器信号强度：空箱子时为零，否则 {@code 1 + floor(14 * fullness)} 被钳位到 {@code [1, 15]}。
     */
    public int comparatorOutput() {
        double fullness = fullness();
        if (fullness <= 0.0) {
            return 0;
        }
        int signal = 1 + (int) Math.floor(fullness * 14.0);
        return Math.max(1, Math.min(15, signal));
    }
}
