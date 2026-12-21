package dev.modvoxel.engine.entity;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.gameplay.MobEffectContext;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * {@link MobEffectContext} 的引擎实现传递给效果行为回调。
 */
final class EngineMobEffectContext implements MobEffectContext {

    private final World world;
    private final Entity entity;
    private final MobEffectInstance instance;
    private final long currentTick;

    EngineMobEffectContext(World world, Entity entity, MobEffectInstance instance, long currentTick) {
        this.world = Objects.requireNonNull(world, "world");
        this.entity = Objects.requireNonNull(entity, "entity");
        this.instance = Objects.requireNonNull(instance, "instance");
        this.currentTick = currentTick;
    }

    @Override
    public long currentTick() {
        return currentTick;
    }

    @Override
    public int entityId() {
        return entity.id();
    }

    @Override
    public Vec3 position() {
        return entity.position();
    }

    @Override
    public Vec3 velocity() {
        return entity.velocity();
    }

    @Override
    public void setVelocity(Vec3 velocity) {
        entity.setVelocity(velocity);
    }

    @Override
    public void applyKnockback(Vec3 delta) {
        entity.applyKnockback(delta);
    }

    @Override
    public int amplifier() {
        return instance.amplifier();
    }

    @Override
    public int remainingTicks() {
        return instance.durationTicks();
    }

    @Override
    public int elapsedTicks() {
        return instance.elapsedTicks();
    }

    @Override
    public boolean isAlive() {
        return entity.isAlive();
    }

    @Override
    public double health() {
        return entity.health();
    }

    @Override
    public void heal(double amount) {
        if (Double.isFinite(amount) && amount > 0.0 && entity.isAlive()) {
            entity.setHealth(Math.min(entity.maxHealth(), entity.health() + amount));
        }
    }

    @Override
    public void damage(double amount, DamageSource source) {
        Combat.damage(world, entity, source, amount);
    }

    @Override
    public void setVisualFlag(ResourceLocation flag, boolean active) {
        entity.setVisualFlag(flag, active);
    }

    @Override
    public boolean hasVisualFlag(ResourceLocation flag) {
        return entity.hasVisualFlag(flag);
    }

    @Override
    public boolean isEntityTypeTagged(TagKey<EntityType> tag) {
        Objects.requireNonNull(tag, "tag");
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        RegistryKey<EntityType> key = types.keyOf(entity.type()).orElse(null);
        return key != null && world.registries().tags().isTagged(tag, key);
    }
}
