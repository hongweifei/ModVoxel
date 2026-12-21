package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在加载的区块内确定性随机方块刻触发。当至少有一个监听器被订阅时，每个世界刻对每个非空区块部分采样一个合格的单元格。仅调度方块声明 {@code BlockSettings.randomTickable(true)}
 * 的状态，并且跳过没有合格单元格的部分。不可取消。
 *
 * <p><strong>重用：</strong>世界随机-刻调度每个刻重用一个事件实例以避免每个单元分配。监听器必须同步消耗事件，并且返回后不得保留事件引用。{@link #position()} 返回不可变的 {@link BlockPos}快照（按需分配）；{@link #x()}、{@link #y()}
 * 和 {@link #z()} 公开坐标而不分配。</p>
 */
public final class BlockRandomTickEvent extends Event {

    private World world;
    private int x;
    private int y;
    private int z;
    private BlockState state;
    private long currentTick;
    private BlockPos position;

    public BlockRandomTickEvent(World world, BlockPos position, BlockState state, long currentTick) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        BlockPos configured = Objects.requireNonNull(position, "position");
        this.x = configured.x();
        this.y = configured.y();
        this.z = configured.z();
        this.position = configured;
        this.state = Objects.requireNonNull(state, "state");
        this.currentTick = currentTick;
    }

    /** 创建一个未配置的可重用事件；发布前请致电 {@link #reset}。 */
    public BlockRandomTickEvent(World world) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
    }

    /**
     * 重新配置此实例以进行另一个同步调度。之前的位置快照被清空；保留 {@link #position()} 的监听器保留其不可变副本，但不得保留此事件对象本身。
     */
    public BlockRandomTickEvent reset(int x, int y, int z, BlockState state, long currentTick) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.state = Objects.requireNonNull(state, "state");
        this.currentTick = currentTick;
        this.position = null;
        return this;
    }

    public World world() {
        return world;
    }

    /** 本次调度的不可变位置快照；每次重置后第一次调用时分配。 */
    public BlockPos position() {
        BlockPos snapshot = position;
        if (snapshot == null) {
            snapshot = new BlockPos(x, y, z);
            position = snapshot;
        }
        return snapshot;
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

    public long currentTick() {
        return currentTick;
    }
}
