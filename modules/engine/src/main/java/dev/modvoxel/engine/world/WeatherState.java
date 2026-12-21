package dev.modvoxel.engine.world;

/**
 * 世界天气状态。天气由世界刻和 {@code doWeatherCycle} 游戏规则驱动，并通过世界同步数据包发送给客户端。
 */
public enum WeatherState {
    CLEAR,
    RAIN,
    THUNDER
}
