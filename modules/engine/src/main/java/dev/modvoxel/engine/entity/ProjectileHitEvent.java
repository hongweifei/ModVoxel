package dev.modvoxel.engine.entity;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 当射弹与方块或实体发生碰撞时、在其冲击处理程序运行之前以及在其消失之前触发。不可取消。
 */
public final class ProjectileHitEvent extends Event {

    private final World world;
    private final Projectile projectile;
    private final ProjectileHit hit;

    public ProjectileHitEvent(World world, Projectile projectile, ProjectileHit hit) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.projectile = Objects.requireNonNull(projectile, "projectile");
        this.hit = Objects.requireNonNull(hit, "hit");
    }

    public World world() {
        return world;
    }

    public Projectile projectile() {
        return projectile;
    }

    public ProjectileHit hit() {
        return hit;
    }
}
