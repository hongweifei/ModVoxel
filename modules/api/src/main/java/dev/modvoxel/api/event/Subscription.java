package dev.modvoxel.api.event;

/**
 * 总线订阅的句柄。取消订阅是幂等且线程安全的。
 */
public interface Subscription extends AutoCloseable {

    /** 删除监听器。多次调用此方法没有任何效果。 */
    void unsubscribe();

    @Override
    default void close() {
        unsubscribe();
    }
}
