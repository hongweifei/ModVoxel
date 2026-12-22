package dev.modvoxel.engine.entity.vehicle;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityInventoryHolder;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 矿车运行时：普通/箱子/漏斗/动力矿车共享一个实体类，按内容路径配置库存与行为。
 * 支持乘客控制、地面摩擦、流体阻力、箱子库存、漏斗收集以及移除时内容物掉落。
 */
public final class MinecartEntity extends Entity implements EntityInventoryHolder {

    public static final int CHEST_SLOTS = 27;
    public static final int HOPPER_SLOTS = 5;

    private final Inventory inventory;
    private final String variant;
    private float forwardInput;
    private boolean jumping;

    public MinecartEntity(int id, EntityType type, Vec3 position) {
        this(id, type, position, "minecart");
    }

    public MinecartEntity(int id, EntityType type, Vec3 position, String variant) {
        super(id, type, position);
        this.variant = variant == null ? "minecart" : variant;
        int slots = this.variant.equals("chest_minecart") ? CHEST_SLOTS
                : this.variant.equals("hopper_minecart") ? HOPPER_SLOTS : 0;
        this.inventory = slots > 0 ? new Inventory(slots) : null;
    }

    public String variant() {
        return variant;
    }

    @Override
    public Inventory inventory() {
        return inventory;
    }

    @Override
    public int maxPassengers() {
        return 1;
    }

    @Override
    public Vec3 seatPosition(World world, int seatIndex) {
        Objects.requireNonNull(world, "world");
        if (seatIndex != 0) {
            throw new IllegalArgumentException("Minecart has exactly one seat");
        }
        return position().add(0.0, 0.25, 0.0);
    }

    @Override
    public void control(float forward, float strafe, boolean jumping) {
        if (!Float.isFinite(forward) || !Float.isFinite(strafe)) {
            throw new IllegalArgumentException("Vehicle control must be finite");
        }
        this.forwardInput = Math.max(-1.0f, Math.min(1.0f, forward));
        this.jumping = jumping;
    }

    @Override
    protected void tickBehavior(World world, long currentTick) {
        if ("hopper_minecart".equals(variant) && currentTick % 8L == 0L) {
            collectFromAbove(world);
        }
        boolean inWater = EntityPhysics.isInLiquid(world, this);
        Vec3 velocity = velocity();
        double vx = velocity.x() * (inWater ? 0.85 : 0.92);
        double vz = velocity.z() * (inWater ? 0.85 : 0.92);
        double vy = inWater ? velocity.y() * 0.75 + 0.02 : velocity.y() - 0.08;
        double radians = Math.toRadians(yaw());
        double acceleration = inWater ? 0.025 : 0.020;
        vx += forwardInput * Math.sin(radians) * acceleration;
        vz += forwardInput * Math.cos(radians) * acceleration;
        if (jumping && isOnGround()) {
            vy = 0.40;
        }
        Vec3 applied = EntityPhysics.move(world, this, new Vec3(vx, vy, vz));
        if (isOnGround()) {
            vx = applied.x() * 0.82;
            vz = applied.z() * 0.82;
            vy = Math.min(0.0, applied.y());
        } else {
            vx = applied.x();
            vz = applied.z();
            vy = Math.abs(applied.y() - vy) > 1.0e-9 ? 0.0 : applied.y();
        }
        setVelocity(new Vec3(vx, vy, vz));
        for (Entity passenger : passengers()) {
            passenger.setPosition(seatPosition(world, 0));
            passenger.setVelocity(velocity());
        }
    }

    private void collectFromAbove(World world) {
        if (inventory == null) {
            return;
        }
        BlockPos above = new BlockPos(
                (int) Math.floor(position().x()),
                (int) Math.floor(position().y()) + 1,
                (int) Math.floor(position().z()));
        BlockEntity blockEntity = world.getBlockEntity(above).orElse(null);
        if (blockEntity == null || !blockEntity.hasInventory()) {
            return;
        }
        Inventory source = blockEntity.inventoryOrThrow();
        for (int index = 0; index < source.size(); index++) {
            ItemStack stack = source.getStack(index);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remainder = inventory.insert(stack);
            if (!remainder.equals(stack)) {
                source.setStack(index, remainder);
            }
        }
    }

    @Override
    public void onEntityRemoved(World world) {
        super.onEntityRemoved(world);
        VehicleSupport.dropInventory(world, position(), inventory);
    }
}
