package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在生成区块之前触发。监听器可以取消事件以跳过所有管线阶段；然后，区块仍由维度的空方块填充。
 */
public final class ChunkGenerateEvent extends Event {

    private final World world;
    private final ChunkColumn chunk;

    public ChunkGenerateEvent(World world, ChunkColumn chunk) {
        super(true);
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
