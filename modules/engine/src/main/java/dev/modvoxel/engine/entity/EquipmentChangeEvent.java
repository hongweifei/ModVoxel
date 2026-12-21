package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在实体的设备槽位通过 {@code Equipment} 服务更改之前触发。可取消；取消会使槽位保持不变。
 */
public final class EquipmentChangeEvent extends Event {

    private final World world;
    private final Entity entity;
    private final EquipmentSlot slot;
    private final ItemStack previousStack;
    private final ItemStack newStack;

    public EquipmentChangeEvent(
            World world,
            Entity entity,
            EquipmentSlot slot,
            ItemStack previousStack,
            ItemStack newStack) {
        super(true);
        this.world = Objects.requireNonNull(world, "world");
        this.entity = Objects.requireNonNull(entity, "entity");
        this.slot = Objects.requireNonNull(slot, "slot");
        this.previousStack = Objects.requireNonNull(previousStack, "previousStack");
        this.newStack = Objects.requireNonNull(newStack, "newStack");
    }

    public World world() {
        return world;
    }

    public Entity entity() {
        return entity;
    }

    public EquipmentSlot slot() {
        return slot;
    }

    public ItemStack previousStack() {
        return previousStack;
    }

    public ItemStack newStack() {
        return newStack;
    }
}
