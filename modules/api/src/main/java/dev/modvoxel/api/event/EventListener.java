package dev.modvoxel.api.event;

/**
 * 监听器事件类型 {@code T} 的回调。
 *
 * @param <T> 事件型
 */
@FunctionalInterface
public interface EventListener<T extends Event> {

    /**
     * 处理一个事件。未经检查的异常从 {@link EventBus#post(Event)} 传播出去，并中止该事件的剩余调度。
     */
    void onEvent(T event);
}
