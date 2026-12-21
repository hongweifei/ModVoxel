package dev.modvoxel.engine.block;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在方块实体的 {@link BlockEntity#tick(World, long)} 钩子返回后触发。监听器可以检查或改变方块实体。不可取消。
 */
public final class BlockEntityTickEvent extends Event {

    private final World world;
    private final BlockEntity blockEntity;

    public BlockEntityTickEvent(World world, BlockEntity blockEntity) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.blockEntity = Objects.requireNonNull(blockEntity, "blockEntity");
    }

    public World world() {
        return world;
    }

    public BlockEntity blockEntity() {
        return blockEntity;
    }
}
