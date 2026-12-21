package dev.modvoxel.api.event;

/**
 * 事件的基类在 {@link EventBus} 上调度。
 *
 * <p>事件仅在其取消标志方面是可变的。声明可取消的事件可以由任何监听器取消；调度立即停止，稍后监听器不会被调用。取消不可取消的事件会抛出 {@link IllegalStateException}。</p>
 */
public abstract class Event {

    private final boolean cancelable;
    private boolean canceled;

    protected Event(boolean cancelable) {
        this.cancelable = cancelable;
    }

    public final boolean isCancelable() {
        return cancelable;
    }

    public final boolean isCanceled() {
        return canceled;
    }

    /**
     * 要求取消此事件。
     *
     * @throws IllegalStateException 如果此事件类型不可取消
     */
    public final void cancel() {
        if (!cancelable) {
            throw new IllegalStateException("Event " + getClass().getName() + " is not cancelable");
        }
        canceled = true;
    }
}
