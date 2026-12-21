package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在位置发生方块状态变化至 {@code World.setBlockState} 后触发。事件不可取消，并且在直接邻居通知后发布，因此监听器可以更新派生状态，例如栅栏和墙壁连接，而无需与原始突变竞争。
 */
public final class BlockStateChangedEvent extends Event {

    private final World world;
    private final BlockPos position;
    private final BlockState previousState;
    private final BlockState newState;

    public BlockStateChangedEvent(
            World world,
            BlockPos position,
            BlockState previousState,
            BlockState newState) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.position = Objects.requireNonNull(position, "position");
        this.previousState = Objects.requireNonNull(previousState, "previousState");
        this.newState = Objects.requireNonNull(newState, "newState");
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
}
