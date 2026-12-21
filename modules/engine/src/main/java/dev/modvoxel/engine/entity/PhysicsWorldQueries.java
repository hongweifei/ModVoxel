package dev.modvoxel.engine.entity;

import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * {@link EntityPhysics} 使用的形状感知世界查询：方块光线投射、地面光滑度、弹跳、移动速度因素、可攀爬/脚手架/下沉/粘性重叠检查和实体推开。所有查询仅读取已加载的区块。
 */
final class PhysicsWorldQueries {

    private static final double EPSILON = 1.0e-9;

    private PhysicsWorldQueries() {
    }

    /**
     * 使用 DDA 遍历针对加载的方块形状跟踪 {@code t in [0, maxDistance]} 的 {@code origin + t * direction}。最接近的非空形状获胜；{@code outline} 选择轮廓形状，不选择碰撞形状。永远不会生成区块。
     */
    static java.util.Optional<EntityPhysics.BlockRayHit> raycastBlocks(
            World world, Vec3 origin, Vec3 direction, double maxDistance, boolean outline) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(direction, "direction");
        if (!Double.isFinite(maxDistance) || maxDistance < 0.0) {
            throw new IllegalArgumentException("maxDistance must be finite and non-negative");
        }
        if (!Double.isFinite(origin.x()) || !Double.isFinite(origin.y()) || !Double.isFinite(origin.z())
                || !Double.isFinite(direction.x()) || !Double.isFinite(direction.y())
                || !Double.isFinite(direction.z())) {
            throw new IllegalArgumentException("Ray origin and direction must be finite");
        }
        double length = Math.sqrt(direction.x() * direction.x()
                + direction.y() * direction.y() + direction.z() * direction.z());
        if (length <= 1.0e-12) {
            throw new IllegalArgumentException("Ray direction must not be zero");
        }
        double dirX = direction.x() / length;
        double dirY = direction.y() / length;
        double dirZ = direction.z() / length;
        double originX = origin.x();
        double originY = origin.y();
        double originZ = origin.z();
        int blockX = floor(originX);
        int blockY = floor(originY);
        int blockZ = floor(originZ);
        int stepX = dirX > 0.0 ? 1 : (dirX < 0.0 ? -1 : 0);
        int stepY = dirY > 0.0 ? 1 : (dirY < 0.0 ? -1 : 0);
        int stepZ = dirZ > 0.0 ? 1 : (dirZ < 0.0 ? -1 : 0);
        double tDeltaX = stepX == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dirX);
        double tDeltaY = stepY == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dirY);
        double tDeltaZ = stepZ == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dirZ);
        double tMaxX = stepX > 0 ? (blockX + 1 - originX) / dirX
                : (stepX < 0 ? (originX - blockX) / -dirX : Double.POSITIVE_INFINITY);
        double tMaxY = stepY > 0 ? (blockY + 1 - originY) / dirY
                : (stepY < 0 ? (originY - blockY) / -dirY : Double.POSITIVE_INFINITY);
        double tMaxZ = stepZ > 0 ? (blockZ + 1 - originZ) / dirZ
                : (stepZ < 0 ? (originZ - blockZ) / -dirZ : Double.POSITIVE_INFINITY);
        EntityPhysics.BlockRayHit best = null;
        double bestDistance = maxDistance;
        for (int iteration = 0; iteration < 1_000_000; iteration++) {
            if (world.containsY(blockY)) {
                BlockState state = world.getLoadedBlockStateOrNull(blockX, blockY, blockZ);
                if (state != null) {
                    VoxelShape shape = outline ? state.outlineShape() : state.collisionShape();
                    if (!shape.isEmpty()) {
                        double entry = Double.NEGATIVE_INFINITY;
                        int hitAxis = -1;
                        double hitT = Double.POSITIVE_INFINITY;
                        for (VoxelShape.Box box : shape.boxes()) {
                            double minX = blockX + box.minX();
                            double minY = blockY + box.minY();
                            double minZ = blockZ + box.minZ();
                            double maxX = blockX + box.maxX();
                            double maxY = blockY + box.maxY();
                            double maxZ = blockZ + box.maxZ();
                            double tNear = Double.NEGATIVE_INFINITY;
                            double tFar = Double.POSITIVE_INFINITY;
                            int axis = -1;
                            if (Math.abs(dirX) < EPSILON) {
                                if (originX < minX || originX > maxX) {
                                    continue;
                                }
                            } else {
                                double inverse = 1.0 / dirX;
                                double first = (minX - originX) * inverse;
                                double second = (maxX - originX) * inverse;
                                if (first > second) {
                                    double swap = first;
                                    first = second;
                                    second = swap;
                                }
                                if (first > tNear) {
                                    tNear = first;
                                    axis = 0;
                                }
                                tFar = Math.min(tFar, second);
                            }
                            if (Math.abs(dirY) < EPSILON) {
                                if (originY < minY || originY > maxY) {
                                    continue;
                                }
                            } else {
                                double inverse = 1.0 / dirY;
                                double first = (minY - originY) * inverse;
                                double second = (maxY - originY) * inverse;
                                if (first > second) {
                                    double swap = first;
                                    first = second;
                                    second = swap;
                                }
                                if (first > tNear) {
                                    tNear = first;
                                    axis = 1;
                                }
                                tFar = Math.min(tFar, second);
                            }
                            if (Math.abs(dirZ) < EPSILON) {
                                if (originZ < minZ || originZ > maxZ) {
                                    continue;
                                }
                            } else {
                                double inverse = 1.0 / dirZ;
                                double first = (minZ - originZ) * inverse;
                                double second = (maxZ - originZ) * inverse;
                                if (first > second) {
                                    double swap = first;
                                    first = second;
                                    second = swap;
                                }
                                if (first > tNear) {
                                    tNear = first;
                                    axis = 2;
                                }
                                tFar = Math.min(tFar, second);
                            }
                            if (tNear > tFar || tFar < 0.0 || tNear > bestDistance) {
                                continue;
                            }
                            double candidate = Math.max(0.0, tNear);
                            if (candidate < hitT) {
                                hitT = candidate;
                                hitAxis = axis;
                                entry = tNear;
                            }
                        }
                        if (hitT < bestDistance || (best == null && hitT <= bestDistance)) {
                            int axis = hitAxis;
                            if (axis < 0) {
                                double ax = Math.abs(dirX);
                                double ay = Math.abs(dirY);
                                double az = Math.abs(dirZ);
                                axis = ax >= ay && ax >= az ? 0 : (ay >= az ? 1 : 2);
                            }
                            Direction face;
                            if (axis == 0) {
                                face = stepX > 0 ? Direction.WEST : Direction.EAST;
                            } else if (axis == 1) {
                                face = stepY > 0 ? Direction.DOWN : Direction.UP;
                            } else {
                                face = stepZ > 0 ? Direction.NORTH : Direction.SOUTH;
                            }
                            bestDistance = hitT;
                            best = new EntityPhysics.BlockRayHit(
                                    new BlockPos(blockX, blockY, blockZ),
                                    state,
                                    new Vec3(
                                            originX + dirX * hitT,
                                            originY + dirY * hitT,
                                            originZ + dirZ * hitT),
                                    face,
                                    hitT);
                        }
                    }
                }
            }
            if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
                if (tMaxX > maxDistance) {
                    break;
                }
                blockX += stepX;
                tMaxX += tDeltaX;
            } else if (tMaxY <= tMaxZ) {
                if (tMaxY > maxDistance) {
                    break;
                }
                blockY += stepY;
                tMaxY += tDeltaY;
            } else {
                if (tMaxZ > maxDistance) {
                    break;
                }
                blockZ += stepZ;
                tMaxZ += tDeltaZ;
            }
        }
        return java.util.Optional.ofNullable(best);
    }

    /** 支持实体足迹的碰撞形状的最大滑动度。 */
    static double groundSlipperiness(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Aabb box = entity.boundingBox();
        int blockY = floor(box.minY() - 0.02);
        if (!world.containsY(blockY)) {
            return 0.6;
        }
        int minX = floor(box.minX());
        int maxX = floor(box.maxX() - EPSILON);
        int minZ = floor(box.minZ());
        int maxZ = floor(box.maxZ() - EPSILON);
        double slipperiness = -1.0;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                BlockState state = world.getLoadedBlockStateOrNull(x, blockY, z);
                if (state == null) {
                    continue;
                }
                VoxelShape shape = state.collisionShape();
                if (shape.isEmpty()) {
                    continue;
                }
                for (VoxelShape.Box shapeBox : shape.boxes()) {
                    double top = blockY + shapeBox.maxY();
                    if (top >= box.minY() - 0.06 && top <= box.minY() + 0.02
                            && shapeBox.maxX() > box.minX() - x
                            && shapeBox.minX() < box.maxX() - x
                            && shapeBox.maxZ() > box.minZ() - z
                            && shapeBox.minZ() < box.maxZ() - z) {
                        slipperiness = Math.max(slipperiness, state.block().settings().slipperiness());
                    }
                }
            }
        }
        return slipperiness >= 0.0 ? slipperiness : 0.6;
    }

    /** 实体下方支撑方块的最大向上反弹，或为零。 */
    static double bounceBelow(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Aabb box = entity.boundingBox();
        int blockY = floor(box.minY() - 0.02);
        if (!world.containsY(blockY)) {
            return 0.0;
        }
        int minX = floor(box.minX());
        int maxX = floor(box.maxX() - EPSILON);
        int minZ = floor(box.minZ());
        int maxZ = floor(box.maxZ() - EPSILON);
        double bounce = 0.0;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                BlockState state = world.getLoadedBlockStateOrNull(x, blockY, z);
                if (state == null) {
                    continue;
                }
                VoxelShape shape = state.collisionShape();
                for (VoxelShape.Box shapeBox : shape.boxes()) {
                    double top = blockY + shapeBox.maxY();
                    if (top >= box.minY() - 0.06 && top <= box.minY() + 0.02
                            && shapeBox.maxX() > box.minX() - x
                            && shapeBox.minX() < box.maxX() - x
                            && shapeBox.maxZ() > box.minZ() - z
                            && shapeBox.minZ() < box.maxZ() - z) {
                        bounce = Math.max(bounce, state.block().settings().bounce());
                    }
                }
            }
        }
        return bounce;
    }

    /** 方块支撑或重叠实体之间的最小速度倍数。 */
    static double speedFactor(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Aabb box = entity.boundingBox();
        double factor = 1.0;
        int minX = floor(box.minX());
        int maxX = floor(box.maxX() - EPSILON);
        int minY = Math.max(world.minY(), floor(box.minY()));
        int maxY = Math.min(world.maxYExclusive() - 1, floor(box.maxY() - EPSILON));
        int minZ = floor(box.minZ());
        int maxZ = floor(box.maxZ() - EPSILON);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockState state = world.getLoadedBlockStateOrNull(x, y, z);
                    if (state != null) {
                        double candidate = state.block().settings().speedFactor();
                        if (candidate < factor) {
                            factor = candidate;
                        }
                    }
                }
            }
        }
        if (factor == 1.0) {
            int supportY = floor(box.minY() - 0.02);
            if (world.containsY(supportY)) {
                for (int x = minX; x <= maxX; x++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        BlockState state = world.getLoadedBlockStateOrNull(x, supportY, z);
                        if (state != null && !state.collisionShape().isEmpty()) {
                            double candidate = state.block().settings().speedFactor();
                            if (candidate < factor) {
                                factor = candidate;
                            }
                        }
                    }
                }
            }
        }
        return factor;
    }

    /** 当可攀爬的方块（梯子或藤蔓）与实体框重叠且边距较小时，为真。 */
    static boolean isInClimbable(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Aabb box = entity.boundingBox();
        int minX = floor(box.minX() - 0.15);
        int maxX = floor(box.maxX() + 0.15 - EPSILON);
        int minY = Math.max(world.minY(), floor(box.minY()));
        int maxY = Math.min(world.maxYExclusive() - 1, floor(box.maxY() - EPSILON));
        int minZ = floor(box.minZ() - 0.15);
        int maxZ = floor(box.maxZ() + 0.15 - EPSILON);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockState state = world.getLoadedBlockStateOrNull(x, y, z);
                    if (state != null && state.block().settings().climbable()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 当类似脚手架的方块与实体盒子重叠或支撑其脚时，为真。 */
    static boolean isInScaffolding(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Aabb box = entity.boundingBox();
        int minX = floor(box.minX());
        int maxX = floor(box.maxX() - EPSILON);
        int minY = Math.max(world.minY(), floor(box.minY() - 0.1));
        int maxY = Math.min(world.maxYExclusive() - 1, floor(box.maxY() - EPSILON));
        int minZ = floor(box.minZ());
        int maxZ = floor(box.maxZ() - EPSILON);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockState state = world.getLoadedBlockStateOrNull(x, y, z);
                    if (state != null && state.block().settings().scaffolding()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 当下沉的方块（粉雪）与实体框重叠时为真。 */
    static boolean isInSinking(World world, Entity entity) {
        return overlapsSetting(world, entity, Setting.SINKING);
    }

    /** 当粘性方块（蜂蜜）与实体框重叠时为真。 */
    static boolean isInSticky(World world, Entity entity) {
        return overlapsSetting(world, entity, Setting.STICKY);
    }

    private enum Setting {
        SCAFFOLDING, SINKING, STICKY
    }

    private static boolean overlapsSetting(World world, Entity entity, Setting setting) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Aabb box = entity.boundingBox();
        int minX = floor(box.minX());
        int maxX = floor(box.maxX() - EPSILON);
        int minY = Math.max(world.minY(), floor(box.minY()));
        int maxY = Math.min(world.maxYExclusive() - 1, floor(box.maxY() - EPSILON));
        int minZ = floor(box.minZ());
        int maxZ = floor(box.maxZ() - EPSILON);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockState state = world.getLoadedBlockStateOrNull(x, y, z);
                    if (state == null) {
                        continue;
                    }
                    var settings = state.block().settings();
                    boolean match = switch (setting) {
                        case SCAFFOLDING -> settings.scaffolding();
                        case SINKING -> settings.sinking();
                        case STICKY -> settings.sticky();
                    };
                    if (match) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * 将 {@code entity} 沿具有最小穿透力的轴推出水平重叠的非射弹实体。返回应用的水平位移。
     */
    static Vec3 pushApart(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Aabb box = entity.boundingBox();
        double pushX = 0.0;
        double pushZ = 0.0;
        for (Entity other : world.entities()) {
            if (other == entity || other.id() == entity.id() || other.isDead()
                    || other instanceof Projectile || other instanceof ItemEntity) {
                continue;
            }
            Aabb otherBox = other.boundingBox();
            double overlapX = Math.min(box.maxX(), otherBox.maxX()) - Math.max(box.minX(), otherBox.minX());
            if (overlapX <= 0.0) {
                continue;
            }
            double overlapY = Math.min(box.maxY(), otherBox.maxY()) - Math.max(box.minY(), otherBox.minY());
            if (overlapY <= 0.0) {
                continue;
            }
            double overlapZ = Math.min(box.maxZ(), otherBox.maxZ()) - Math.max(box.minZ(), otherBox.minZ());
            if (overlapZ <= 0.0) {
                continue;
            }
            if (overlapX <= overlapZ) {
                double sign = entity.position().x() >= other.position().x() ? 1.0 : -1.0;
                pushX += sign * (overlapX + EPSILON);
            } else {
                double sign = entity.position().z() >= other.position().z() ? 1.0 : -1.0;
                pushZ += sign * (overlapZ + EPSILON);
            }
            box = new Aabb(
                    box.minX() + pushX, box.minY(), box.minZ() + pushZ,
                    box.maxX() + pushX, box.maxY(), box.maxZ() + pushZ);
        }
        if (pushX != 0.0 || pushZ != 0.0) {
            boolean wasOnGround = entity.isOnGround();
            Vec3 applied = EntityPhysics.move(world, entity, new Vec3(pushX, 0.0, pushZ));
            entity.setOnGround(wasOnGround);
            return applied;
        }
        return Vec3.ZERO;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
