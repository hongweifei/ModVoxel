package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.gameplay.MobEffectBehavior;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 生命周期和刻调度对实体的状态影响。
 *
 * <p>将效果应用于已有效果的实体时的堆叠规则：</p>
 * <ul>
 * <li>没有现有实例：新实例从经过的刻 0 开始并运行 {@code onApplied}。</li>
 * <li>更高的传入放大器：实例被新的放大器替换，并带有 elapsed 0 和传入持续时间；环境标志和粒子标志相结合；{@code onApplied} 再次运行。</li>
 * <li>相同或较低的传入放大器：现有放大器和已过的刻保持不变，持续时间变为新旧放大器中较大的一个；环境和粒子标志仅被添加，从未被清除。{@code onApplied} 不再被调用。</li>
 * </ul>
 *
 * <p>在世界刻期间，每个活动效果实例在其剩余持续时间递减且其已用刻计数器递增之前接收 {@code onTick}。达到零持续时间的实例将在回调和 {@code onRemoved} 运行后被删除。效果被清除，因为实体死亡不会触发 {@code onRemoved}。</p>
 */
public final class EffectRuntime {

    private EffectRuntime() {
    }

    /**
     * 应用或刷新效果。
     *
     * @return true 如果实体还活着并且效果现在存在
     */
    public static boolean apply(
            World world,
            Entity target,
            MobEffect effect,
            int durationTicks,
            int amplifier,
            boolean ambient,
            boolean showParticles) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(effect, "effect");
        if (target.isDead()) {
            return false;
        }
        MobEffectInstance incoming = new MobEffectInstance(
                effect, durationTicks, 0, amplifier, ambient, showParticles);
        MobEffectInstance existing = target.effectInstance(effect);
        MobEffectInstance next;
        boolean notifyApplied = false;
        if (existing == null) {
            next = incoming;
            notifyApplied = true;
        } else if (incoming.amplifier() > existing.amplifier()) {
            next = new MobEffectInstance(
                    effect,
                    incoming.durationTicks(),
                    0,
                    incoming.amplifier(),
                    existing.ambient() || incoming.ambient(),
                    existing.showParticles() || incoming.showParticles());
            notifyApplied = true;
        } else {
            next = existing.withDuration(Math.max(existing.durationTicks(), incoming.durationTicks()))
                    .withFlags(
                            existing.ambient() || incoming.ambient(),
                            existing.showParticles() || incoming.showParticles());
        }
        target.putEffectInstance(next);
        if (notifyApplied) {
            effect.behavior().onApplied(new EngineMobEffectContext(world, target, next, world.currentTick()));
        }
        return true;
    }

    /** 应用具有可见粒子且没有环境标志的效果。 */
    public static boolean apply(World world, Entity target, MobEffect effect, int durationTicks, int amplifier) {
        return apply(world, target, effect, durationTicks, amplifier, false, true);
    }

    /** 移除效果，当它存在时触发 {@code onRemoved}。 */
    public static boolean remove(World world, Entity target, MobEffect effect) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(effect, "effect");
        MobEffectInstance removed = target.removeEffectInstance(effect);
        if (removed == null) {
            return false;
        }
        if (!target.isDead()) {
            effect.behavior().onRemoved(new EngineMobEffectContext(world, target, removed, world.currentTick()));
        }
        return true;
    }

    /** 恢复持久实例而不触发生命周期回调。 */
    public static void restore(Entity target, MobEffectInstance instance) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(instance, "instance");
        target.putEffectInstance(instance);
    }

    static void tickEntity(World world, Entity entity, long currentTick) {
        Map<MobEffect, MobEffectInstance> active = entity.effectInstances();
        if (active.isEmpty()) {
            return;
        }
        List<MobEffectInstance> snapshot = new ArrayList<>(active.values());
        for (MobEffectInstance snapshotInstance : snapshot) {
            if (entity.isDead()) {
                return;
            }
            MobEffectInstance current = entity.effectInstance(snapshotInstance.effect());
            if (current == null) {
                continue;
            }
            MobEffectBehavior behavior = current.effect().behavior();
            behavior.onTick(new EngineMobEffectContext(world, entity, current, currentTick));
            if (entity.isDead()) {
                return;
            }
            current = entity.effectInstance(current.effect());
            if (current == null) {
                continue;
            }
            int nextDuration = current.durationTicks() - 1;
            int nextElapsed = current.elapsedTicks() + 1;
            if (nextDuration <= 0) {
                entity.removeEffectInstance(current.effect());
                behavior.onRemoved(new EngineMobEffectContext(world, entity, current, currentTick));
            } else {
                entity.putEffectInstance(new MobEffectInstance(
                        current.effect(),
                        nextDuration,
                        nextElapsed,
                        current.amplifier(),
                        current.ambient(),
                        current.showParticles()));
            }
        }
    }
}
