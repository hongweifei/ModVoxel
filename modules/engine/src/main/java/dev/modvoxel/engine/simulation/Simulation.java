package dev.modvoxel.engine.simulation;

import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.engine.tick.TickScheduler;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 最小无头模拟内核：世界、其事件总线和确定性刻调度程序。每个 {@link #tick()} 都会使调度程序时钟前进一个逻辑刻。前端和服务端从它们自己的循环驱动刻（例如通过 {@code FixedTimestepLoop}）；该类没有线程或挂钟依赖性。
 */
public final class Simulation {

    private final World world;
    private final EventBus events;
    private final TickScheduler scheduler = new TickScheduler();

    public Simulation(World world, EventBus events) {
        this.world = Objects.requireNonNull(world, "world");
        this.events = Objects.requireNonNull(events, "events");
    }

    public World world() {
        return world;
    }

    public EventBus events() {
        return events;
    }

    public TickScheduler scheduler() {
        return scheduler;
    }

    public long currentTick() {
        return scheduler.currentTick();
    }

    /**
     * 将逻辑时钟提前 1 刻，运行到期的计划任务和刻世界（计划方块刻、方块实体、实体和随机方块刻），具有相同的逻辑刻值。
     */
    public long tick() {
        long tick = scheduler.tick();
        world.tick(tick);
        return tick;
    }
}
