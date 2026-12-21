package dev.modvoxel.engine.action;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在易碎的方块被移除之前触发。监听器可能会取消休息。
 *
 * <p>{@link #tool()} 是所选工具槽位中保存的堆栈，或者当未提供工具槽位时为 {@link ItemStack#EMPTY}。</p>
 */
public final class BlockBreakEvent extends Event {

    private final World world;
    private final BlockPos position;
    private final BlockState brokenState;
    private final ItemStack tool;

    public BlockBreakEvent(World world, BlockPos position, BlockState brokenState, ItemStack tool) {
        super(true);
        this.world = Objects.requireNonNull(world, "world");
        this.position = Objects.requireNonNull(position, "position");
        this.brokenState = Objects.requireNonNull(brokenState, "brokenState");
        this.tool = Objects.requireNonNull(tool, "tool");
    }

    public World world() {
        return world;
    }

    public BlockPos position() {
        return position;
    }

    public BlockState brokenState() {
        return brokenState;
    }

    public ItemStack tool() {
        return tool;
    }
}
