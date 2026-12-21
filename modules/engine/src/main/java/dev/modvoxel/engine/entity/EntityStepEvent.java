package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 当实体在扫掠运动期间着陆或踏上新地面方块时触发。不可取消。
 */
public final class EntityStepEvent extends Event {

    private final World world;
    private final Entity entity;
    private final BlockPos position;
    private final BlockState state;

    public EntityStepEvent(World world, Entity entity, BlockPos position, BlockState state) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.entity = Objects.requireNonNull(entity, "entity");
        this.position = Objects.requireNonNull(position, "position");
        this.state = Objects.requireNonNull(state, "state");
    }

    public World world() {
        return world;
    }

    public Entity entity() {
        return entity;
    }

    /** 踩到的地面位置方块。 */
    public BlockPos position() {
        return position;
    }

    public BlockState state() {
        return state;
    }
}
