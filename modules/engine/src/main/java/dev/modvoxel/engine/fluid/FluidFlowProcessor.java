package dev.modvoxel.engine.fluid;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.engine.world.World;

/**
 * 一个注册的流体方块的纯流体流规则评估器。
 *
 * <p>不持有每世界状态：{@link FluidSimulation} 拥有调度、重复数据删除和统计数据，而此类执行单个到期单元的确定性扩展/消耗规则。所有读/写仅使用加载的区块。</p>
 */
final class FluidFlowProcessor {

    private static final Direction[] HORIZONTAL = {
            Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    private final Block fluidBlock;
    private final FluidSettings settings;
    private final BlockProperty<Integer> levelProperty;
    private final BlockProperty<Boolean> fallingProperty;
    private final int sourceLevel;
    private final int minLevel;
    private final int minSpreadLevel;

    FluidFlowProcessor(
            Block fluidBlock,
            FluidSettings settings,
            BlockProperty<Integer> levelProperty,
            BlockProperty<Boolean> fallingProperty,
            int sourceLevel,
            int minLevel,
            int minSpreadLevel) {
        this.fluidBlock = fluidBlock;
        this.settings = settings;
        this.levelProperty = levelProperty;
        this.fallingProperty = fallingProperty;
        this.sourceLevel = sourceLevel;
        this.minLevel = minLevel;
        this.minSpreadLevel = minSpreadLevel;
    }

    void process(World world, int x, int y, int z, BlockState state) {
        int level = level(state);
        boolean falling = falling(state);
        if (level == sourceLevel && !falling) {
            processSource(world, x, y, z);
            return;
        }
        if (falling) {
            BlockState above = world.getLoadedBlockStateOrNull(x, y + 1, z);
            if (above == null || above.block() != fluidBlock) {
                drain(world, x, y, z);
                return;
            }
            BlockState normalized = withState(state, sourceLevel, true);
            if (!normalized.equals(state)) {
                setState(world, x, y, z, normalized);
            }
            int belowY = y - 1;
            BlockState below = world.getLoadedBlockStateOrNull(x, belowY, z);
            if (below == null) {
                return;
            }
            if (isFlowTarget(below)) {
                setFluid(world, x, belowY, z, sourceLevel, true);
            } else if (below.block().settings().solid()) {
                spreadHorizontal(world, x, y, z, sourceLevel - 1);
            }
            return;
        }
        BlockState above = world.getLoadedBlockStateOrNull(x, y + 1, z);
        if (above != null && above.block() == fluidBlock) {
            BlockState fallingState = withState(state, sourceLevel, true);
            setState(world, x, y, z, fallingState);
            return;
        }
        if (settings.infiniteSource() && canFormInfiniteSource(world, x, y, z)) {
            BlockState sourceState = withState(state, sourceLevel, false);
            if (!sourceState.equals(state)) {
                setState(world, x, y, z, sourceState);
            }
            processSource(world, x, y, z);
            return;
        }
        int maxNeighbor = 0;
        for (Direction direction : HORIZONTAL) {
            BlockState neighbor = world.getLoadedBlockStateOrNull(
                    x + direction.stepX(), y, z + direction.stepZ());
            if (neighbor != null && neighbor.block() == fluidBlock) {
                int effective = effectiveLevel(neighbor);
                if (effective > maxNeighbor) {
                    maxNeighbor = effective;
                }
            }
        }
        if (maxNeighbor < 2) {
            drain(world, x, y, z);
            return;
        }
        int desiredLevel = Math.max(minLevel, maxNeighbor - 1);
        if (desiredLevel < minSpreadLevel) {
            drain(world, x, y, z);
            return;
        }
        BlockState desiredState = withState(state, desiredLevel, false);
        if (!desiredState.equals(state)) {
            setState(world, x, y, z, desiredState);
        }
        int belowY = y - 1;
        BlockState below = world.getLoadedBlockStateOrNull(x, belowY, z);
        if (below != null && isFlowTarget(below)) {
            setFluid(world, x, belowY, z, sourceLevel, true);
        }
        if (desiredLevel > minSpreadLevel) {
            spreadHorizontal(world, x, y, z, desiredLevel - 1);
        }
    }

    private void processSource(World world, int x, int y, int z) {
        spreadDown(world, x, y, z);
        spreadHorizontal(world, x, y, z, sourceLevel - 1);
    }

    private boolean canFormInfiniteSource(World world, int x, int y, int z) {
        int sourceNeighbors = 0;
        for (Direction direction : HORIZONTAL) {
            BlockState neighbor = world.getLoadedBlockStateOrNull(
                    x + direction.stepX(), y, z + direction.stepZ());
            if (neighbor != null && neighbor.block() == fluidBlock && isSource(neighbor)) {
                sourceNeighbors++;
            }
        }
        if (sourceNeighbors < 2) {
            return false;
        }
        BlockState below = world.getLoadedBlockStateOrNull(x, y - 1, z);
        return below != null && (below.block().settings().solid()
                || (below.block() == fluidBlock && isSource(below)));
    }

    private void spreadDown(World world, int x, int y, int z) {
        int belowY = y - 1;
        BlockState below = world.getLoadedBlockStateOrNull(x, belowY, z);
        if (below == null) {
            return;
        }
        if (isFlowTarget(below)) {
            setFluid(world, x, belowY, z, sourceLevel, true);
        }
    }

    private void spreadHorizontal(World world, int x, int y, int z, int targetLevel) {
        if (targetLevel < minSpreadLevel) {
            return;
        }
        for (Direction direction : HORIZONTAL) {
            int neighborX = x + direction.stepX();
            int neighborZ = z + direction.stepZ();
            BlockState neighbor = world.getLoadedBlockStateOrNull(neighborX, y, neighborZ);
            if (neighbor == null) {
                continue;
            }
            if (isFlowTarget(neighbor)) {
                setFluid(world, neighborX, y, neighborZ, targetLevel, false);
            }
        }
    }

    private void drain(World world, int x, int y, int z) {
        world.setBlockState(x, y, z, world.emptyState());
    }

    private void setState(World world, int x, int y, int z, BlockState newState) {
        if (!newState.equals(world.getLoadedBlockStateOrNull(x, y, z))) {
            world.setBlockState(x, y, z, newState);
        }
    }

    private void setFluid(World world, int x, int y, int z, int level, boolean falling) {
        BlockState existing = world.getLoadedBlockStateOrNull(x, y, z);
        if (existing == null) {
            return;
        }
        BlockState base = existing.block() == fluidBlock ? existing : fluidBlock.defaultState();
        BlockState newState = base.with(levelProperty, level).with(fallingProperty, falling);
        if (!newState.equals(existing)) {
            world.setBlockState(x, y, z, newState);
        }
    }

    private BlockState withState(BlockState base, int level, boolean falling) {
        if (level(base) == level && falling(base) == falling) {
            return base;
        }
        return base.with(levelProperty, level).with(fallingProperty, falling);
    }

    boolean isFlowTarget(BlockState state) {
        return state.block().settings().replaceable() && !state.block().settings().liquid();
    }

    private boolean isSource(BlockState state) {
        return state.block() == fluidBlock && !falling(state) && level(state) == sourceLevel;
    }

    private int effectiveLevel(BlockState state) {
        if (falling(state)) {
            return sourceLevel;
        }
        return level(state);
    }

    private int level(BlockState state) {
        return state.get(levelProperty);
    }

    private boolean falling(BlockState state) {
        return state.get(fallingProperty);
    }
}
