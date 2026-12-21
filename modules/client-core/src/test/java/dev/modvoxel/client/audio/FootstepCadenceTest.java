package dev.modvoxel.client.audio;

import dev.modvoxel.api.sound.AudioSettings;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FootstepCadenceTest {

    private static final double FRAME_SECONDS = 1.0 / 60.0;

    /** 在稳定的水平路径上运行节奏并返回 [帧，x，z] 触发器。 */
    private static List<double[]> simulate(FootstepCadence cadence, double vx, double vz,
            double seconds, boolean sneaking, boolean sprinting) {
        int frames = (int) Math.round(seconds / FRAME_SECONDS);
        double x = 0.0;
        double z = 0.0;
        List<double[]> triggers = new ArrayList<>();
        for (int frame = 0; frame < frames; frame++) {
            if (cadence.update(x, z, true, false, sneaking, sprinting)) {
                triggers.add(new double[] {frame, x, z});
            }
            x += vx * FRAME_SECONDS;
            z += vz * FRAME_SECONDS;
        }
        return triggers;
    }

    private static void assertCadence(List<double[]> triggers, int minimumCount, int maximumCount,
            double minimumInterval, double maximumInterval) {
        assertTrue(triggers.size() >= minimumCount && triggers.size() <= maximumCount,
                "unexpected trigger count: " + triggers.size());
        for (int index = 1; index < triggers.size(); index++) {
            double seconds = (triggers.get(index)[0] - triggers.get(index - 1)[0]) * FRAME_SECONDS;
            assertTrue(seconds >= minimumInterval && seconds <= maximumInterval,
                    "step interval out of range: " + seconds + " s at trigger " + index);
        }
    }

    @Test
    void gaitsUseDistinctStridesAndCadences() {
        walkingUsesNaturalStrideAndInterval();
        sprintingUsesLongerStrideWhileMaintainingCadence();
        sneakingUsesShorterQuietStride();
    }

    @Test
    void movementContextRequiresGroundAndEmitsSinkEvents() {
        stationaryAirborneAndFlyingFramesNeverTrigger();
        diagonalMovementUsesEuclideanHorizontalDistance();
        gameplaySinkEmitsFootstepsAndSuppressesLiquidFloor();
    }

    private void walkingUsesNaturalStrideAndInterval() {
        FootstepCadence cadence = new FootstepCadence();
        List<double[]> triggers = simulate(cadence, 4.3, 0.0, 6.0, false, false);
        assertCadence(triggers, 11, 14, 0.40, 0.50);
        double firstStride = triggers.get(0)[1];
        assertTrue(firstStride >= 1.80 && firstStride <= 2.05,
                "walking step should require about 1.9 blocks, got " + firstStride);
    }

    private void sprintingUsesLongerStrideWhileMaintainingCadence() {
        FootstepCadence walk = new FootstepCadence();
        FootstepCadence sprint = new FootstepCadence();
        List<double[]> walkTriggers = simulate(walk, 4.3, 0.0, 6.0, false, false);
        List<double[]> sprintTriggers = simulate(sprint, 6.2, 0.0, 6.0, false, true);
        assertCadence(sprintTriggers, 11, 14, 0.39, 0.50);
        double sprintStride = sprintTriggers.get(0)[1];
        double walkStride = walkTriggers.get(0)[1];
        assertTrue(sprintStride >= 2.55 && sprintStride <= 2.85,
                "sprint step should require about 2.7 blocks, got " + sprintStride);
        assertTrue(sprintStride > walkStride + 0.5,
                "sprint stride should exceed walking stride: " + sprintStride + " vs " + walkStride);
    }

    private void sneakingUsesShorterQuietStride() {
        FootstepCadence cadence = new FootstepCadence();
        List<double[]> triggers = simulate(cadence, 1.5, 0.0, 6.0, true, false);
        assertCadence(triggers, 5, 8, 0.75, 0.90);
        double firstStride = triggers.get(0)[1];
        assertTrue(firstStride >= 1.15 && firstStride <= 1.35,
                "sneak step should require about 1.25 blocks, got " + firstStride);
    }

    private void stationaryAirborneAndFlyingFramesNeverTrigger() {
        FootstepCadence cadence = new FootstepCadence();
        for (int frame = 0; frame < 300; frame++) {
            assertFalse(cadence.update(5.0, 5.0, true, false, false, false));
        }
        double x = 0.0;
        for (int frame = 0; frame < 300; frame++) {
            x += 0.2;
            assertFalse(cadence.update(x, 0.0, false, false, false, false));
            assertFalse(cadence.update(x, 0.0, true, true, false, false));
        }
        // 传送大小的跳跃会重置步幅，并且永远不会立即成为一步。
        FootstepCadence teleport = new FootstepCadence();
        assertFalse(teleport.update(0.0, 0.0, true, false, false, false));
        assertFalse(teleport.update(50.0, 0.0, true, false, false, false));
        assertFalse(teleport.update(50.1, 0.0, true, false, false, false));
        assertTrue(simulate(teleport, 4.3, 0.0, 0.6, false, false).size() >= 1);
    }

    private void diagonalMovementUsesEuclideanHorizontalDistance() {
        FootstepCadence cadence = new FootstepCadence();
        List<double[]> triggers = simulate(cadence, 3.0, 4.0, 4.0, false, false);
        assertTrue(triggers.size() >= 8 && triggers.size() <= 11,
                "diagonal trigger count: " + triggers.size());
        for (int index = 1; index < triggers.size(); index++) {
            double dx = triggers.get(index)[1] - triggers.get(index - 1)[1];
            double dz = triggers.get(index)[2] - triggers.get(index - 1)[2];
            double distance = Math.sqrt(dx * dx + dz * dz);
            assertTrue(distance >= 1.70 && distance <= 2.10,
                    "diagonal stride distance out of range: " + distance);
        }
    }

    private void gameplaySinkEmitsFootstepsAndSuppressesLiquidFloor() {
        TestWorld fixture = TestWorld.create();
        World dryWorld = fixture.newWorld();
        fixture.fillFloor(dryWorld, 0, 30, 10);
        AudioEngine dryEngine = AudioEngine.headless(new SoundBank(), AudioSettings.DEFAULT);
        GameplaySoundSink drySink = new GameplaySoundSink(dryEngine, dryWorld);
        double x = 2.5;
        for (int frame = 0; frame < 180; frame++) {
            drySink.updatePlayerFootsteps(x, 1.0, 2.5, true, false, false, false);
            x += 4.3 * FRAME_SECONDS;
        }
        dryEngine.mixer().processCommands();
        long drySteps = dryEngine.mixer().stats().totalPlayed();
        assertTrue(drySteps >= 4 && drySteps <= 8,
                "three seconds of walking should emit a handful of steps, got " + drySteps);

        World wetWorld = fixture.newWorld();
        fixture.fillFloor(wetWorld, 0, 30, 10);
        for (int bx = 0; bx <= 30; bx++) {
            for (int bz = 0; bz <= 10; bz++) {
                wetWorld.setBlockState(bx, 1, bz, fixture.water.defaultState());
            }
        }
        AudioEngine wetEngine = AudioEngine.headless(new SoundBank(), AudioSettings.DEFAULT);
        GameplaySoundSink wetSink = new GameplaySoundSink(wetEngine, wetWorld);
        x = 2.5;
        for (int frame = 0; frame < 180; frame++) {
            wetSink.updatePlayerFootsteps(x, 1.0, 2.5, true, false, false, false);
            x += 4.3 * FRAME_SECONDS;
        }
        wetEngine.mixer().processCommands();
        assertEquals(0L, wetEngine.mixer().stats().totalPlayed(),
                "liquid feet must suppress footstep sounds");
    }
}
