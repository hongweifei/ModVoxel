package dev.modvoxel.client.effect;

import dev.modvoxel.api.math.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParticleSystemTest {

    private static void populate(ParticleSystem system) {
        system.spawnBlockDebris(new Vec3(1.5, 2.5, 3.5), null, 1.0f);
        system.spawnPlacePuff(new Vec3(2.5, 1.0, 2.5), 0xCCDDEE);
        system.spawnFootstepDust(new Vec3(0.5, 1.0, 0.5), 0x9A958A, true);
        system.spawnLandDust(new Vec3(0.5, 1.0, 0.5), 4.0f, 0x9A958A);
        system.spawnPickupSparkle(new Vec3(3.5, 1.5, 3.5), 0xFFD966);
    }

    @Test
    void simulationIsDeterministicIntegratesForcesEnforcesCapAndValidatesBursts() {
        deterministicSeedProducesIdenticalParticlesAndUpdates();
        integratesGravityDragAndLifetime();
        enforcesFixedCapAndClears();
        burstHelpersRespectCapsAndValidateInputs();
    }

    private void deterministicSeedProducesIdenticalParticlesAndUpdates() {
        ParticleSystem first = new ParticleSystem(1234L);
        ParticleSystem second = new ParticleSystem(1234L);
        ParticleSystem other = new ParticleSystem(4321L);
        populate(first);
        populate(second);
        populate(other);
        assertEquals(first.count(), second.count());
        assertTrue(first.count() > 40);
        assertFalse(sameState(first, other), "different seeds should produce different bursts");
        for (int frame = 0; frame < 30; frame++) {
            first.update(1.0f / 60.0f, null);
            second.update(1.0f / 60.0f, null);
            other.update(1.0f / 60.0f, null);
            assertTrue(sameState(first, second), "deterministic frame " + frame);
        }
        assertEquals(first.count(), second.count());
        assertEquals(0, first.update(5.0f, null));
    }

    private static boolean sameState(ParticleSystem first, ParticleSystem second) {
        if (first.count() != second.count()) {
            return false;
        }
        for (int index = 0; index < first.count(); index++) {
            if (Double.compare(first.x(index), second.x(index)) != 0
                    || Double.compare(first.y(index), second.y(index)) != 0
                    || Double.compare(first.z(index), second.z(index)) != 0
                    || Double.compare(first.velocityX(index), second.velocityX(index)) != 0
                    || Double.compare(first.velocityY(index), second.velocityY(index)) != 0
                    || Double.compare(first.velocityZ(index), second.velocityZ(index)) != 0
                    || Float.compare(first.age(index), second.age(index)) != 0
                    || Float.compare(first.life(index), second.life(index)) != 0
                    || Float.compare(first.size(index), second.size(index)) != 0
                    || first.colorRgb(index) != second.colorRgb(index)) {
                return false;
            }
        }
        return true;
    }

    private void integratesGravityDragAndLifetime() {
        ParticleSystem system = new ParticleSystem(1L);
        assertTrue(system.spawnTyped(new Vec3(0, 10, 0), new Vec3(2, 4, 0),
                1.0f, 0.1f, 0xFF0000, 10.0f, 0.5f,
                ParticleSystem.ParticleType.DUST, null, false, 0.0f, 1.0f));
        assertEquals(1, system.count());
        system.update(0.5f, null);
        assertEquals(0.5f, system.age(0), 1.0e-6f);
        assertEquals(0.5f, system.remaining(0), 1.0e-6f);
        assertEquals(0.75, system.x(0), 1.0e-6);
        assertEquals(9.625, system.y(0), 1.0e-6);
        assertEquals(1.5, system.velocityX(0), 1.0e-6);
        assertEquals(-0.75, system.velocityY(0), 1.0e-6);
        assertEquals(0, system.update(0.6f, null));
        assertTrue(system.isEmpty());
        assertTrue(system.count() == 0);
        assertEquals(0, new ParticleSystem(2L).update(0.0f, null));
    }

    private void enforcesFixedCapAndClears() {
        ParticleSystem system = new ParticleSystem(5L);
        int accepted = 0;
        for (int index = 0; index < ParticleSystem.MAX_PARTICLES + 20; index++) {
            if (system.spawnTyped(new Vec3(index, 0, 0), new Vec3(0, 1, 0),
                    1.0f, 0.1f, 0xFFFFFF, 1.0f, 0.1f,
                    ParticleSystem.ParticleType.DUST, null, false, 0.0f, 1.0f)) {
                accepted++;
            }
        }
        assertEquals(ParticleSystem.MAX_PARTICLES, accepted);
        assertEquals(ParticleSystem.MAX_PARTICLES, system.count());
        assertFalse(system.spawnTyped(Vec3.ZERO, Vec3.ZERO, 1.0f, 0.1f, 0xFFFFFF, 0.0f, 0.0f,
                ParticleSystem.ParticleType.DUST, null, false, 0.0f, 1.0f));
        system.clear();
        assertEquals(0, system.count());
        assertTrue(system.isEmpty());
    }

    private void burstHelpersRespectCapsAndValidateInputs() {
        ParticleSystem system = new ParticleSystem(9L);
        assertEquals(18, system.spawnBlockDebris(Vec3.ZERO, null, 1.25f));
        assertEquals(8, system.spawnPlacePuff(Vec3.ZERO, 0xFFFFFF));
        assertEquals(10, system.spawnPickupSparkle(Vec3.ZERO, 0xFFFF00));
        assertTrue(system.spawnLandDust(Vec3.ZERO, 4.0f, 0xAAAAAA) > 0);
        assertTrue(system.spawnFootstepDust(Vec3.ZERO, 0xAAAAAA, true) > 0);
        ParticleSystem capped = new ParticleSystem(3L);
        assertEquals(ParticleSystem.MAX_PARTICLES,
                capped.spawnAmbientSnow(Vec3.ZERO, null, ParticleSystem.MAX_PARTICLES + 100));
        assertEquals(ParticleSystem.MAX_PARTICLES, capped.count());
        assertThrows(IllegalArgumentException.class, () -> system.update(-1.0f, null));
        assertThrows(IllegalArgumentException.class,
                () -> system.spawnTyped(Vec3.ZERO, Vec3.ZERO, 0.0f, 1.0f, 0xFFFFFF, 0.0f, 0.0f,
                        ParticleSystem.ParticleType.DUST, null, false, 0.0f, 1.0f));
        assertThrows(IllegalArgumentException.class,
                () -> system.spawnTyped(Vec3.ZERO, Vec3.ZERO, 1.0f, 0.1f, 0x1000000, 0.0f, 0.0f,
                        ParticleSystem.ParticleType.DUST, null, false, 0.0f, 1.0f));
        assertThrows(IllegalArgumentException.class,
                () -> system.spawnBlockDebris(Vec3.ZERO, null, -1.0f));
        assertThrows(IllegalArgumentException.class,
                () -> system.spawnAmbientSnow(Vec3.ZERO, null, -1));
    }
}
