package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在所有生成阶段都运行到区块后被解雇。不可取消；监听器可以在发布到世界之前检查或修改区块。
 */
public final class ChunkGeneratedEvent extends Event {

    private final World world;
    private final ChunkColumn chunk;

    public ChunkGeneratedEvent(World world, ChunkColumn chunk) {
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
