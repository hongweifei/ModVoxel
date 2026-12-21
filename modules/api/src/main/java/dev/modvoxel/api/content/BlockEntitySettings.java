package dev.modvoxel.api.content;

/**
 * 方块实体类型的设置。
 *
 * @param ticking 实例是否接收预定的刻
 * @param inventorySlots 方块实体暴露的库存数量槽位，在 {@code [0, 256]}
 */
public record BlockEntitySettings(boolean ticking, int inventorySlots) {

    public BlockEntitySettings {
        ContentValidation.inRange(inventorySlots, 0, 256, "Block entity inventorySlots");
    }
}
