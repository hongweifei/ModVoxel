package dev.modvoxel.engine.world;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.block.BlockEntityTickEvent;
import dev.modvoxel.engine.block.BlockNeighborUpdateEvent;
import dev.modvoxel.engine.block.BlockNeighborUpdateFastEvent;
import dev.modvoxel.engine.block.BlockRandomTickEvent;
import dev.modvoxel.engine.block.BlockScheduledTickEvent;
import dev.modvoxel.engine.block.BlockStateChangeFastEvent;
import dev.modvoxel.engine.block.BlockStateChangedEvent;
import dev.modvoxel.engine.entity.EntityStepEvent;

import java.util.Arrays;

/**
 * 缓存监听器-存在标志、可重用的快速-事件池和随机-刻事件调度 {@link World}。
 *
 * <p>发动机内部和世界螺纹限制。监听器标记缓存事件总线监听器版本，因此方块编辑热路径避免重复反射/映射查找；fast 事件按嵌套深度进行池化，并且必须由监听器同步消耗。</p>
 */
final class WorldEventDispatch {

    private final World world;
    private final EventBus events;
    private long cachedListenerVersion = Long.MIN_VALUE;
    private boolean listenerNeighborFast;
    private boolean listenerStateFast;
    private boolean listenerNeighborSnapshot;
    private boolean listenerStateSnapshot;
    private boolean listenerEntityStep;
    private boolean listenerRandomTick;
    private boolean listenerScheduledTick;
    private boolean listenerBlockEntityTick;
    private boolean listenerWorldTick;
    private BlockNeighborUpdateFastEvent[] neighborFastPool = new BlockNeighborUpdateFastEvent[4];
    private int neighborFastDepth;
    private BlockStateChangeFastEvent[] stateFastPool = new BlockStateChangeFastEvent[4];
    private int stateFastDepth;
    private final BlockRandomTickEvent reusableRandomTickEvent;
    private boolean randomTickDispatching;

    WorldEventDispatch(World world, EventBus events) {
        this.world = world;
        this.events = events;
        this.reusableRandomTickEvent = new BlockRandomTickEvent(world);
    }

    void refresh() {
        long version = events.listenerVersion();
        if (version >= 0L && version == cachedListenerVersion) {
            return;
        }
        if (version >= 0L) {
            cachedListenerVersion = version;
        }
        listenerNeighborFast = events.hasListeners(BlockNeighborUpdateFastEvent.class);
        listenerStateFast = events.hasListeners(BlockStateChangeFastEvent.class);
        listenerNeighborSnapshot = events.hasListeners(BlockNeighborUpdateEvent.class);
        listenerStateSnapshot = events.hasListeners(BlockStateChangedEvent.class);
        listenerEntityStep = events.hasListeners(EntityStepEvent.class);
        listenerRandomTick = events.hasListeners(BlockRandomTickEvent.class);
        listenerScheduledTick = events.hasListeners(BlockScheduledTickEvent.class);
        listenerBlockEntityTick = events.hasListeners(BlockEntityTickEvent.class);
        listenerWorldTick = events.hasListeners(WorldTickEvent.class);
    }

    boolean neighborFast() {
        return listenerNeighborFast;
    }

    boolean stateFast() {
        return listenerStateFast;
    }

    boolean neighborSnapshot() {
        return listenerNeighborSnapshot;
    }

    boolean stateSnapshot() {
        return listenerStateSnapshot;
    }

    /** 已缓存监听器-实体步骤事件的存在检查。 */
    public boolean hasEntityStepListeners() {
        if (events.listenerVersion() < 0L) {
            return events.hasListeners(EntityStepEvent.class);
        }
        refresh();
        return listenerEntityStep;
    }

    boolean hasRandomTickListeners() {
        if (events.listenerVersion() < 0L) {
            return events.hasListeners(BlockRandomTickEvent.class);
        }
        refresh();
        return listenerRandomTick;
    }

    boolean hasScheduledTickListeners() {
        if (events.listenerVersion() < 0L) {
            return events.hasListeners(BlockScheduledTickEvent.class);
        }
        refresh();
        return listenerScheduledTick;
    }

    boolean hasBlockEntityTickListeners() {
        if (events.listenerVersion() < 0L) {
            return events.hasListeners(BlockEntityTickEvent.class);
        }
        refresh();
        return listenerBlockEntityTick;
    }

    void postFastNeighborChange(
            int x,
            int y,
            int z,
            BlockState state,
            int neighborX,
            int neighborY,
            int neighborZ,
            BlockState neighborState) {
        int depth = neighborFastDepth++;
        if (depth >= neighborFastPool.length) {
            neighborFastPool = Arrays.copyOf(neighborFastPool, neighborFastPool.length * 2);
        }
        BlockNeighborUpdateFastEvent event = neighborFastPool[depth];
        if (event == null) {
            event = new BlockNeighborUpdateFastEvent(world);
            neighborFastPool[depth] = event;
        }
        event.reset(x, y, z, state, neighborX, neighborY, neighborZ, neighborState);
        try {
            events.post(event);
        } finally {
            neighborFastDepth--;
        }
    }

    void postFastStateChange(int x, int y, int z, BlockState previous, BlockState state) {
        int depth = stateFastDepth++;
        if (depth >= stateFastPool.length) {
            stateFastPool = Arrays.copyOf(stateFastPool, stateFastPool.length * 2);
        }
        BlockStateChangeFastEvent event = stateFastPool[depth];
        if (event == null) {
            event = new BlockStateChangeFastEvent(world);
            stateFastPool[depth] = event;
        }
        event.reset(x, y, z, previous, state);
        try {
            events.post(event);
        } finally {
            stateFastDepth--;
        }
    }

    void postRandomTick(int x, int y, int z, BlockState state, long tick) {
        BlockRandomTickEvent event;
        boolean ownsReusable = !randomTickDispatching;
        if (ownsReusable) {
            randomTickDispatching = true;
            event = reusableRandomTickEvent.reset(x, y, z, state, tick);
        } else {
            event = new BlockRandomTickEvent(world).reset(x, y, z, state, tick);
        }
        try {
            events.post(event);
        } finally {
            if (ownsReusable) {
                randomTickDispatching = false;
            }
        }
    }

    /** 在世界刻末发布 {@link WorldTickEvent}；没有监听器时不分配事件。 */
    void postWorldTick(long currentTick) {
        refresh();
        if (!listenerWorldTick) {
            return;
        }
        events.post(new WorldTickEvent(world, currentTick));
    }

    void postStateChanged(BlockPos position, BlockState previous, BlockState state) {
        events.post(new BlockStateChangedEvent(world, position, previous, state));
    }

    void postNeighborSnapshot(BlockPos position, BlockState neighborState, BlockPos changed, BlockState state) {
        events.post(new BlockNeighborUpdateEvent(world, position, neighborState, changed, state));
    }
}
