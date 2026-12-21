package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 将生成 {@link Projectile} 实体工厂化为世界。
 */
public final class Projectiles {

    private Projectiles() {
    }

    /**
     * 分配一个实体 id，创建一个射弹并将其添加到世界，发布正常的 {@link EntitySpawnEvent}。当生成监听器取消生成时返回空。
     */
    public static Optional<Projectile> spawn(
            World world,
            EntityType type,
            Vec3 position,
            Vec3 velocity,
            ProjectileProperties properties,
            int ownerId,
            ProjectileImpactHandler impactHandler) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(velocity, "velocity");
        Objects.requireNonNull(properties, "properties");
        Objects.requireNonNull(impactHandler, "impactHandler");
        int id = world.allocateEntityId();
        Projectile projectile = new Projectile(id, type, position, velocity, properties, ownerId, impactHandler);
        if (!world.addEntity(projectile)) {
            return Optional.empty();
        }
        return Optional.of(projectile);
    }
}
