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
    public static final int FLAG_TAMED = 8;
    public static final int FLAG_SADDLED = 16;
    public static final int FLAG_SITTING = 32;
    public static final int FLAG_CHESTED = 64;
    public static final int FLAG_BABY = 128;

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

    public boolean isTamed() {
        return (flags & FLAG_TAMED) != 0;
    }

    public boolean isSaddled() {
        return (flags & FLAG_SADDLED) != 0;
    }

    public boolean isSitting() {
        return (flags & FLAG_SITTING) != 0;
    }

    public boolean isChested() {
        return (flags & FLAG_CHESTED) != 0;
    }

    public boolean isBaby() {
        return (flags & FLAG_BABY) != 0;
    }

    public int itemCount() {
        return itemStack.isEmpty() ? 0 : itemStack.count();
    }
}
