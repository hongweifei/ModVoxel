package dev.modvoxel.engine.world;

import dev.modvoxel.api.event.Event;

import java.util.Objects;

/**
 * 在世界刻末触发，允许引擎服务与模组驱动确定性的每刻队列（例如红石更新和流体调度）。
 *
 * <p>事件不可取消。监听器在世界线程同步执行，并应只操作当前世界；事件实例每次刻分发独立创建，
 * 监听器可安全比较世界和刻序号。</p>
 */
public final class WorldTickEvent extends Event {

    private final World world;
    private final long currentTick;

    public WorldTickEvent(World world, long currentTick) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.currentTick = currentTick;
    }

    public World world() {
        return world;
    }

    public long currentTick() {
        return currentTick;
    }
}
