package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 当通过 {@link World#scheduleBlockTick} 安排的方块刻到期并且该位置的方块仍然是预期的方块时触发。不可取消。
 */
public final class BlockScheduledTickEvent extends Event {

    private final World world;
    private final BlockPos position;
    private final BlockState state;
    private final long currentTick;

    public BlockScheduledTickEvent(World world, BlockPos position, BlockState state, long currentTick) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.position = Objects.requireNonNull(position, "position");
        this.state = Objects.requireNonNull(state, "state");
        this.currentTick = currentTick;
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

    public long currentTick() {
        return currentTick;
    }
}
