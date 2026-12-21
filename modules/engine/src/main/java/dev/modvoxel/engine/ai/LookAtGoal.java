package dev.modvoxel.engine.ai;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;

import java.util.Objects;

/**
 * 让实体在可见范围内看向当前目标（或最近匹配实体）的目标；仅改变朝向，不移动实体。
 */
public final class LookAtGoal implements Goal {

    private final int priority;
    private final double range;
    private final java.util.function.Predicate<Entity> candidateFilter;
    private int targetId = -1;

    public LookAtGoal(int priority, double range) {
        this(priority, range, entity -> true);
    }

    public LookAtGoal(int priority, double range, java.util.function.Predicate<Entity> candidateFilter) {
        if (!Double.isFinite(range) || range <= 0.0) {
            throw new IllegalArgumentException("Look range must be finite and positive");
        }
        this.priority = priority;
        this.range = range;
        this.candidateFilter = Objects.requireNonNull(candidateFilter, "candidateFilter");
    }

    @Override
    public int priority() {
        return priority;
    }

    @Override
    public boolean canStart(AiContext context) {
        return findLookTarget(context) != null;
    }

    @Override
    public void start(AiContext context) {
        Entity target = context.targetOrNull();
        if (target == null) {
            target = findLookTarget(context);
        }
        targetId = target == null ? -1 : target.id();
    }

    @Override
    public boolean shouldContinue(AiContext context) {
        Entity target = resolve(context);
        return target != null && context.entity().position().distanceTo(target.position()) <= range;
    }

    @Override
    public void tick(AiContext context) {
        Entity target = resolve(context);
        if (target == null) {
            return;
        }
        Entity entity = context.entity();
        Vec3 from = entity.position().add(0.0, entity.type().settings().height() * 0.85, 0.0);
        Vec3 to = target.position().add(0.0, target.type().settings().height() * 0.85, 0.0);
        Vec3 delta = to.subtract(from);
        double horizontal = Math.sqrt(delta.x() * delta.x() + delta.z() * delta.z());
        if (horizontal > 1.0e-6) {
            entity.setYaw((float) Math.toDegrees(Math.atan2(-delta.x(), delta.z())));
        }
        entity.setPitch((float) Math.max(-30.0, Math.min(30.0,
                Math.toDegrees(-Math.atan2(delta.y(), Math.max(horizontal, 1.0e-6))))));
    }

    @Override
    public void stop(AiContext context) {
        targetId = -1;
    }

    private Entity resolve(AiContext context) {
        if (targetId < 0) {
            Entity target = context.targetOrNull();
            return target == null ? null : target;
        }
        Entity target = context.world().entityOrNull(targetId);
        return target != null && target.isAlive() ? target : null;
    }

    private Entity findLookTarget(AiContext context) {
        Entity self = context.entity();
        Entity explicit = context.targetOrNull();
        if (explicit != null && explicit.isAlive()
                && self.position().distanceTo(explicit.position()) <= range) {
            return explicit;
        }
        Entity best = null;
        double bestDistance = range * range;
        int entityCount = context.world().entityCount();
        for (int index = 0; index < entityCount; index++) {
            Entity candidate = context.world().entityAt(index);
            if (candidate == self || candidate.id() == self.id() || candidate.isDead()
                    || !candidateFilter.test(candidate)) {
                continue;
            }
            double distanceSquared = self.position().distanceTo(candidate.position());
            distanceSquared *= distanceSquared;
            if (distanceSquared <= bestDistance
                    && (best == null || distanceSquared < bestDistance
                    || (distanceSquared == bestDistance && candidate.id() < best.id()))) {
                best = candidate;
                bestDistance = distanceSquared;
            }
        }
        return best;
    }
}
