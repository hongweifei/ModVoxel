package dev.modvoxel.engine.fluid;

import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 跟踪实体的活跃流体并发布 {@link FluidEnterEvent}/{@link FluidExitEvent}。移动或勾选实体后调用 {@link #update}；它是幂等的，而流体方块保持不变。
 */
public final class FluidEvents {

    private FluidEvents() {
    }

    public static void update(World world, Entity entity, FluidContact contact) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(contact, "contact");
        FluidState next = contact.fluid().orElse(null);
        FluidState previous = entity.activeFluidState();
        if (previous != null && next != null
                && previous.fluid().block().equals(next.fluid().block())) {
            entity.setActiveFluidState(next);
            return;
        }
        if (previous != null) {
            entity.setActiveFluidState(null);
            world.events().post(new FluidExitEvent(world, entity, previous));
        }
        if (next != null) {
            entity.setActiveFluidState(next);
            world.events().post(new FluidEnterEvent(world, entity, next));
        }
    }

    /** 清除跟踪的流体而不发布事件（例如在重生时）。 */
    public static void reset(Entity entity) {
        Objects.requireNonNull(entity, "entity").setActiveFluidState(null);
    }
}
