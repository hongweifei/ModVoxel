package dev.modvoxel.api.event;

/**
 * 具有优先级排序和可选事件取消的类型化发布/订阅总线。
 *
 * <p>调度是精确类型：订阅 {@code A} 只接收运行时类恰好为 {@code A} 的事件，不接收其子类事件。</p>
 */
public interface EventBus {

    /**
     * 订阅监听器以获得精确的事件类型。
     *
     * @param eventType 精确运行时事件类别
     * @param priority 调度优先级
     * @param listener 回调，使用事件调用
     * @return 用于取消订阅的订阅句柄
     */
    <T extends Event> Subscription subscribe(Class<T> eventType, EventPriority priority, EventListener<? super T> listener);

    /** 订阅时间为 {@link EventPriority#NORMAL}。 */
    default <T extends Event> Subscription subscribe(Class<T> eventType, EventListener<? super T> listener) {
        return subscribe(eventType, EventPriority.NORMAL, listener);
    }

    /**
     * 在调用线程上同步分派事件。
     *
     * <p>监听器优先于订阅顺序运行。如果监听器取消了事件，则调度会在稍后调用监听器之前停止。监听器抛出的异常传播到调用者并中止剩余的调度。</p>
     *
     * @return 相同的事件实例
     */
    <T extends Event> T post(T event);

    /** 如果当前至少有一个监听器订阅了确切的事件类型，则返回 true。 */
    <T extends Event> boolean hasListeners(Class<T> eventType);

    /**
     * 单调订阅更改计数器，或者当总线实现未公开计数器时为负值。热路径可能存在缓存监听器并仅在发生变化时刷新。
     */
    default long listenerVersion() {
        return -1L;
    }
}
