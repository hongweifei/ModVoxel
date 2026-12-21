package dev.modvoxel.engine.entity;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 当选择器尝试收集 {@link ItemEntity} 时触发。可取消；取消会跳过本次接送尝试的物品实体。
 */
public final class ItemPickupEvent extends Event {

    private final World world;
    private final ItemEntity itemEntity;
    private final Entity picker;

    public ItemPickupEvent(World world, ItemEntity itemEntity, Entity picker) {
        super(true);
        this.world = Objects.requireNonNull(world, "world");
        this.itemEntity = Objects.requireNonNull(itemEntity, "itemEntity");
        this.picker = Objects.requireNonNull(picker, "picker");
    }

    public World world() {
        return world;
    }

    public ItemEntity itemEntity() {
        return itemEntity;
    }

    public Entity picker() {
        return picker;
    }
}
