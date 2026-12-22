package dev.modvoxel.engine.entity.vehicle;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.EntityInventoryHolder;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.entity.animal.TameableEntity;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 马、驴、骡、羊驼的坐骑运行时：鞍/箱子/马铠槽位、乘客控制、跳跃和库存掉落。
 */
public class MountEntity extends TameableEntity implements EntityInventoryHolder {

    public static final String KEY_SADDLED = "saddled";
    public static final String KEY_CHESTED = "chested";
    public static final int MOUNT_SLOTS = 15;

    private final String variant;
    private final Inventory inventory;
    private float forwardInput;
    private float strafeInput;
    private boolean jumping;

    public MountEntity(int id, EntityType type, Vec3 position, String variant) {
        super(id, type, position);
        this.variant = variant == null ? "horse" : variant;
        this.inventory = canStoreChest() ? new Inventory(MOUNT_SLOTS) : null;
        if (data(KEY_SADDLED).isEmpty()) {
            putBoolean(KEY_SADDLED, false);
        }
        if (data(KEY_CHESTED).isEmpty()) {
            putBoolean(KEY_CHESTED, false);
        }
    }

    public String mountKind() {
        return variant;
    }

    public boolean canBeSaddled() {
        return switch (mountKind()) {
            case "horse", "donkey", "mule", "llama", "trader_llama" -> true;
            default -> false;
        };
    }

    public boolean canStoreChest() {
        return switch (mountKind()) {
            case "donkey", "mule", "llama", "trader_llama" -> true;
            default -> false;
        };
    }

    public boolean isSaddled() {
        return getBoolean(KEY_SADDLED, false);
    }

    public boolean setSaddled(boolean saddled) {
        if (saddled && !canBeSaddled()) {
            return false;
        }
        boolean changed = isSaddled() != saddled;
        putBoolean(KEY_SADDLED, saddled);
        return changed;
    }

    public boolean hasChest() {
        return getBoolean(KEY_CHESTED, false);
    }

    public boolean setChested(boolean chested) {
        if (chested && !canStoreChest()) {
            return false;
        }
        boolean changed = hasChest() != chested;
        putBoolean(KEY_CHESTED, chested);
        return changed;
    }

    public ItemStack armor() {
        return equipment(EquipmentSlot.CHEST);
    }

    public boolean setArmor(ItemStack stack) {
        ItemStack previous = armor();
        if (stack.equals(previous)) {
            return false;
        }
        setEquipment(EquipmentSlot.CHEST, stack);
        return true;
    }

    @Override
    public Inventory inventory() {
        return hasChest() ? inventory : null;
    }

    @Override
    public int maxPassengers() {
        return 1;
    }

    @Override
    public Vec3 seatPosition(World world, int seatIndex) {
        Objects.requireNonNull(world, "world");
        if (seatIndex != 0) {
            throw new IllegalArgumentException("Mount has exactly one seat");
        }
        return position().add(0.0, type().settings().height() * 0.62, 0.0);
    }

    @Override
    public void control(float forward, float strafe, boolean jumping) {
        if (!Float.isFinite(forward) || !Float.isFinite(strafe)) {
            throw new IllegalArgumentException("Vehicle control must be finite");
        }
        this.forwardInput = Math.max(-1.0f, Math.min(1.0f, forward));
        this.strafeInput = Math.max(-1.0f, Math.min(1.0f, strafe));
        this.jumping = jumping;
    }

    @Override
    protected void tickBehavior(World world, long currentTick) {
        if (isSitting()) {
            setVelocity(Vec3.ZERO);
            return;
        }
        if (isSaddled() && !passengers().isEmpty()) {
            tickControlled(world);
            return;
        }
        super.tickBehavior(world, currentTick);
    }

    private void tickControlled(World world) {
        boolean inWater = EntityPhysics.isInLiquid(world, this);
        Vec3 velocity = velocity();
        double vx = velocity.x() * 0.86;
        double vz = velocity.z() * 0.86;
        double vy = inWater ? velocity.y() * 0.7 + 0.02 : velocity.y() - 0.08;
        double speed = Math.max(0.08, type().settings().movementSpeed() * 1.55);
        double radians = Math.toRadians(yaw());
        double sin = Math.sin(radians);
        double cos = Math.cos(radians);
        vx += (forwardInput * sin + strafeInput * cos) * speed * 0.35;
        vz += (forwardInput * cos - strafeInput * sin) * speed * 0.35;
        if (jumping && isOnGround()) {
            vy = 0.46;
            jumping = false;
        }
        Vec3 applied = EntityPhysics.move(world, this, new Vec3(vx, vy, vz));
        if (isOnGround()) {
            vx = applied.x() * 0.8;
            vz = applied.z() * 0.8;
            vy = Math.min(0.0, applied.y());
        } else {
            vx = applied.x();
            vz = applied.z();
            vy = Math.abs(applied.y() - vy) > 1.0e-9 ? 0.0 : applied.y();
        }
        setVelocity(new Vec3(vx, vy, vz));
        for (var passenger : passengers()) {
            passenger.setPosition(seatPosition(world, 0));
            passenger.setVelocity(velocity());
        }
    }

    @Override
    public void onEntityRemoved(World world) {
        super.onEntityRemoved(world);
        VehicleSupport.dropInventory(world, position(), hasChest() ? inventory : null);
    }
}
