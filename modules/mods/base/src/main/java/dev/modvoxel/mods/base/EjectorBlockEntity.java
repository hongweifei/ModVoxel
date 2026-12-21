package dev.modvoxel.mods.base;

import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.block.BlockEntity;

/** 发射器/投掷器的 9 槽位持久化容器方块实体。 */
final class EjectorBlockEntity extends BlockEntity {

    static final int SLOTS = 9;

    EjectorBlockEntity(BlockEntityType type, BlockPos position) {
        super(type, position);
        if (type.settings().inventorySlots() != SLOTS) {
            throw new IllegalArgumentException(
                    "EjectorBlockEntity requires a block entity type with exactly " + SLOTS
                            + " inventory slots, got " + type.settings().inventorySlots());
        }
    }
}
