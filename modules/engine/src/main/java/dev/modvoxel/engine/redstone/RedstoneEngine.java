package dev.modvoxel.engine.redstone;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.event.EventPriority;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.block.BlockScheduledTickEvent;
import dev.modvoxel.engine.block.BlockStateChangeFastEvent;
import dev.modvoxel.engine.block.BlockUseEvent;
import dev.modvoxel.engine.entity.EntityStepEvent;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkLoadedEvent;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldTickEvent;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.WeakHashMap;

/**
 * 确定性、有界的红石模拟服务。
 *
 * <p>该服务保持内容无关：模组按注册 id 注册 {@link RedstoneComponent}，也可以安装
 * {@link RedstoneComponentResolver} 为其他模组注册的通用方块提供行为。红石线由引擎内置传播：
 * 功率 {@code 0..15} 沿相邻线每格衰减 1，并接收弱充能、强充能与直接信号。</p>
 *
 * <p>方块状态变化只登记受影响的线和元件；真正的重算在 {@link WorldTickEvent} 末尾按队列顺序执行。
 * 每刻最多处理 {@link #DEFAULT_MAX_UPDATES_PER_TICK} 次更新，多余队列保留到下一世界刻，避免反馈环
 * 导致无限循环。延迟更新按“世界刻、序号”排序；区块加载时扫描调色板中的红石方块，重新激活保存后的
 * 线路与元件。</p>
 */
public final class RedstoneEngine {

    public static final int DEFAULT_MAX_UPDATES_PER_TICK = 4096;
    public static final int MAX_POWER = 15;
    private static final int MAX_SCHEDULED_UPDATES = 65_536;
    private static final Direction[] DIRECTIONS = Direction.values();

    /** 红石线的属性规格。 */
    public record WireSpec(
            Block block,
            BlockProperty<Integer> powerProperty,
            BlockProperty<Boolean> northProperty,
            BlockProperty<Boolean> eastProperty,
            BlockProperty<Boolean> southProperty,
            BlockProperty<Boolean> westProperty) {
        public WireSpec {
            Objects.requireNonNull(block, "block");
            Objects.requireNonNull(powerProperty, "powerProperty");
            Objects.requireNonNull(northProperty, "northProperty");
            Objects.requireNonNull(eastProperty, "eastProperty");
            Objects.requireNonNull(southProperty, "southProperty");
            Objects.requireNonNull(westProperty, "westProperty");
        }
    }

    private record ScheduledKey(BlockPos position, Block expectedBlock) {
    }

    private record ScheduledUpdate(long dueTick, long sequence, BlockPos position, Block expectedBlock) {
    }

    private static final class WorldState {
        final World world;
        final RedstoneContext context;
        final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        final HashSet<BlockPos> queued = new HashSet<>();
        final HashMap<BlockPos, Long> queuedTicks = new HashMap<>();
        final IdentityHashMap<Block, Optional<RedstoneComponent>> components = new IdentityHashMap<>();
        long handlingObservedTick = Long.MIN_VALUE;
        final Map<ScheduledKey, ScheduledUpdate> scheduledByKey = new HashMap<>();
        final PriorityQueue<ScheduledUpdate> scheduledQueue = new PriorityQueue<>(
                (left, right) -> {
                    int due = Long.compare(left.dueTick(), right.dueTick());
                    return due != 0 ? due : Long.compare(left.sequence(), right.sequence());
                });
        long nextSequence;
        int processedThisTick;
        int deferredThisTick;
        long statsTick = Long.MIN_VALUE;
        long lastProcessedTick = Long.MIN_VALUE;
        boolean processing;

        WorldState(RedstoneEngine engine, World world) {
            this.world = world;
            this.context = new RedstoneContext(engine, world);
        }
    }

    private final EventBus events;
    private final int maxUpdatesPerTick;
    private final Map<ResourceLocation, RedstoneComponent> componentsById = new HashMap<>();
    private final IdentityHashMap<Block, WireSpec> wires = new IdentityHashMap<>();
    private final Map<World, WorldState> worlds = new WeakHashMap<>();
    private RedstoneComponentResolver resolver;

    public RedstoneEngine(EventBus events) {
        this(events, DEFAULT_MAX_UPDATES_PER_TICK);
    }

    public RedstoneEngine(EventBus events, int maxUpdatesPerTick) {
        this.events = Objects.requireNonNull(events, "events");
        if (maxUpdatesPerTick < 1) {
            throw new IllegalArgumentException("maxUpdatesPerTick must be positive, got " + maxUpdatesPerTick);
        }
        this.maxUpdatesPerTick = maxUpdatesPerTick;
        events.subscribe(BlockStateChangeFastEvent.class, this::onStateChanged);
        events.subscribe(BlockScheduledTickEvent.class, this::onBlockScheduledTick);
        events.subscribe(ChunkLoadedEvent.class, this::onChunkLoaded);
        events.subscribe(WorldTickEvent.class, this::onWorldTick);
        events.subscribe(BlockUseEvent.class, EventPriority.HIGHEST, this::onBlockUse);
        events.subscribe(EntityStepEvent.class, EventPriority.HIGHEST, this::onEntityStep);
    }

    /** 按注册 id 注册元件行为；重复注册快速失败。 */
    public void registerComponent(ResourceLocation blockId, RedstoneComponent component) {
        Objects.requireNonNull(blockId, "blockId");
        Objects.requireNonNull(component, "component");
        if (componentsById.putIfAbsent(blockId, component) != null) {
            throw new IllegalStateException("Redstone component already registered for block '" + blockId + "'");
        }
    }

    /** 安装用于未直接注册元件的方块的后备解析器。 */
    public void setComponentResolver(RedstoneComponentResolver resolver) {
        this.resolver = resolver;
    }

    /** 注册红石线方块及其四个连接属性和功率属性。 */
    public void registerWire(
            Block wireBlock,
            BlockProperty<Integer> powerProperty,
            BlockProperty<Boolean> northProperty,
            BlockProperty<Boolean> eastProperty,
            BlockProperty<Boolean> southProperty,
            BlockProperty<Boolean> westProperty) {
        Objects.requireNonNull(wireBlock, "wireBlock");
        if (wires.containsKey(wireBlock)) {
            throw new IllegalStateException("A redstone wire is already registered for " + wireBlock);
        }
        requireProperty(wireBlock, powerProperty, Integer.class);
        requireProperty(wireBlock, northProperty, Boolean.class);
        requireProperty(wireBlock, eastProperty, Boolean.class);
        requireProperty(wireBlock, southProperty, Boolean.class);
        requireProperty(wireBlock, westProperty, Boolean.class);
        for (Integer value : powerProperty.values()) {
            if (value < 0 || value > MAX_POWER) {
                throw new IllegalArgumentException(
                        "Redstone wire power property values must be in [0, 15], got " + value);
            }
        }
        wires.put(wireBlock, new WireSpec(wireBlock, powerProperty,
                northProperty, eastProperty, southProperty, westProperty));
    }

    private static void requireProperty(Block block, BlockProperty<?> property, Class<?> type) {
        if (!property.valueType().equals(type)) {
            throw new IllegalArgumentException(
                    "Property '" + property.name() + "' must have type " + type.getSimpleName());
        }
        BlockProperty<?> declared = block.property(property.name()).orElseThrow(() ->
                new IllegalArgumentException(
                        "Block " + block + " has no property '" + property.name() + "'"));
        if (!declared.valueType().equals(type)) {
            throw new IllegalArgumentException(
                    "Block property '" + property.name() + "' has incompatible type");
        }
        if (!declared.equals(property)) {
            throw new IllegalArgumentException(
                    "Property '" + property.name() + "' does not match the property declared on " + block);
        }
    }

    public boolean isWire(BlockState state) {
        return wires.containsKey(state.block());
    }

    public int maxUpdatesPerTick() {
        return maxUpdatesPerTick;
    }

    public int processedUpdatesThisTick(World world) {
        WorldState state = worlds.get(Objects.requireNonNull(world, "world"));
        return state == null ? 0 : state.processedThisTick;
    }

    public int deferredUpdatesThisTick(World world) {
        WorldState state = worlds.get(Objects.requireNonNull(world, "world"));
        return state == null ? 0 : state.deferredThisTick;
    }

    public long lastProcessedTick(World world) {
        WorldState state = worlds.get(Objects.requireNonNull(world, "world"));
        return state == null ? Long.MIN_VALUE : state.lastProcessedTick;
    }

    public int pendingUpdates(World world) {
        WorldState state = worlds.get(Objects.requireNonNull(world, "world"));
        return state == null ? 0 : state.queue.size() + state.scheduledByKey.size();
    }

    // ------------------------------------------------------------------ 功率查询

    /** 位置处方块向 {@code side} 方向输出的弱充能。 */
    public int weakPower(World world, BlockPos position, Direction side) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(side, "side");
        WorldState state = state(world);
        BlockState blockState = world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
        if (blockState == null) {
            return 0;
        }
        WireSpec wire = wires.get(blockState.block());
        if (wire != null) {
            return clampPower(blockState.get(wire.powerProperty()));
        }
        RedstoneComponent component = component(state, blockState.block());
        return component == null ? 0 : clampPower(component.weakPower(state.context,
                position, blockState, side));
    }

    /** 位置处方块向 {@code side} 方向输出的强充能。 */
    public int strongPower(World world, BlockPos position, Direction side) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(side, "side");
        WorldState state = state(world);
        BlockState blockState = world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
        if (blockState == null || wires.containsKey(blockState.block())) {
            return 0;
        }
        RedstoneComponent component = component(state, blockState.block());
        if (component != null) {
            return clampPower(component.strongPower(state.context, position, blockState, side));
        }
        if (!isConductive(blockState)) {
            return 0;
        }
        int best = 0;
        for (Direction direction : DIRECTIONS) {
            if (direction == side) {
                continue;
            }
            BlockPos neighbor = position.offset(direction);
            best = Math.max(best, directSignal(world, neighbor, direction.opposite()));
            if (best >= MAX_POWER) {
                return MAX_POWER;
            }
        }
        return best;
    }

    /** 位置处方块向 {@code side} 方向输出的直接信号。 */
    public int directSignal(World world, BlockPos position, Direction side) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(side, "side");
        WorldState state = state(world);
        BlockState blockState = world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
        if (blockState == null || wires.containsKey(blockState.block())) {
            return 0;
        }
        RedstoneComponent component = component(state, blockState.block());
        if (component == null) {
            return 0;
        }
        return clampPower(component.directSignal(state.context, position, blockState, side));
    }

    /** 位置从六个方向接收到的最大输入功率。 */
    public int inputPower(World world, BlockPos position) {
        return inputPowerExcluding(world, position, null);
    }

    /** 位置接收到的最大输入功率，跳过 {@code excluded} 邻居。 */
    public int inputPowerExcluding(World world, BlockPos position, BlockPos excluded) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        int best = 0;
        for (Direction direction : DIRECTIONS) {
            BlockPos neighbor = position.offset(direction);
            if (neighbor.equals(excluded)) {
                continue;
            }
            Direction fromNeighbor = direction.opposite();
            best = Math.max(best, weakPower(world, neighbor, fromNeighbor));
            best = Math.max(best, strongPower(world, neighbor, fromNeighbor));
            best = Math.max(best, directSignal(world, neighbor, fromNeighbor));
            if (best >= MAX_POWER) {
                return MAX_POWER;
            }
        }
        return best;
    }

    /** 读取 {@code position.offset(side)} 向该位置输出的功率。 */
    public int inputPowerFrom(World world, BlockPos position, Direction side) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(side, "side");
        BlockPos neighbor = position.offset(side);
        Direction fromNeighbor = side.opposite();
        int best = weakPower(world, neighbor, fromNeighbor);
        best = Math.max(best, strongPower(world, neighbor, fromNeighbor));
        best = Math.max(best, directSignal(world, neighbor, fromNeighbor));
        return best;
    }

    /** 方块是否导电（可被强充能并向相邻方块输出强充能）。 */
    public boolean isConductive(BlockState state) {
        var settings = state.block().settings();
        return settings.solid() && settings.fullCube() && !settings.liquid() && !settings.replaceable();
    }

    // ------------------------------------------------------------------ 调度

    public void scheduleUpdate(World world, BlockPos position, Block expectedBlock, long delayTicks) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(expectedBlock, "expectedBlock");
        if (delayTicks < 0) {
            throw new IllegalArgumentException("Redstone update delay must not be negative: " + delayTicks);
        }
        if (!world.containsY(position.y())) {
            return;
        }
        WorldState state = state(world);
        long baseTick = state.handlingObservedTick == Long.MIN_VALUE
                ? world.currentTick() : state.handlingObservedTick;
        long due = Math.addExact(baseTick, delayTicks);
        ScheduledKey key = new ScheduledKey(position, expectedBlock);
        ScheduledUpdate update = new ScheduledUpdate(due, state.nextSequence++, position, expectedBlock);
        state.scheduledByKey.put(key, update);
        state.scheduledQueue.offer(update);
        if (state.scheduledByKey.size() > MAX_SCHEDULED_UPDATES) {
            throw new IllegalStateException(
                    "Redstone scheduled update count exceeded " + MAX_SCHEDULED_UPDATES + " in " + world);
        }
        compactScheduledIfNeeded(state);
    }

    public void cancelScheduledUpdate(World world, BlockPos position, Block expectedBlock) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(expectedBlock, "expectedBlock");
        WorldState state = worlds.get(world);
        if (state != null) {
            state.scheduledByKey.remove(new ScheduledKey(position, expectedBlock));
        }
    }

    public boolean hasScheduledUpdate(World world, BlockPos position, Block expectedBlock) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(expectedBlock, "expectedBlock");
        WorldState state = worlds.get(world);
        return state != null && state.scheduledByKey.containsKey(new ScheduledKey(position, expectedBlock));
    }

    /** 使位置周围的红石元件和线路重新求值，用于不改变方块状态的外部激励。 */
    public void notifyNeighbors(World world, BlockPos position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        WorldState state = state(world);
        for (Direction direction : DIRECTIONS) {
            int neighborX = position.x() + direction.stepX();
            int neighborY = position.y() + direction.stepY();
            int neighborZ = position.z() + direction.stepZ();
            if (!world.containsY(neighborY)) {
                continue;
            }
            BlockState neighborState = world.getLoadedBlockStateOrNull(neighborX, neighborY, neighborZ);
            if (neighborState == null) {
                continue;
            }
            if (isRelevant(state, neighborState.block())) {
                enqueue(state, neighborX, neighborY, neighborZ);
            } else if (isConductive(neighborState)) {
                enqueueAroundConductor(state, world, neighborX, neighborY, neighborZ);
            }
        }
    }

    private static void compactScheduledIfNeeded(WorldState state) {
        if (state.scheduledQueue.size() <= state.scheduledByKey.size() * 4L + 1024L) {
            return;
        }
        state.scheduledQueue.clear();
        state.scheduledQueue.addAll(state.scheduledByKey.values());
    }

    // ------------------------------------------------------------------ 事件与刻

    private WorldState state(World world) {
        WorldState state = worlds.get(world);
        if (state == null) {
            state = new WorldState(this, world);
            worlds.put(world, state);
        }
        return state;
    }

    private RedstoneComponent component(WorldState state, Block block) {
        if (state == null) {
            return null;
        }
        Optional<RedstoneComponent> cached = state.components.get(block);
        if (cached != null) {
            return cached.orElse(null);
        }
        RedstoneComponent resolved = resolveComponent(state.world, block);
        state.components.put(block, Optional.ofNullable(resolved));
        return resolved;
    }

    private RedstoneComponent resolveComponent(World world, Block block) {
        ResourceLocation id = world.registries().registry(Registries.BLOCK)
                .keyOf(block).map(key -> key.location()).orElse(null);
        if (id == null) {
            return null;
        }
        RedstoneComponent registered = componentsById.get(id);
        if (registered != null) {
            return registered;
        }
        return resolver == null ? null : resolver.resolve(block, id);
    }

    private boolean isRelevant(WorldState state, Block block) {
        return wires.containsKey(block) || component(state, block) != null;
    }

    private void onStateChanged(BlockStateChangeFastEvent event) {
        World world = event.world();
        WorldState state = state(world);
        int x = event.x();
        int y = event.y();
        int z = event.z();
        if (isRelevant(state, event.newState().block()) || isRelevant(state, event.previousState().block())) {
            enqueue(state, x, y, z);
        }
        BlockPos changedPosition = null;
        for (Direction direction : DIRECTIONS) {
            int neighborY = y + direction.stepY();
            if (!world.containsY(neighborY)) {
                continue;
            }
            int neighborX = x + direction.stepX();
            int neighborZ = z + direction.stepZ();
            BlockState neighborState = world.getLoadedBlockStateOrNull(neighborX, neighborY, neighborZ);
            if (neighborState == null) {
                continue;
            }
            RedstoneComponent neighborComponent = component(state, neighborState.block());
            if (neighborComponent != null) {
                if (changedPosition == null) {
                    changedPosition = new BlockPos(x, y, z);
                }
                long previousObservedTick = state.handlingObservedTick;
                state.handlingObservedTick = world.currentTick();
                try {
                    neighborComponent.onNeighborChanged(state.context,
                            new BlockPos(neighborX, neighborY, neighborZ), neighborState,
                            changedPosition, event.newState());
                } finally {
                    state.handlingObservedTick = previousObservedTick;
                }
                enqueue(state, neighborX, neighborY, neighborZ);
                if (isConductive(neighborState)) {
                    enqueueAroundConductor(state, world, neighborX, neighborY, neighborZ);
                }
            } else if (wires.containsKey(neighborState.block())) {
                enqueue(state, neighborX, neighborY, neighborZ);
            } else if (isConductive(neighborState)) {
                enqueueAroundConductor(state, world, neighborX, neighborY, neighborZ);
            }
        }
    }

    private void enqueueAroundConductor(WorldState state, World world, int x, int y, int z) {
        for (Direction direction : DIRECTIONS) {
            int nextY = y + direction.stepY();
            if (!world.containsY(nextY)) {
                continue;
            }
            int nextX = x + direction.stepX();
            int nextZ = z + direction.stepZ();
            BlockState neighbor = world.getLoadedBlockStateOrNull(nextX, nextY, nextZ);
            if (neighbor != null && isRelevant(state, neighbor.block())) {
                enqueue(state, nextX, nextY, nextZ);
            }
        }
    }

    private void onBlockScheduledTick(BlockScheduledTickEvent event) {
        World world = event.world();
        WorldState state = state(world);
        BlockPos position = event.position();
        BlockState current = world.getLoadedBlockStateOrNull(
                position.x(), position.y(), position.z());
        if (current != null && isRelevant(state, current.block())) {
            enqueue(state, position);
        }
    }

    private void onChunkLoaded(ChunkLoadedEvent event) {
        World world = event.world();
        WorldState state = state(world);
        ChunkColumn chunk = event.chunk();
        int baseX = chunk.chunkX() << 4;
        int baseZ = chunk.chunkZ() << 4;
        int minY = world.minY();
        int height = Math.min(world.height(), chunk.height());
        int sectionCount = chunk.sectionCount();
        for (int sectionIndex = 0; sectionIndex < sectionCount; sectionIndex++) {
            var section = chunk.section(sectionIndex);
            boolean sectionRelevant = false;
            for (BlockState paletteState : section.palette()) {
                if (isRelevant(state, paletteState.block())) {
                    sectionRelevant = true;
                    break;
                }
            }
            if (!sectionRelevant) {
                continue;
            }
            int baseLocalY = sectionIndex << 4;
            int sectionMinY = minY + baseLocalY;
            if (sectionMinY >= minY + height) {
                break;
            }
            for (int localY = 0; localY < 16; localY++) {
                int localChunkY = baseLocalY + localY;
                if (localChunkY >= height) {
                    break;
                }
                int worldY = minY + localChunkY;
                if (!world.containsY(worldY)) {
                    continue;
                }
                for (int localX = 0; localX < 16; localX++) {
                    for (int localZ = 0; localZ < 16; localZ++) {
                        BlockState blockState = chunk.getBlock(localX, localChunkY, localZ);
                        if (isRelevant(state, blockState.block())) {
                            enqueue(state, new BlockPos(baseX + localX, worldY, baseZ + localZ));
                        }
                    }
                }
            }
        }
    }

    private void onBlockUse(BlockUseEvent event) {
        WorldState state = state(event.world());
        RedstoneComponent component = component(state, event.state().block());
        if (component != null && component.onUse(state.context, event)) {
            event.cancel();
        }
    }

    private void onEntityStep(EntityStepEvent event) {
        WorldState state = state(event.world());
        RedstoneComponent component = component(state, event.state().block());
        if (component != null) {
            component.onEntityStep(state.context, event);
        }
    }

    private void onWorldTick(WorldTickEvent event) {
        WorldState state = worlds.get(event.world());
        if (state == null) {
            return;
        }
        long tick = event.currentTick();
        state.processing = true;
        state.handlingObservedTick = tick;
        try {
            resetStats(state, tick);
            while (!state.scheduledQueue.isEmpty()
                    && state.scheduledQueue.peek().dueTick() <= tick
                    && state.processedThisTick < maxUpdatesPerTick) {
                ScheduledUpdate update = state.scheduledQueue.poll();
                ScheduledKey key = new ScheduledKey(update.position(), update.expectedBlock());
                if (state.scheduledByKey.get(key) != update) {
                    continue;
                }
                state.scheduledByKey.remove(key);
                BlockState blockState = event.world().getLoadedBlockStateOrNull(
                        update.position().x(), update.position().y(), update.position().z());
                if (blockState == null || blockState.block() != update.expectedBlock()) {
                    continue;
                }
                state.processedThisTick++;
                RedstoneComponent component = component(state, blockState.block());
                if (component != null) {
                    component.onScheduledUpdate(state.context, update.position(), blockState);
                } else if (wires.containsKey(blockState.block())) {
                    enqueue(state, update.position());
                }
            }
        } finally {
            state.processing = false;
            state.handlingObservedTick = Long.MIN_VALUE;
        }
        processQueue(state, event.world(), tick);
    }

    private void processQueue(WorldState state, World world, long tick) {
        if (state.processing) {
            return;
        }
        resetStats(state, tick);
        state.processing = true;
        try {
            while (!state.queue.isEmpty() && state.processedThisTick < maxUpdatesPerTick) {
                BlockPos position = state.queue.poll();
                state.queued.remove(position);
                Long observedTick = state.queuedTicks.remove(position);
                state.handlingObservedTick = observedTick == null ? tick : observedTick;
                BlockState blockState = world.getLoadedBlockStateOrNull(
                        position.x(), position.y(), position.z());
                if (blockState == null) {
                    continue;
                }
                WireSpec wire = wires.get(blockState.block());
                RedstoneComponent component = component(state, blockState.block());
                if (wire == null && component == null) {
                    continue;
                }
                state.processedThisTick++;
                if (wire != null) {
                    updateWire(state, world, position, blockState, wire);
                } else {
                    component.onUpdate(state.context, position, blockState);
                }
            }
        } finally {
            state.processing = false;
            state.handlingObservedTick = Long.MIN_VALUE;
            state.deferredThisTick = state.queue.size();
        }
    }

    private static void resetStats(WorldState state, long tick) {
        if (state.statsTick != tick) {
            state.statsTick = tick;
            state.processedThisTick = 0;
            state.deferredThisTick = 0;
            state.lastProcessedTick = tick;
        }
    }

    private void enqueue(WorldState state, BlockPos position) {
        enqueue(state, position.x(), position.y(), position.z());
    }

    private void enqueue(WorldState state, int x, int y, int z) {
        if (!state.world.containsY(y)) {
            return;
        }
        BlockPos position = new BlockPos(x, y, z);
        long observedTick = state.world.currentTick();
        Long previous = state.queuedTicks.put(position, observedTick);
        if (previous != null) {
            return;
        }
        state.queued.add(position);
        state.queue.offer(position);
    }

    private void updateWire(
            WorldState state, World world, BlockPos position, BlockState blockState, WireSpec wire) {
        int best = 0;
        for (Direction direction : DIRECTIONS) {
            BlockPos neighbor = position.offset(direction);
            BlockState neighborState = world.getLoadedBlockStateOrNull(
                    neighbor.x(), neighbor.y(), neighbor.z());
            if (neighborState == null) {
                continue;
            }
            WireSpec neighborWire = wires.get(neighborState.block());
            if (neighborWire != null) {
                int neighborPower = neighborState.get(neighborWire.powerProperty());
                if (neighborPower > 0) {
                    best = Math.max(best, neighborPower - 1);
                }
                continue;
            }
            Direction fromNeighbor = direction.opposite();
            best = Math.max(best, weakPower(world, neighbor, fromNeighbor));
            best = Math.max(best, strongPower(world, neighbor, fromNeighbor));
            best = Math.max(best, directSignal(world, neighbor, fromNeighbor));
            if (best >= MAX_POWER) {
                best = MAX_POWER;
                break;
            }
        }
        BlockState updated = blockState.with(wire.powerProperty(), clampPower(best));
        updated = withConnection(updated, wire.northProperty(),
                connectsToWire(world, position.offset(Direction.NORTH)));
        updated = withConnection(updated, wire.eastProperty(),
                connectsToWire(world, position.offset(Direction.EAST)));
        updated = withConnection(updated, wire.southProperty(),
                connectsToWire(world, position.offset(Direction.SOUTH)));
        updated = withConnection(updated, wire.westProperty(),
                connectsToWire(world, position.offset(Direction.WEST)));
        if (!updated.equals(blockState)) {
            world.setBlockState(position, updated);
        }
    }

    private boolean connectsToWire(World world, BlockPos position) {
        BlockState neighbor = world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
        if (neighbor == null) {
            return false;
        }
        var settings = neighbor.block().settings();
        if (settings.solid() && settings.fullCube()) {
            return true;
        }
        return neighbor.block().hasProperty("north") && neighbor.block().hasProperty("east")
                && neighbor.block().hasProperty("south") && neighbor.block().hasProperty("west");
    }

    private static BlockState withConnection(
            BlockState state, BlockProperty<Boolean> property, boolean connect) {
        boolean current = Boolean.TRUE.equals(state.get(property));
        return current == connect ? state : state.with(property, connect);
    }

    private static int clampPower(int power) {
        return Math.max(0, Math.min(MAX_POWER, power));
    }
}
