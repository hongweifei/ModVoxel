package dev.modvoxel.engine.world;

import dev.modvoxel.api.event.Event;

import java.util.Objects;

/**
 * 当区块列通过存档加载完成并可用后立即触发，或在生成区块的加载事件排队到下一次世界 tick
 * 开头分发时触发。不可取消；监听器可以初始化依赖现有方块状态的调度，且总是在世界 tick 线程上运行
 * （除世界加载阶段同步加载存档区块外）。
 */
public final class ChunkLoadedEvent extends Event {

    private final World world;
    private final ChunkColumn chunk;

    public ChunkLoadedEvent(World world, ChunkColumn chunk) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.chunk = Objects.requireNonNull(chunk, "chunk");
    }

    public World world() {
        return world;
    }

    public ChunkColumn chunk() {
        return chunk;
    }
}
