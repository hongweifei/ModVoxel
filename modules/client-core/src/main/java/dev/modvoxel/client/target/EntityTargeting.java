package dev.modvoxel.client.target;

import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.entity.Projectile;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 客户端实体命中检测：沿射线对所有存活实体边界框做扫掠，返回距离最近的命中；
 * 距离相同时以较低实体 id 打破平局，结果与实体集合迭代顺序无关。
 */
public final class EntityTargeting {

    private static final double EPSILON = 1.0e-9;

    public record EntityHit(Entity entity, Vec3 point, double distance) {
        public EntityHit {
            Objects.requireNonNull(entity, "entity");
            Objects.requireNonNull(point, "point");
        }
    }

    private EntityTargeting() {
    }

    public static Optional<EntityHit> raycast(World world, Vec3 origin, Vec3 direction, double maxDistance) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(direction, "direction");
        if (!(maxDistance > 0.0) || !Double.isFinite(maxDistance)) {
            throw new IllegalArgumentException("maxDistance must be finite and positive");
        }
        double length = Math.sqrt(direction.x() * direction.x()
                + direction.y() * direction.y() + direction.z() * direction.z());
        if (!(length > EPSILON)) {
            return Optional.empty();
        }
        Vec3 unit = new Vec3(direction.x() / length, direction.y() / length, direction.z() / length);
        Entity best = null;
        double bestDistance = maxDistance;
        int entityCount = world.entityCount();
        for (int index = 0; index < entityCount; index++) {
            Entity candidate = world.entityAt(index);
            if (candidate == null || candidate.isDead()
                    || candidate instanceof ItemEntity || candidate instanceof Projectile) {
                continue;
            }
            Aabb box = candidate.boundingBox();
            double distance = slab(origin, unit, box, bestDistance);
            if (distance < 0.0) {
                continue;
            }
            if (best == null || distance < bestDistance
                    || (Math.abs(distance - bestDistance) <= EPSILON && candidate.id() < best.id())) {
                best = candidate;
                bestDistance = distance;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        Vec3 point = new Vec3(
                origin.x() + unit.x() * bestDistance,
                origin.y() + unit.y() * bestDistance,
                origin.z() + unit.z() * bestDistance);
        return Optional.of(new EntityHit(best, point, bestDistance));
    }

    private static double slab(Vec3 origin, Vec3 direction, Aabb box, double maxDistance) {
        double tMin = 0.0;
        double tMax = maxDistance;
        double[] originValues = {origin.x(), origin.y(), origin.z()};
        double[] dirValues = {direction.x(), direction.y(), direction.z()};
        double[] minValues = {box.minX(), box.minY(), box.minZ()};
        double[] maxValues = {box.maxX(), box.maxY(), box.maxZ()};
        for (int axis = 0; axis < 3; axis++) {
            double o = originValues[axis];
            double d = dirValues[axis];
            double min = minValues[axis];
            double max = maxValues[axis];
            if (Math.abs(d) < EPSILON) {
                if (o < min || o > max) {
                    return -1.0;
                }
                continue;
            }
            double first = (min - o) / d;
            double second = (max - o) / d;
            if (first > second) {
                double swap = first;
                first = second;
                second = swap;
            }
            tMin = Math.max(tMin, first);
            tMax = Math.min(tMax, second);
            if (tMin > tMax) {
                return -1.0;
            }
        }
        return tMin;
    }
}
