package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 每件装备的护甲都会发射一次，以减轻传入的伤害，然后再扣除其耐久度。可取消以节省该部分；耐久伤害可以调整。
 */
public final class ArmorDamageEvent extends Event {

    private final World world;
    private final Entity entity;
    private final EquipmentSlot slot;
    private final ItemStack armor;
    private final double incomingDamage;
    private int durabilityDamage;

    public ArmorDamageEvent(
            World world,
            Entity entity,
            EquipmentSlot slot,
            ItemStack armor,
            double incomingDamage,
            int durabilityDamage) {
        super(true);
        this.world = Objects.requireNonNull(world, "world");
        this.entity = Objects.requireNonNull(entity, "entity");
        this.slot = Objects.requireNonNull(slot, "slot");
        this.armor = Objects.requireNonNull(armor, "armor");
        if (!Double.isFinite(incomingDamage) || incomingDamage < 0.0) {
            throw new IllegalArgumentException("incomingDamage must be finite and non-negative");
        }
        if (durabilityDamage < 0) {
            throw new IllegalArgumentException("durabilityDamage must be non-negative");
        }
        this.incomingDamage = incomingDamage;
        this.durabilityDamage = durabilityDamage;
    }

    public World world() {
        return world;
    }

    public Entity entity() {
        return entity;
    }

    public EquipmentSlot slot() {
        return slot;
    }

    public ItemStack armor() {
        return armor;
    }

    public double incomingDamage() {
        return incomingDamage;
    }

    public int durabilityDamage() {
        return durabilityDamage;
    }

    public void setDurabilityDamage(int durabilityDamage) {
        if (durabilityDamage < 0) {
            throw new IllegalArgumentException("durabilityDamage must be non-negative");
        }
        this.durabilityDamage = durabilityDamage;
    }
}
