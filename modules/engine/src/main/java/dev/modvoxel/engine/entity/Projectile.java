package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 通用飞行弹丸随着扫掠 AABB 物理运动而移动。
 *
 * <p>每世界刻，射弹对其速度施加重力和阻力，掠过实体（不包括其自身、其所有者和其他射弹）并移动通过 {@link EntityPhysics}，与固体方块相夹。最早的碰撞获胜并打破平局，有利于方块。发布冲击 {@link ProjectileHitEvent} 后，冲击处理程序运行，并且射弹将从世界中移除。达到最大年龄或垂直离开世界可将其移除，而不会影响事件。</p>
 */
public class Projectile extends Entity {

    private static final double EPSILON = 1.0e-9;

    private final ProjectileProperties properties;
    private final int ownerId;
    private final ProjectileImpactHandler impactHandler;
    private int age;

    public Projectile(
            int id,
            EntityType type,
            Vec3 position,
            Vec3 velocity,
            ProjectileProperties properties,
            int ownerId,
            ProjectileImpactHandler impactHandler) {
        super(id, type, position, Objects.requireNonNull(velocity, "velocity"));
        this.properties = Objects.requireNonNull(properties, "properties");
        if (ownerId < -1) {
            throw new IllegalArgumentException("ownerId must be -1 or non-negative");
        }
        this.ownerId = ownerId;
        this.impactHandler = Objects.requireNonNull(impactHandler, "impactHandler");
    }

    public int ownerId() {
        return ownerId;
    }

    public int age() {
        return age;
    }

    public ProjectileProperties properties() {
        return properties;
    }

    @Override
    protected boolean ticksSurvival() {
        return false;
    }

    @Override
    protected void tickBehavior(World world, long currentTick) {
        if (!world.containsY((int) Math.floor(position().y()))) {
            world.removeEntity(id());
            return;
        }
        age++;
        if (age > properties.maxAgeTicks()) {
            world.removeEntity(id());
            return;
        }
        Vec3 current = velocity();
        Vec3 stepped = new Vec3(
                current.x() * properties.drag(),
                current.y() * properties.drag() - properties.gravity(),
                current.z() * properties.drag());
        setVelocity(stepped);
        if (stepped.x() == 0.0 && stepped.y() == 0.0 && stepped.z() == 0.0) {
            return;
        }

        EntityHit entityHit = findEntityHit(world, stepped);
        Vec3 moveDelta = entityHit == null ? stepped : stepped.scale(entityHit.fraction());
        EntityPhysics.MoveResult move = EntityPhysics.moveWithCollision(world, this, moveDelta);
        boolean blockClipped = move.collided()
                && (Math.abs(move.applied().x() - moveDelta.x()) > EPSILON
                || Math.abs(move.applied().y() - moveDelta.y()) > EPSILON
                || Math.abs(move.applied().z() - moveDelta.z()) > EPSILON);
        if (blockClipped) {
            BlockPos blockPos = move.blockHit();
            if (blockPos == null) {
                blockPos = new BlockPos(
                        (int) Math.floor(position().x()),
                        (int) Math.floor(position().y() + boundingBox().height() * 0.5),
                        (int) Math.floor(position().z()));
            }
            impact(world, ProjectileHit.block(blockPos, position()));
            return;
        }
        if (entityHit != null) {
            impact(world, ProjectileHit.entity(entityHit.entity(), position()));
        }
    }

    private void impact(World world, ProjectileHit hit) {
        world.events().post(new ProjectileHitEvent(world, this, hit));
        impactHandler.onImpact(world, this, hit);
        world.removeEntity(id());
    }

    private EntityHit findEntityHit(World world, Vec3 delta) {
        Aabb box = boundingBox();
        double halfWidth = box.width() * 0.5;
        double halfHeight = box.height() * 0.5;
        double centerX = position().x();
        double centerY = position().y() + halfHeight;
        double centerZ = position().z();
        EntityHit best = null;
        for (Entity candidate : world.entities()) {
            if (candidate == this || candidate.id() == id() || candidate.id() == ownerId
                    || candidate.isDead() || candidate instanceof Projectile) {
                continue;
            }
            Aabb target = candidate.boundingBox();
            double t = sweep(
                    centerX, centerY, centerZ,
                    delta.x(), delta.y(), delta.z(),
                    target.minX() - halfWidth, target.minY() - halfHeight, target.minZ() - halfWidth,
                    target.maxX() + halfWidth, target.maxY() + halfHeight, target.maxZ() + halfWidth);
            if (t < 0.0) {
                continue;
            }
            if (best == null || t < best.fraction()
                    || (t == best.fraction() && candidate.id() < best.entity().id())) {
                best = new EntityHit(candidate, t);
            }
        }
        return best;
    }

    /**
     * 从 {@code (x, y, z)} 沿 {@code delta} 扫过包含框的点。
     *
     * @return {@code [0, 1]} 中最早的命中分数，或者当没有命中时为 {@code -1}
     */
    private static double sweep(
            double x, double y, double z,
            double dx, double dy, double dz,
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ) {
        double enter = Double.NEGATIVE_INFINITY;
        double exit = Double.POSITIVE_INFINITY;
        if (Math.abs(dx) < EPSILON) {
            if (x < minX || x > maxX) {
                return -1.0;
            }
        } else {
            double inverse = 1.0 / dx;
            double first = (minX - x) * inverse;
            double second = (maxX - x) * inverse;
            enter = Math.max(enter, Math.min(first, second));
            exit = Math.min(exit, Math.max(first, second));
        }
        if (Math.abs(dy) < EPSILON) {
            if (y < minY || y > maxY) {
                return -1.0;
            }
        } else {
            double inverse = 1.0 / dy;
            double first = (minY - y) * inverse;
            double second = (maxY - y) * inverse;
            enter = Math.max(enter, Math.min(first, second));
            exit = Math.min(exit, Math.max(first, second));
        }
        if (Math.abs(dz) < EPSILON) {
            if (z < minZ || z > maxZ) {
                return -1.0;
            }
        } else {
            double inverse = 1.0 / dz;
            double first = (minZ - z) * inverse;
            double second = (maxZ - z) * inverse;
            enter = Math.max(enter, Math.min(first, second));
            exit = Math.min(exit, Math.max(first, second));
        }
        if (enter > exit || exit < 0.0 || enter > 1.0) {
            return -1.0;
        }
        return Math.max(0.0, enter);
    }

    private record EntityHit(Entity entity, double fraction) {
    }
}
