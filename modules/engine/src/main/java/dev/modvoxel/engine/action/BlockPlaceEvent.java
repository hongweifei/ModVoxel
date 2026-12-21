package dev.modvoxel.engine.action;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在方块被可放置的物品替换之前触发。监听器可能会取消安置。
 */
public final class BlockPlaceEvent extends Event {

    private final World world;
    private final BlockPos position;
    private final BlockState previousState;
    private final BlockState newState;
    private final ItemStack heldItem;

    public BlockPlaceEvent(
            World world,
            BlockPos position,
            BlockState previousState,
            BlockState newState,
            ItemStack heldItem) {
        super(true);
        this.world = Objects.requireNonNull(world, "world");
        this.position = Objects.requireNonNull(position, "position");
        this.previousState = Objects.requireNonNull(previousState, "previousState");
        this.newState = Objects.requireNonNull(newState, "newState");
        this.heldItem = Objects.requireNonNull(heldItem, "heldItem");
    }

    public World world() {
        return world;
    }

    public BlockPos position() {
        return position;
    }

    public BlockState previousState() {
        return previousState;
    }

    public BlockState newState() {
        return newState;
    }

    public ItemStack heldItem() {
        return heldItem;
    }
}
