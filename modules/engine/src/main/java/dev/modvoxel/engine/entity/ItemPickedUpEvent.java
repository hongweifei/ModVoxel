package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 物品成功进入拾取者库存后发布的不可取消事件，用于进度触发和客户端反馈。
 */
public final class ItemPickedUpEvent extends Event {

    private final World world;
    private final Entity picker;
    private final ItemStack stack;

    public ItemPickedUpEvent(World world, Entity picker, ItemStack stack) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.picker = Objects.requireNonNull(picker, "picker");
        this.stack = Objects.requireNonNull(stack, "stack");
    }

    public World world() {
        return world;
    }

    public Entity picker() {
        return picker;
    }

    public ItemStack stack() {
        return stack;
    }
}
