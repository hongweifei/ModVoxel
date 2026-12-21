package dev.modvoxel.engine.entity;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在对实体造成伤害之前发射。监听器可以通过 {@link #setAmount(double)} 取消伤害或调整伤害金额。当目标已经死亡、请求的数量为零或目标的无敌窗口吸收命中时，不会触发。
 */
public final class EntityDamageEvent extends Event {

    private final World world;
    private final Entity entity;
    private final dev.modvoxel.api.gameplay.DamageSource source;
    private double amount;

    public EntityDamageEvent(
            World world,
            Entity entity,
            dev.modvoxel.api.gameplay.DamageSource source,
            double amount) {
        super(true);
        this.world = Objects.requireNonNull(world, "world");
        this.entity = Objects.requireNonNull(entity, "entity");
        this.source = Objects.requireNonNull(source, "source");
        this.amount = validateAmount(amount);
    }

    public World world() {
        return world;
    }

    public Entity entity() {
        return entity;
    }

    public dev.modvoxel.api.gameplay.DamageSource source() {
        return source;
    }

    public double amount() {
        return amount;
    }

    /** 替换应用前的伤害量。 */
    public void setAmount(double newAmount) {
        this.amount = validateAmount(newAmount);
    }

    private static double validateAmount(double value) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException("Damage amount must be finite and non-negative");
        }
        return value;
    }
}
