package dev.modvoxel.engine.experience;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 经验球实体：携带可合并的经验点数，受重力/阻力运动，超龄后消失。
 *
 * <p>经验值、年龄与拾取延迟通过实体数据键持久化，因此现有 MVXW 实体数据布局可直接
 * 保存和恢复经验球，无需单独的实体种类分支。磁吸与拾取由服务端经验服务或引擎
 * {@link ExperienceOrbs} 助手驱动。</p>
 */
public final class ExperienceOrbEntity extends Entity {

    public static final String KEY_AMOUNT = "xp_amount";
    public static final String KEY_AGE = "xp_age";
    public static final String KEY_PICKUP_DELAY = "xp_pickup_delay";
    public static final int MAX_AMOUNT = 32_767;
    public static final int MAX_AGE_TICKS = 6000;

    private static final double GRAVITY = 0.03;
    private static final double DRAG = 0.98;
    private static final double GROUND_FRICTION = 0.7;

    public ExperienceOrbEntity(int id, EntityType type, Vec3 position) {
        super(id, type, position);
        if (!data(KEY_AMOUNT).isPresent()) {
            putInt(KEY_AMOUNT, 1);
        }
        if (!data(KEY_AGE).isPresent()) {
            putInt(KEY_AGE, 0);
        }
        if (!data(KEY_PICKUP_DELAY).isPresent()) {
            putInt(KEY_PICKUP_DELAY, 0);
        }
    }

    public int amount() {
        return Math.max(1, getInt(KEY_AMOUNT, 1));
    }

    public void setAmount(int amount) {
        if (amount < 1 || amount > MAX_AMOUNT) {
            throw new IllegalArgumentException(
                    "Experience orb amount must be in [1, " + MAX_AMOUNT + "], got " + amount);
        }
        putInt(KEY_AMOUNT, amount);
    }

    public int age() {
        return Math.max(0, getInt(KEY_AGE, 0));
    }

    public int pickupDelay() {
        return Math.max(0, getInt(KEY_PICKUP_DELAY, 0));
    }

    public void setPickupDelay(int ticks) {
        if (ticks < 0) {
            throw new IllegalArgumentException("pickupDelay must not be negative");
        }
        putInt(KEY_PICKUP_DELAY, ticks);
    }

    public boolean canBePickedUp() {
        return pickupDelay() == 0 && !isDead();
    }

    @Override
    protected boolean ticksSurvival() {
        return false;
    }

    @Override
    protected void tickBehavior(World world, long currentTick) {
        int age = age() + 1;
        if (age > MAX_AGE_TICKS) {
            world.removeEntity(id());
            return;
        }
        putInt(KEY_AGE, age);
        int delay = pickupDelay();
        if (delay > 0) {
            putInt(KEY_PICKUP_DELAY, delay - 1);
        }
        Vec3 velocity = velocity();
        double gravity = velocity.y() <= 0.0 ? GRAVITY : 0.01;
        Vec3 desired = new Vec3(
                velocity.x() * DRAG,
                (velocity.y() - gravity) * DRAG,
                velocity.z() * DRAG);
        Vec3 applied = EntityPhysics.move(world, this, desired);
        double nx = Math.abs(applied.x() - desired.x()) > 1.0e-9 ? 0.0 : applied.x();
        double ny = Math.abs(applied.y() - desired.y()) > 1.0e-9 ? 0.0 : applied.y();
        double nz = Math.abs(applied.z() - desired.z()) > 1.0e-9 ? 0.0 : applied.z();
        if (isOnGround()) {
            nx *= GROUND_FRICTION;
            nz *= GROUND_FRICTION;
        }
        setVelocity(new Vec3(nx, ny, nz));
    }
}
