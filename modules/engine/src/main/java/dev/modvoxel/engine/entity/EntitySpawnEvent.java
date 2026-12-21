package dev.modvoxel.engine.entity;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在将实体添加到世界之前触发。监听器可以取消生成。
 */
public final class EntitySpawnEvent extends Event {

    private final World world;
    private final Entity entity;

    public EntitySpawnEvent(World world, Entity entity) {
        super(true);
        this.world = Objects.requireNonNull(world, "world");
        this.entity = Objects.requireNonNull(entity, "entity");
    }

    public World world() {
        return world;
    }

    public Entity entity() {
        return entity;
    }
}
