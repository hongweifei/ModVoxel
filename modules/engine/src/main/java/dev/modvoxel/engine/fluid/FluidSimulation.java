package dev.modvoxel.engine.fluid;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.engine.block.BlockScheduledTickEvent;
import dev.modvoxel.engine.block.BlockStateChangeFastEvent;
import dev.modvoxel.engine.world.World;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 由方块事件和预定的刻驱动的确定性有限传播流体模拟服务。
 *
 * <p>模拟是引擎通用的：流体是任何已注册的方块，具有可配置的整数级别和布尔下降属性，由已注册的 {@link Fluid}/{@link FluidSettings} 描述。流量到达、进度延迟、无限源行为等物理现象均来自于 {@link FluidSettings}；引擎不会硬编码流体
 * id。底座模组将水和熔岩注册为单独的实例。</p>
 *
 * <p>按预定流体刻实施的规则：</p>
 * <ul>
 * <li>源（{@code level == sourceLevel && !falling}）始终是源。它向下扩散到下方的 {@code level=sourceLevel, falling=true} 处的可更换非液体单元中，并水平地扩散到 {@code level=sourceLevel-1} 处的可更换非液体单元中。</li>
 * <li>下落的柱子由其正上方的流体支撑。它继续向下进入下面的可替换单元格，作为下降的源级列。当被固体单元阻挡时，底部下降的单元以 {@code sourceLevel-1} 水平扩展。如果上面没有流体，它就会流向世界的空方块。</li>
 * <li>正上方具有流体的流动像元将成为源级别的下降柱。水平流动单元导出 {@code level = maxNeighborEffectiveLevel - 1}，其中源和下降柱具有有效水平 {@code sourceLevel}。流量仅达到 {@code sourceLevel - flowDistance}；当没有邻居提供高于铺展地板的水平时，牢房就会排水。</li>
 * <li>配置无限源时，具有至少两个水平源邻居且下方具有固体或相同流体源的流动水单元将成为源。</li>
 * <li>固体和不可更换的方块永远不会被更换。所有读/写仅使用加载的区块，因此流体永远不会生成区块。</li>
 * </ul>
 *
 * <p>调度是确定性且有界的：每个刻最多处理 {@link #maxUpdatesPerTick()} 调度的流体更新；超出的到期更新将推迟刻并计入
 * {@link #deferredUpdatesThisTick()}。待处理的位置会进行重复数据删除，因此一个单元一次最多有一个未来更新在排队。状态更改 {@link FluidSettings#tickDelay()}刻之后的时间表更新。</p>
 */
public final class FluidSimulation {

    public static final int DEFAULT_MAX_UPDATES_PER_TICK = 128;
    private static final Direction[] DIRECTIONS = Direction.values();
    private final EventBus events;
    private final Block fluidBlock;
    private final FluidSettings settings;
    private final BlockProperty<Integer> levelProperty;
    private final BlockProperty<Boolean> fallingProperty;
    private final int sourceLevel;
    private final int minLevel;
    private final int maxLevel;
    private final int minSpreadLevel;
    private final int maxUpdatesPerTick;
    private final FluidFlowProcessor flowProcessor;
    private final Map<World, FluidPendingPositions> pendingByWorld = new IdentityHashMap<>();
    private long statsTick = Long.MIN_VALUE;
    private int processedUpdates;
    private int deferredUpdates;

    /**
     * 创建并订阅设置驱动的流体模拟服务。
     *
     * @param events 事件与世界共用巴士
     * @param fluidBlock 流体方块携带配置的属性
     * @param settings 流体设置，包括属性名称、源级别和流量范围
     * @param maxUpdatesPerTick 正向每刻处理预算
     */
    @SuppressWarnings("unchecked")
    public FluidSimulation(
            EventBus events,
            Block fluidBlock,
            FluidSettings settings,
            int maxUpdatesPerTick) {
        this.events = Objects.requireNonNull(events, "events");
        this.fluidBlock = Objects.requireNonNull(fluidBlock, "fluidBlock");
        this.settings = Objects.requireNonNull(settings, "settings");
        if (maxUpdatesPerTick < 1) {
            throw new IllegalArgumentException("maxUpdatesPerTick must be positive, got " + maxUpdatesPerTick);
        }
        String levelPropertyName = settings.levelPropertyName();
        String fallingPropertyName = settings.fallingPropertyName();
        BlockProperty<?> rawLevel = fluidBlock.property(levelPropertyName).orElseThrow(() ->
                new IllegalArgumentException("Fluid block " + fluidBlock + " has no property '" + levelPropertyName + "'"));
        if (!rawLevel.valueType().equals(Integer.class)) {
            throw new IllegalArgumentException("Fluid level property '" + levelPropertyName
                    + "' must be an integer property");
        }
        this.levelProperty = (BlockProperty<Integer>) rawLevel;
        BlockProperty<?> rawFalling = fluidBlock.property(fallingPropertyName).orElseThrow(() ->
                new IllegalArgumentException("Fluid block " + fluidBlock + " has no property '" + fallingPropertyName + "'"));
        if (!rawFalling.valueType().equals(Boolean.class)) {
            throw new IllegalArgumentException("Fluid falling property '" + fallingPropertyName
                    + "' must be a boolean property");
        }
        this.fallingProperty = (BlockProperty<Boolean>) rawFalling;
        if (!fallingProperty.allows(Boolean.FALSE) || !fallingProperty.allows(Boolean.TRUE)) {
            throw new IllegalArgumentException("Fluid falling property '" + fallingPropertyName
                    + "' must allow both false and true");
        }
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (Integer value : levelProperty.values()) {
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        int source = settings.sourceLevel();
        if (!levelProperty.allows(source) || source <= min) {
            throw new IllegalArgumentException("sourceLevel " + source
                    + " must be an allowed level greater than minimum " + min);
        }
        this.sourceLevel = source;
        this.minLevel = min;
        this.maxLevel = max;
        this.minSpreadLevel = Math.max(minLevel, sourceLevel - settings.flowDistance());
        this.maxUpdatesPerTick = maxUpdatesPerTick;
        this.flowProcessor = new FluidFlowProcessor(
                fluidBlock, settings, levelProperty, fallingProperty,
                sourceLevel, minLevel, minSpreadLevel);
        events.subscribe(BlockStateChangeFastEvent.class, this::onStateChanged);
        events.subscribe(BlockScheduledTickEvent.class, this::onScheduledTick);
    }

    /** 从已注册的 {@link Fluid} 注册基于设置的模拟。 */
    public static FluidSimulation register(
            ModContext context, Block fluidBlock, Fluid fluid, int maxUpdatesPerTick) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(fluid, "fluid");
        return new FluidSimulation(context.events(), fluidBlock, fluid.settings(), maxUpdatesPerTick);
    }

    /** 使用 {@link #DEFAULT_MAX_UPDATES_PER_TICK} 注册基于设置的模拟。 */
    public static FluidSimulation register(ModContext context, Block fluidBlock, Fluid fluid) {
        return register(context, fluidBlock, fluid, DEFAULT_MAX_UPDATES_PER_TICK);
    }

    public int maxUpdatesPerTick() {
        return maxUpdatesPerTick;
    }

    public FluidSettings settings() {
        return settings;
    }

    public int tickDelay() {
        return settings.tickDelay();
    }

    /** 最近刻与计划的流体事件处理的流体更新数量。 */
    public int processedUpdatesThisTick() {
        return processedUpdates;
    }

    /** 最近流体刻上推迟到下一个刻的到期流体更新数量。 */
    public int deferredUpdatesThisTick() {
        return deferredUpdates;
    }

    public long lastProcessedTick() {
        return statsTick;
    }

    public int pendingScheduledCount() {
        int count = 0;
        for (FluidPendingPositions pending : pendingByWorld.values()) {
            count += pending.size();
        }
        return count;
    }

    private FluidPendingPositions pendingFor(World world) {
        return pendingByWorld.computeIfAbsent(world, ignored -> new FluidPendingPositions());
    }

    public int sourceLevel() {
        return sourceLevel;
    }

    public int minLevel() {
        return minLevel;
    }

    public int maxLevel() {
        return maxLevel;
    }

    /** 来自源头（含）的水平流可达到的最低水平。 */
    public int minSpreadLevel() {
        return minSpreadLevel;
    }

    private void onStateChanged(BlockStateChangeFastEvent event) {
        World world = event.world();
        int x = event.x();
        int y = event.y();
        int z = event.z();
        BlockState previousState = event.previousState();
        BlockState newState = event.newState();
        FluidPendingPositions pending = pendingFor(world);
        if (newState.block() != fluidBlock) {
            pending.remove(x, y, z);
        }
        if (newState.block() == fluidBlock) {
            scheduleFluid(world, x, y, z, settings.tickDelay());
        }
        boolean ownFluid = previousState.block() == fluidBlock || newState.block() == fluidBlock;
        boolean affectsNeighbors = ownFluid
                || flowProcessor.isFlowTarget(previousState) != flowProcessor.isFlowTarget(newState)
                || previousState.block().settings().solid() != newState.block().settings().solid();
        if (!affectsNeighbors) {
            return;
        }
        for (Direction direction : DIRECTIONS) {
            int neighborX = x + direction.stepX();
            int neighborY = y + direction.stepY();
            int neighborZ = z + direction.stepZ();
            BlockState neighborState = world.getLoadedBlockStateOrNull(neighborX, neighborY, neighborZ);
            if (neighborState != null && neighborState.block() == fluidBlock) {
                scheduleFluid(world, neighborX, neighborY, neighborZ, settings.tickDelay());
            }
        }
    }

    private void scheduleFluid(World world, int x, int y, int z, long delayTicks) {
        if (!world.containsY(y)) {
            return;
        }
        BlockState state = world.getLoadedBlockStateOrNull(x, y, z);
        if (state == null || state.block() != fluidBlock) {
            return;
        }
        long current = world.currentTick();
        long due = Math.addExact(current, delayTicks);
        FluidPendingPositions pending = pendingFor(world);
        long existing = pending.get(x, y, z);
        if (existing != FluidPendingPositions.ABSENT && existing >= current && existing <= due) {
            return;
        }
        pending.put(x, y, z, due);
        world.scheduleBlockTick(new BlockPos(x, y, z), fluidBlock, delayTicks);
    }

    private void onScheduledTick(BlockScheduledTickEvent event) {
        World world = event.world();
        BlockPos position = event.position();
        int x = position.x();
        int y = position.y();
        int z = position.z();
        BlockState state = event.state();
        FluidPendingPositions pending = pendingFor(world);
        if (state.block() != fluidBlock) {
            pending.remove(x, y, z);
            return;
        }
        long tick = event.currentTick();
        if (tick != statsTick) {
            statsTick = tick;
            processedUpdates = 0;
            deferredUpdates = 0;
        }
        long scheduledDue = pending.remove(x, y, z);
        if (scheduledDue != FluidPendingPositions.ABSENT && scheduledDue > tick) {
            pending.put(x, y, z, scheduledDue);
            return;
        }
        if (processedUpdates >= maxUpdatesPerTick) {
            deferredUpdates++;
            pending.put(x, y, z, tick + 1L);
            world.scheduleBlockTick(position, fluidBlock, 1L);
            return;
        }
        processedUpdates++;
        flowProcessor.process(world, x, y, z, state);
    }
}
