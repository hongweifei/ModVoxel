package dev.modvoxel.engine.entity;

import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;

import java.util.Objects;
import java.util.Optional;

/**
 * 射弹碰撞的结果。恰好存在 {@link #blockPos()} 和 {@link #entity()} 之一。
 *
 * @param blockPos 击中方块单元格，或击中实体时击中 null
 * @param entity 击中实体，或击中方块时击中 null
 * @param position 弹丸的撞击位置
 */
public record ProjectileHit(BlockPos blockPos, Entity entity, Vec3 position) {

    public ProjectileHit {
        Objects.requireNonNull(position, "position");
        if ((blockPos == null) == (entity == null)) {
            throw new IllegalArgumentException("ProjectileHit must name exactly one of a block or an entity");
        }
    }

    public static ProjectileHit block(BlockPos blockPos, Vec3 position) {
        return new ProjectileHit(Objects.requireNonNull(blockPos, "blockPos"), null, position);
    }

    public static ProjectileHit entity(Entity entity, Vec3 position) {
        return new ProjectileHit(null, Objects.requireNonNull(entity, "entity"), position);
    }

    public Optional<BlockPos> blockPosition() {
        return Optional.ofNullable(blockPos);
    }

    public Optional<Entity> hitEntity() {
        return Optional.ofNullable(entity);
    }
}
