package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 引擎和基本模组热路径用于方块状态更改的可重用基元坐标调度。它镜像 {@link BlockStateChangedEvent}，而不分配每次更改事件或位置对象。
 *
 * <p>监听器必须同步使用事件并且不得保留事件引用：世界在分派期间重置并重用一个实例。模组需要不可变事件快照继续接收 {@link BlockStateChangedEvent}。</p>
 */
public final class BlockStateChangeFastEvent extends Event {

    private World world;
    private int x;
    private int y;
    private int z;
    private BlockState previousState;
    private BlockState newState;

    /** 创建一个未配置的可重用事件；发布前请致电 {@link #reset}。 */
    public BlockStateChangeFastEvent(World world) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
    }

    /** 创建一个具有显式基元坐标的一次性事件。 */
    public BlockStateChangeFastEvent(
            World world,
            int x,
            int y,
            int z,
            BlockState previousState,
            BlockState newState) {
        this(world);
        reset(x, y, z, previousState, newState);
    }

    public BlockStateChangeFastEvent reset(
            int x,
            int y,
            int z,
            BlockState previousState,
            BlockState newState) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.previousState = Objects.requireNonNull(previousState, "previousState");
        this.newState = Objects.requireNonNull(newState, "newState");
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

    public BlockState previousState() {
        return previousState;
    }

    public BlockState newState() {
        return newState;
    }
}
