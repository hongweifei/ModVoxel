package dev.modvoxel.engine.entity.vehicle;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityInventoryHolder;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 船/运输船运行时：两个座位、水面浮力与阻力、陆上摩擦、乘客控制、箱子库存和移除掉落。
 */
public final class BoatEntity extends Entity implements EntityInventoryHolder {

    public static final int SLOTS = 2;
    public static final int CHEST_SLOTS = 27;

    private final Inventory inventory;
    private final boolean chest;
    private float forwardInput;
    private float strafeInput;
    private boolean jumping;

    public BoatEntity(int id, EntityType type, Vec3 position) {
        this(id, type, position, false);
    }

    public BoatEntity(int id, EntityType type, Vec3 position, boolean chest) {
        super(id, type, position);
        this.chest = chest;
        this.inventory = chest ? new Inventory(CHEST_SLOTS) : null;
    }

    public boolean isChestBoat() {
        return chest;
    }

    @Override
    public Inventory inventory() {
        return inventory;
    }

    @Override
    public int maxPassengers() {
        return SLOTS;
    }

    @Override
    public Vec3 seatPosition(World world, int seatIndex) {
        Objects.requireNonNull(world, "world");
        if (seatIndex < 0 || seatIndex >= SLOTS) {
            throw new IllegalArgumentException("Seat index outside [0, 2)");
        }
        return VehicleSupport.seatOffset(position(), yaw(),
                seatIndex == 0 ? 0.18 : -0.18, 0.0, 0.18);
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
        boolean inWater = EntityPhysics.isInLiquid(world, this);
        Vec3 velocity = velocity();
        double vx = velocity.x() * (inWater ? 0.82 : 0.94);
        double vz = velocity.z() * (inWater ? 0.82 : 0.94);
        double vy = velocity.y();
        if (inWater) {
            vy = vy * 0.72 + 0.025;
        } else {
            vy -= 0.08;
        }
        double radians = Math.toRadians(yaw());
        double sin = Math.sin(radians);
        double cos = Math.cos(radians);
        double acceleration = inWater ? 0.035 : 0.018;
        vx += (forwardInput * sin + strafeInput * cos) * acceleration;
        vz += (forwardInput * cos - strafeInput * sin) * acceleration;
        if (inWater && jumping) {
            vy += 0.06;
        }
        Vec3 applied = EntityPhysics.move(world, this, new Vec3(vx, vy, vz));
        if (isOnGround()) {
            vx = applied.x() * 0.80;
            vz = applied.z() * 0.80;
            vy = Math.min(0.0, applied.y());
        } else {
            vx = applied.x();
            vz = applied.z();
            vy = Math.abs(applied.y() - vy) > 1.0e-9 ? 0.0 : applied.y();
        }
        setVelocity(new Vec3(vx, vy, vz));
        updatePassengerPositions(world);
    }

    @Override
    public void onEntityRemoved(World world) {
        super.onEntityRemoved(world);
        VehicleSupport.dropInventory(world, position(), inventory);
    }

    private void updatePassengerPositions(World world) {
        for (Entity passenger : passengers()) {
            passenger.setPosition(seatPosition(world, passengers().indexOf(passenger)));
            passenger.setVelocity(velocity());
        }
    }
}
