package dev.modvoxel.engine.fluid;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 当实体的活动流体从此流体更改为无或不同的流体时，在世界事件总线上触发。事件是观察性的；客户端用它来阻止雾气、声音和叠加。
 */
public final class FluidExitEvent extends Event {

    private final World world;
    private final Entity entity;
    private final FluidState previous;

    public FluidExitEvent(World world, Entity entity, FluidState previous) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.entity = Objects.requireNonNull(entity, "entity");
        this.previous = Objects.requireNonNull(previous, "previous");
    }

    public World world() {
        return world;
    }

    public Entity entity() {
        return entity;
    }

    public FluidState previous() {
        return previous;
    }
}
