package dev.modvoxel.engine.raid;

import dev.modvoxel.api.math.BlockPos;

/**
 * 一次袭击结束后的不可变结果，用于英雄效果、统计和持久化。
 */
public record RaidOutcome(
        long raidId,
        BlockPos center,
        double radius,
        int badOmenLevel,
        boolean victory,
        int wavesCleared,
        int raidersDefeated,
        int defendersLost,
        long durationTicks) {

    public RaidOutcome {
        if (raidId <= 0L) {
            throw new IllegalArgumentException("raidId must be positive");
        }
        if (center == null) {
            throw new IllegalArgumentException("center must not be null");
        }
        if (!Double.isFinite(radius) || radius <= 0.0) {
            throw new IllegalArgumentException("radius must be finite and positive");
        }
        if (badOmenLevel < 1 || badOmenLevel > 5) {
            throw new IllegalArgumentException("badOmenLevel must be in [1, 5]");
        }
        if (wavesCleared < 0 || raidersDefeated < 0 || defendersLost < 0 || durationTicks < 0L) {
            throw new IllegalArgumentException("Raid outcome counters must not be negative");
        }
    }
}
