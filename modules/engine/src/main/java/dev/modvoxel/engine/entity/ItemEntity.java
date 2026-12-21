package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 物品实体作为物理驱动堆栈落入世界。年龄每刻前进，拾取延迟会阻止立即收集，而 {@link ItemDrops#DESPAWN_AGE_TICKS} 会删除古老的实体。物理学使用与其他实体相同的扫掠碰撞。
 */
public final class ItemEntity extends Entity {

    private static final double GRAVITY = 0.04;
    private static final double DRAG = 0.98;
    private static final double GROUND_FRICTION = 0.6;
    private static final double EPSILON = 1.0e-9;

    private ItemStack stack;
    private int age;
    private int pickupDelay;

    public ItemEntity(int id, EntityType type, Vec3 position, ItemStack stack) {
        this(id, type, position, stack, 0);
    }

    public ItemEntity(
            int id,
            EntityType type,
            Vec3 position,
            ItemStack stack,
            int pickupDelayTicks) {
        super(id, type, position);
        this.stack = validateStack(stack);
        if (pickupDelayTicks < 0) {
            throw new IllegalArgumentException("pickupDelayTicks must be non-negative");
        }
        this.pickupDelay = pickupDelayTicks;
    }

    private static ItemStack validateStack(ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            throw new IllegalArgumentException("ItemEntity stack must not be empty");
        }
        return stack;
    }

    public ItemStack stack() {
        return stack;
    }

    /** 替换持有的堆栈；空堆栈会被拒绝，因此调用者会删除实体。 */
    public void setStack(ItemStack stack) {
        this.stack = validateStack(stack);
    }

    public int age() {
        return age;
    }

    public void setAge(int age) {
        if (age < 0) {
            throw new IllegalArgumentException("ItemEntity age must be non-negative");
        }
        this.age = age;
    }

    public int pickupDelay() {
        return pickupDelay;
    }

    public void setPickupDelay(int pickupDelayTicks) {
        if (pickupDelayTicks < 0) {
            throw new IllegalArgumentException("pickupDelay must be non-negative");
        }
        this.pickupDelay = pickupDelayTicks;
    }

    public boolean canBePickedUp() {
        return pickupDelay <= 0 && !isDead();
    }

    @Override
    protected boolean ticksSurvival() {
        return false;
    }

    @Override
    protected void tickBehavior(World world, long currentTick) {
        if (pickupDelay > 0) {
            pickupDelay--;
        }
        age++;
        if (age > ItemDrops.DESPAWN_AGE_TICKS) {
            world.removeEntity(id());
            return;
        }
        Vec3 velocity = velocity();
        FluidContact contact = EntityPhysics.liquidContact(world, this);
        double drag = DRAG;
        double gravity = GRAVITY;
        double buoyancy = 0.0;
        if (contact.touching() && contact.fluid().isPresent()) {
            FluidSettings settings = contact.fluidState().settings();
            drag = settings.drag();
            gravity = GRAVITY * settings.gravityFactor();
            buoyancy = settings.buoyancy();
        }
        double velocityX = velocity.x() * drag;
        double velocityZ = velocity.z() * drag;
        double velocityY = (velocity.y() - gravity) * drag + buoyancy;
        Vec3 desired = new Vec3(velocityX, velocityY, velocityZ);
        Vec3 applied = EntityPhysics.move(world, this, desired);
        double nextX = Math.abs(applied.x() - desired.x()) > EPSILON ? 0.0 : applied.x();
        double nextY = Math.abs(applied.y() - desired.y()) > EPSILON ? 0.0 : applied.y();
        double nextZ = Math.abs(applied.z() - desired.z()) > EPSILON ? 0.0 : applied.z();
        if (isOnGround()) {
            double friction = Math.max(0.3, Math.min(0.98, EntityPhysics.groundSlipperiness(world, this)));
            nextX *= friction;
            nextZ *= friction;
            if (Math.abs(nextX) < 1.0e-4) {
                nextX = 0.0;
            }
            if (Math.abs(nextZ) < 1.0e-4) {
                nextZ = 0.0;
            }
            double bounce = desired.y() < 0.0 ? EntityPhysics.bounceBelow(world, this) : 0.0;
            if (bounce > 0.0) {
                nextY = -desired.y() * bounce;
            }
        }
        setVelocity(new Vec3(nextX, nextY, nextZ));
    }
}
