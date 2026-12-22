package dev.modvoxel.network.client;

import dev.modvoxel.api.math.BlockPos;

import java.util.Objects;

/**
 * 客户端可见活动袭击快照的只读投影。
 */
public record RaidState(
        long raidId,
        BlockPos center,
        int badOmenLevel,
        int currentWave,
        int totalWaves,
        String status,
        int raidersAlive,
        int defendersAlive,
        double totalHealth,
        long durationTicks,
        double radius) {

    public RaidState {
        if (raidId <= 0L) {
            throw new IllegalArgumentException("raidId must be positive");
        }
        Objects.requireNonNull(center, "center");
        if (badOmenLevel < 1 || badOmenLevel > 5 || totalWaves < 1 || currentWave < 1
                || currentWave > totalWaves) {
            throw new IllegalArgumentException("Invalid raid wave or omen level");
        }
        Objects.requireNonNull(status, "status");
        if (raidersAlive < 0 || defendersAlive < 0 || !Double.isFinite(totalHealth)
                || totalHealth < 0.0 || durationTicks < 0L || !Double.isFinite(radius)
                || radius <= 0.0) {
            throw new IllegalArgumentException("Invalid raid metrics");
        }
    }
}
