package dev.modvoxel.engine.redstone;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 红石元件回调使用的世界受限访问器。方法将查询委托给所属 {@link RedstoneEngine}，并绑定到单个世界。
 */
public final class RedstoneContext {

    private final RedstoneEngine engine;
    private final World world;

    RedstoneContext(RedstoneEngine engine, World world) {
        this.engine = Objects.requireNonNull(engine, "engine");
        this.world = Objects.requireNonNull(world, "world");
    }

    public RedstoneEngine engine() {
        return engine;
    }

    public World world() {
        return world;
    }

    public long currentTick() {
        return world.currentTick();
    }

    public int weakPower(BlockPos position, Direction side) {
        return engine.weakPower(world, position, side);
    }

    public int strongPower(BlockPos position, Direction side) {
        return engine.strongPower(world, position, side);
    }

    public int directSignal(BlockPos position, Direction side) {
        return engine.directSignal(world, position, side);
    }

    /** 位置接收到的最大输入功率（六个方向的弱充能、强充能与直接信号）。 */
    public int inputPower(BlockPos position) {
        return engine.inputPower(world, position);
    }

    /** 位置接收到的输入功率，忽略来自 {@code excluded} 位置的信号。 */
    public int inputPowerExcluding(BlockPos position, BlockPos excluded) {
        return engine.inputPowerExcluding(world, position, excluded);
    }

    /** 读取 {@code position.offset(side)} 处方块向该位置输出的信号。{@code side} 指向源邻居。 */
    public int inputPowerFrom(BlockPos position, Direction side) {
        return engine.inputPowerFrom(world, position, side);
    }

    public BlockState loadedState(BlockPos position) {
        return world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
    }

    /** 安排未来刻对指定方块的引擎更新；同一位置与方块类型只保留最新安排。 */
    public void scheduleUpdate(BlockPos position, Block expectedBlock, long delayTicks) {
        engine.scheduleUpdate(world, position, expectedBlock, delayTicks);
    }

    public void cancelScheduledUpdate(BlockPos position, Block expectedBlock) {
        engine.cancelScheduledUpdate(world, position, expectedBlock);
    }

    public boolean hasScheduledUpdate(BlockPos position, Block expectedBlock) {
        return engine.hasScheduledUpdate(world, position, expectedBlock);
    }

    /** 通知所有直接邻居及导电方块周围的元件重新求值（用于无状态变化的外部激励，例如标靶命中）。 */
    public void notifyNeighbors(BlockPos position) {
        engine.notifyNeighbors(world, position);
    }
}
