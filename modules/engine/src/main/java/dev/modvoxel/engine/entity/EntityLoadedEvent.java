package dev.modvoxel.engine.entity;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 当实体从存档恢复到世界后触发（不可取消），供模组重新附加仅运行时的目标/AI 行为。
 */
public final class EntityLoadedEvent extends Event {

    private final World world;
    private final Entity entity;

    public EntityLoadedEvent(World world, Entity entity) {
        super(false);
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
