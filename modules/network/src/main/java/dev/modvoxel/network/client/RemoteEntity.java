package dev.modvoxel.network.client;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;

import java.util.Objects;

/**
 * 同步世界实体的不可变客户端快照。
 */
public record RemoteEntity(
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

    public static final int FLAG_ON_GROUND = 1;
    public static final int FLAG_DEAD = 2;
    public static final int FLAG_ITEM = 4;

    public RemoteEntity {
        if (entityId < 0) {
            throw new IllegalArgumentException("entityId must not be negative");
        }
        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(itemStack, "itemStack");
    }

    public boolean isItemEntity() {
        return (flags & FLAG_ITEM) != 0;
    }

    public boolean isDead() {
        return (flags & FLAG_DEAD) != 0;
    }

    public int itemCount() {
        return itemStack.isEmpty() ? 0 : itemStack.count();
    }
}
