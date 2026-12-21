package dev.modvoxel.network.client;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;

import java.util.List;
import java.util.Objects;

/**
 * 当前对本地玩家开放的容器的不可变快照。{@code slots} 仅持有容器库存槽位（玩家库存保留在 {@code ClientState.inventory}）；{@code cursor} 是服务端持有的权威游标堆栈。
 */
public record OpenContainer(
        long containerId,
        BlockPos position,
        ResourceLocation blockEntityType,
        long revision,
        List<ItemStack> slots,
        ItemStack cursor) {

    public OpenContainer {
        if (containerId <= 0) {
            throw new IllegalArgumentException("containerId must be positive");
        }
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(blockEntityType, "blockEntityType");
        if (revision < 0) {
            throw new IllegalArgumentException("revision must not be negative");
        }
        Objects.requireNonNull(slots, "slots");
        Objects.requireNonNull(cursor, "cursor");
        slots = List.copyOf(slots);
    }
}
