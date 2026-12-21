package dev.modvoxel.engine.ai;

import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * 选择搜索半径内最近的有效实体作为拥有者的攻击目标。
 *
 * <p>按照世界实体迭代顺序扫描候选；最接近的距离胜利和平局由较低的实体 id 打破。一旦目标被捕获，它就会被保留，直到无效或比遗忘半径更远。</p>
 */
public final class TargetGoal implements Goal {

    private final int priority;
    private final double searchRadius;
    private final double forgetRadius;
    private final Predicate<Entity> validTarget;
    private Entity pendingTarget;

    public TargetGoal(int priority, double searchRadius, Predicate<Entity> validTarget) {
        this(priority, searchRadius, searchRadius * 1.5, validTarget);
    }

    public TargetGoal(int priority, double searchRadius, double forgetRadius, Predicate<Entity> validTarget) {
        if (!Double.isFinite(searchRadius) || searchRadius <= 0.0) {
            throw new IllegalArgumentException("Search radius must be finite and positive");
        }
        if (!Double.isFinite(forgetRadius) || forgetRadius < searchRadius) {
            throw new IllegalArgumentException("Forget radius must be finite and at least the search radius");
        }
        this.priority = priority;
        this.searchRadius = searchRadius;
        this.forgetRadius = forgetRadius;
        this.validTarget = Objects.requireNonNull(validTarget, "validTarget");
    }

    @Override
    public int priority() {
        return priority;
    }

    @Override
    public boolean canStart(AiContext context) {
        Entity found = findNearest(context.world(), context.entity());
        pendingTarget = found;
        return found != null;
    }

    @Override
    public void start(AiContext context) {
        Entity found = pendingTarget != null
                ? pendingTarget
                : findNearest(context.world(), context.entity());
        pendingTarget = null;
        if (found != null) {
            context.entity().setTarget(found);
        }
    }

    @Override
    public boolean shouldContinue(AiContext context) {
        Entity target = context.targetOrNull();
        if (target == null) {
            return false;
        }
        return context.entity().position().distanceTo(target.position()) <= forgetRadius;
    }

    /**
     * 当该目标停止时保留已获得的目标，因此被更高优先级的战斗目标打断不会丢弃该目标。无效目标自然会被 {@link #shouldContinue(AiContext)} 忽略，并在下次激活时替换。
     */
    @Override
    public void stop(AiContext context) {
    }

    private Entity findNearest(World world, Entity self) {
        dev.modvoxel.api.math.Vec3 selfPosition = self.position();
        Entity best = null;
        double bestDistanceSquared = searchRadius * searchRadius;
        int entityCount = world.entityCount();
        for (int index = 0; index < entityCount; index++) {
            Entity candidate = world.entityAt(index);
            if (candidate == self || candidate.id() == self.id() || candidate.isDead()) {
                continue;
            }
            if (!validTarget.test(candidate)) {
                continue;
            }
            double dx = candidate.position().x() - selfPosition.x();
            double dy = candidate.position().y() - selfPosition.y();
            double dz = candidate.position().z() - selfPosition.z();
            double distanceSquared = dx * dx + dy * dy + dz * dz;
            if (distanceSquared > bestDistanceSquared) {
                continue;
            }
            if (best == null || distanceSquared < bestDistanceSquared
                    || (distanceSquared == bestDistanceSquared && candidate.id() < best.id())) {
                best = candidate;
                bestDistanceSquared = distanceSquared;
            }
        }
        return best;
    }
}
