package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.MobEffect;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 一个 {@link Entity} 的活动状态效果存储和生命周期原语。
 *
 * <p>发动机内部和世界螺纹限制。{@link EffectRuntime} 拥有 apply/刻/restore 策略；该存储保持插入顺序并公开不可变的快照。</p>
 */
final class EntityEffectStore {

    private final Map<MobEffect, MobEffectInstance> effects = new LinkedHashMap<>();

    List<MobEffectInstance> snapshot() {
        return List.copyOf(effects.values());
    }

    boolean has(MobEffect effect) {
        Objects.requireNonNull(effect, "effect");
        return effects.containsKey(effect);
    }

    Optional<MobEffectInstance> find(MobEffect effect) {
        Objects.requireNonNull(effect, "effect");
        return Optional.ofNullable(effects.get(effect));
    }

    MobEffectInstance instance(MobEffect effect) {
        return effects.get(effect);
    }

    Map<MobEffect, MobEffectInstance> map() {
        return effects;
    }

    void put(MobEffectInstance instance) {
        Objects.requireNonNull(instance, "instance");
        effects.put(instance.effect(), instance);
    }

    MobEffectInstance remove(MobEffect effect) {
        return effects.remove(effect);
    }

    void clear() {
        effects.clear();
    }
}
