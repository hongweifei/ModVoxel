package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 引擎使用可重用的基元坐标调度和用于直接邻居更新的基本模组热路径。它镜像 {@link BlockNeighborUpdateEvent}，而不为每个邻居分配 {@link dev.modvoxel.api.math.BlockPos} 或新的事件实例。
 *
 * <p>监听器必须同步使用事件并且不得保留事件引用：世界在分派时重置并重用一个实例。{@link #x()}、{@link #y()}、{@link #z()} 标识通知的方块，而 {@link #neighborX()}、{@link #neighborY()} 和 {@link #neighborZ()} 标识改变的邻居。{@link #neighborState()}
 * 是更改后的邻居的新状态。</p>
 *
 * <p>对于需要不可变事件快照的模组，公共 {@link BlockNeighborUpdateEvent} 调度保持不变。</p>
 */
public final class BlockNeighborUpdateFastEvent extends Event {

    private World world;
    private int x;
    private int y;
    private int z;
    private BlockState state;
    private int neighborX;
    private int neighborY;
    private int neighborZ;
    private BlockState neighborState;

    /** 创建一个未配置的可重用事件；发布前请致电 {@link #reset}。 */
    public BlockNeighborUpdateFastEvent(World world) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
    }

    /** 创建一个具有显式基元坐标的一次性事件。 */
    public BlockNeighborUpdateFastEvent(
            World world,
            int x,
            int y,
            int z,
            BlockState state,
            int neighborX,
            int neighborY,
            int neighborZ,
            BlockState neighborState) {
        this(world);
        reset(x, y, z, state, neighborX, neighborY, neighborZ, neighborState);
    }

    public BlockNeighborUpdateFastEvent reset(
            int x,
            int y,
            int z,
            BlockState state,
            int neighborX,
            int neighborY,
            int neighborZ,
            BlockState neighborState) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.state = Objects.requireNonNull(state, "state");
        this.neighborX = neighborX;
        this.neighborY = neighborY;
        this.neighborZ = neighborZ;
        this.neighborState = Objects.requireNonNull(neighborState, "neighborState");
        return this;
    }

    public World world() {
        return world;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int z() {
        return z;
    }

    public BlockState state() {
        return state;
    }

    public int neighborX() {
        return neighborX;
    }

    public int neighborY() {
        return neighborY;
    }

    public int neighborZ() {
        return neighborZ;
    }

    /** 已更改邻居的新状态。 */
    public BlockState neighborState() {
        return neighborState;
    }
}
