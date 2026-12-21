package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;

/**
 * 最后一个实体快照发送到一个客户端，用于抑制未更改的更新。
 */
record SentEntity(
        int entityId,
        ResourceLocation entityType,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        double velocityX,
        double velocityY,
        double velocityZ,
        double health,
        double maxHealth,
        int flags,
        ItemStack itemStack) {

    int itemCount() {
        return itemStack.isEmpty() ? 0 : itemStack.count();
    }
}
