package dev.modvoxel.client.player;

import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.fluid.FluidEvents;
import dev.modvoxel.engine.fluid.FluidPhysics;
import dev.modvoxel.engine.survival.Survival;
import dev.modvoxel.engine.world.World;

/** 确定性生存时钟、溺水/损坏-流体更新和重生统计。 */
final class PlayerSurvival {
    private static final double SURVIVAL_TICK_SECONDS = 0.05;

    private double accumulator;
    private long ticks;
    private int respawnCount;

    void update(PlayerBody body, float deltaSeconds) {
        accumulator += deltaSeconds;
        while (accumulator + 1.0e-9 >= SURVIVAL_TICK_SECONDS) {
            accumulator -= SURVIVAL_TICK_SECONDS;
            ticks++;
            World world = body.world();
            Entity entity = body.entity();
            if (entity.invulnerabilityTicks() > 0) {
                entity.setInvulnerabilityTicks(entity.invulnerabilityTicks() - 1);
            }
            FluidContact contact = body.fluidContact();
            FluidEvents.update(world, entity, contact);
            body.tickItemUse();
            Survival.tick(world, entity, ticks);
            if (!entity.isDead()) {
                FluidPhysics.updateContact(world, entity, contact, ticks, 1.0);
            }
            if (entity.isDead()) {
                respawnCount++;
                body.respawnAtSpawn();
            }
        }
    }

    int respawnCount() {
        return respawnCount;
    }
}
