package dev.modvoxel.engine.entity;

import dev.modvoxel.engine.world.World;

/**
 * 当射弹发生碰撞且从世界中移除之前调用的回调。
 */
@FunctionalInterface
public interface ProjectileImpactHandler {

    /** 不执行任何操作的共享处理程序。 */
    ProjectileImpactHandler NONE = (world, projectile, hit) -> {
    };

    void onImpact(World world, Projectile projectile, ProjectileHit hit);
}
