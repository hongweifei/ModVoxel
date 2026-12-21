package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.inventory.Inventory;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 刻-线程拥有的共享开放-容器状态用于一个方块实体位置。
 */
final class ContainerHandle {

    final long id;
    final BlockPos position;
    final BlockEntity blockEntity;
    final ResourceLocation blockEntityType;
    final Inventory inventory;
    long revision;
    final Set<ClientSession> viewers = new LinkedHashSet<>();

    ContainerHandle(
            long id,
            BlockPos position,
            BlockEntity blockEntity,
            ResourceLocation blockEntityType,
            Inventory inventory) {
        this.id = id;
        this.position = position;
        this.blockEntity = blockEntity;
        this.blockEntityType = blockEntityType;
        this.inventory = inventory;
    }
}
