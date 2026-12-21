package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 当方块的六个直接邻居之一更改状态时触发。
 *
 * <p>{@link #position()} 是通知的方块，{@link #neighborPosition()} 是改变的邻居。仅通知已加载的区块内的邻居；不会生成区块来传递更新。不可取消。</p>
 */
public final class BlockNeighborUpdateEvent extends Event {

    private final World world;
    private final BlockPos position;
    private final BlockState state;
    private final BlockPos neighborPosition;
    private final BlockState neighborState;

    public BlockNeighborUpdateEvent(
            World world,
            BlockPos position,
            BlockState state,
            BlockPos neighborPosition,
            BlockState neighborState) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.position = Objects.requireNonNull(position, "position");
        this.state = Objects.requireNonNull(state, "state");
        this.neighborPosition = Objects.requireNonNull(neighborPosition, "neighborPosition");
        this.neighborState = Objects.requireNonNull(neighborState, "neighborState");
    }

    public World world() {
        return world;
    }

    public BlockPos position() {
        return position;
    }

    public BlockState state() {
        return state;
    }

    public BlockPos neighborPosition() {
        return neighborPosition;
    }

    /** 发生变化的邻居的新状态。 */
    public BlockState neighborState() {
        return neighborState;
    }
}
