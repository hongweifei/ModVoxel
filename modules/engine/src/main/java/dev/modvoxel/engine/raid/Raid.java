package dev.modvoxel.engine.raid;

import dev.modvoxel.api.math.BlockPos;

import java.util.List;

/**
 * 活动袭击的不可变只读快照。
 *
 * @param id 袭击稳定 id
 * @param center 村庄中心
 * @param badOmenLevel 触发时的不祥之兆等级
 * @param currentWave 当前波次（从 1 开始）
 * @param totalWaves 总波次数
 * @param status 当前状态
 * @param raidersAlive 当前活动灾厄村民数量
 * @param defendersAlive 半径内仍存活的受保护防守方数量
 * @param totalHealth 当前活动灾厄村民剩余生命总和
 * @param durationTicks 已持续世界刻
 * @param radius 村庄/袭击半径
 * @param raiderIds 当前活动灾厄村民实体 id 的不可变快照
 */
public record Raid(
        long id,
        BlockPos center,
        int badOmenLevel,
        int currentWave,
        int totalWaves,
        RaidStatus status,
        int raidersAlive,
        int defendersAlive,
        double totalHealth,
        long durationTicks,
        double radius,
        List<Integer> raiderIds) {

    public Raid {
        if (id <= 0L) {
            throw new IllegalArgumentException("Raid id must be positive");
        }
        if (center == null) {
            throw new IllegalArgumentException("Raid center must not be null");
        }
        if (badOmenLevel < 1 || badOmenLevel > 5) {
            throw new IllegalArgumentException("badOmenLevel must be in [1, 5]");
        }
        if (totalWaves < 1 || currentWave < 1 || currentWave > totalWaves) {
            throw new IllegalArgumentException("Invalid raid wave range");
        }
        if (status == null) {
            throw new IllegalArgumentException("Raid status must not be null");
        }
        if (raidersAlive < 0 || defendersAlive < 0 || !Double.isFinite(totalHealth) || totalHealth < 0.0
                || durationTicks < 0L || !Double.isFinite(radius) || radius <= 0.0) {
            throw new IllegalArgumentException("Invalid raid metrics");
        }
        raiderIds = raiderIds == null ? List.of() : List.copyOf(raiderIds);
    }
}
