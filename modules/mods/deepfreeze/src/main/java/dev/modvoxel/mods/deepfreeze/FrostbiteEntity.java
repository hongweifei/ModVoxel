package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;

/**
 * 冻伤生物实体携带其远程目标使用的运行时冰球弹药计数器。
 */
public final class FrostbiteEntity extends Entity {

    private int iceBalls;

    FrostbiteEntity(int id, EntityType type, Vec3 position, int iceBalls) {
        super(id, type, position);
        if (iceBalls < 0) {
            throw new IllegalArgumentException("iceBalls must be non-negative");
        }
        this.iceBalls = iceBalls;
    }

    public int iceBalls() {
        return iceBalls;
    }

    public boolean hasIceBall() {
        return iceBalls > 0;
    }

    public boolean consumeIceBall() {
        if (iceBalls <= 0) {
            return false;
        }
        iceBalls--;
        return true;
    }

    public void addIceBalls(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount must be non-negative");
        }
        iceBalls = Math.addExact(iceBalls, amount);
    }
}
