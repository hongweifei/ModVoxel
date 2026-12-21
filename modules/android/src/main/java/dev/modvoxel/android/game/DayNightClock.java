package dev.modvoxel.android.game;

import dev.modvoxel.client.scene.EnvironmentState;

/**
 * Android 客户端的日/夜时钟。使用共享的 24000-刻天长，从基本偏移量（默认为中午或重新启动时的持续时间）开始，按照世界的逻辑刻计数推进标准化时间。世界刻本身不是 MVXW 的一部分，因此一天中的有效时间与玩家状态一起保留。
 */
public final class DayNightClock {

    /** 刻在一个完整的日/夜循环中（20 TPS 时 20 分钟）。 */
    public static final long DAY_LENGTH_TICKS = EnvironmentState.DEFAULT_DAY_LENGTH_TICKS;
    /** 默认开始时间：中午。 */
    public static final float DEFAULT_START_TIME = 0.25f;

    private final float baseTimeOfDay;

    public DayNightClock(float baseTimeOfDay) {
        if (!Float.isFinite(baseTimeOfDay)) {
            throw new IllegalArgumentException("baseTimeOfDay must be finite");
        }
        this.baseTimeOfDay = wrap(baseTimeOfDay);
    }

    /** 创建一个从中午开始的时钟。 */
    public static DayNightClock noon() {
        return new DayNightClock(DEFAULT_START_TIME);
    }

    public float baseTimeOfDay() {
        return baseTimeOfDay;
    }

    /** 给定世界刻的标准化时间。 */
    public float timeOfDay(long worldTick) {
        return EnvironmentState.fromWorldTime(worldTick, DAY_LENGTH_TICKS, baseTimeOfDay).timeOfDay();
    }

    /** 给定世界刻的环境状态。 */
    public EnvironmentState environment(long worldTick) {
        return EnvironmentState.fromWorldTime(worldTick, DAY_LENGTH_TICKS, baseTimeOfDay);
    }

    private static float wrap(float value) {
        return value - (float) Math.floor(value);
    }
}
