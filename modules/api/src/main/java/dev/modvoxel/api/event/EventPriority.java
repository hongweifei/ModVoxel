package dev.modvoxel.api.event;

/**
 * 优先派送。监听器按声明顺序运行：{@link #HIGHEST} 首先，{@link #LOWEST} 最后。具有同等优先级的监听器按订阅顺序运行。
 */
public enum EventPriority {
    HIGHEST,
    HIGH,
    NORMAL,
    LOW,
    LOWEST
}
