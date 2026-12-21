package dev.modvoxel.client.target;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityTargetingTest {

    @Test
    void raycastSelectsNearestEntityDeterministicallyAndIgnoresDeadTargets() {
        TestWorld fixture = TestWorld.create();
        World world = fixture.newWorld();
        Entity near = new Entity(5, fixture.driftCubeType, new Vec3(3.5, 1.0, 1.5));
        Entity far = new Entity(3, fixture.driftCubeType, new Vec3(6.5, 1.0, 1.5));
        world.addEntity(near);
        world.addEntity(far);
        EntityTargeting.EntityHit hit = EntityTargeting.raycast(
                world, new Vec3(0.5, 1.4, 1.5), new Vec3(1.0, 0.0, 0.0), 20.0).orElseThrow();
        assertEquals(near.id(), hit.entity().id());
        assertTrue(hit.distance() > 2.0 && hit.distance() < 3.5);

        near.markDead();
        EntityTargeting.EntityHit next = EntityTargeting.raycast(
                world, new Vec3(0.5, 1.4, 1.5), new Vec3(1.0, 0.0, 0.0), 20.0).orElseThrow();
        assertEquals(far.id(), next.entity().id());
    }
}
