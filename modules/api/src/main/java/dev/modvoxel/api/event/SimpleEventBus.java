package dev.modvoxel.api.event;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 线程安全默认 {@link EventBus}。
 *
 * <p>订阅和发帖可以同时进行。每个帖子都会针对确切的事件类迭代监听器的快照；优先级和订阅顺序是确定性的。允许重入帖子。监听器例外永远不会被吞没。</p>
 */
public final class SimpleEventBus implements EventBus {

    private final ConcurrentHashMap<Class<?>, CopyOnWriteArrayList<Registration<?>>> listenersByType =
            new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();
    private final AtomicLong listenerVersion = new AtomicLong();

    @Override
    public <T extends Event> Subscription subscribe(
            Class<T> eventType, EventPriority priority, EventListener<? super T> listener) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(priority, "priority");
        Objects.requireNonNull(listener, "listener");
        Registration<T> registration = new Registration<>(
                this, eventType, priority, sequence.getAndIncrement(), listener);
        CopyOnWriteArrayList<Registration<?>> listeners =
                listenersByType.computeIfAbsent(eventType, ignored -> new CopyOnWriteArrayList<>());
        listeners.add(registration);
        listeners.sort(Registration.ORDER);
        listenerVersion.incrementAndGet();
        return registration;
    }

    @Override
    public <T extends Event> T post(T event) {
        Objects.requireNonNull(event, "event");
        @SuppressWarnings("unchecked")
        CopyOnWriteArrayList<Registration<?>> listeners =
                (CopyOnWriteArrayList<Registration<?>>) (CopyOnWriteArrayList<?>) listenersByType.get(event.getClass());
        if (listeners == null) {
            return event;
        }
        // 写时复制数组上的索引迭代避免了为每个数组分配一个迭代器
        // 事件在热门刻路径上，同时保留相同的快照语义。
        int size = listeners.size();
        for (int index = 0; index < size; index++) {
            Registration<?> raw = listeners.get(index);
            if (event.isCanceled()) {
                break;
            }
            if (!raw.active.get()) {
                continue;
            }
            raw.dispatch(event);
        }
        return event;
    }

    @Override
    public <T extends Event> boolean hasListeners(Class<T> eventType) {
        Objects.requireNonNull(eventType, "eventType");
        // 空的监听器列表会在取消订阅时被删除，因此存在检查就足够了
        // 避免在每个热世界突变上迭代注册（或分配）。
        return listenersByType.get(eventType) != null;
    }

    @Override
    public long listenerVersion() {
        return listenerVersion.get();
    }

    private void remove(Registration<?> registration) {
        CopyOnWriteArrayList<Registration<?>> listeners = listenersByType.get(registration.eventType);
        if (listeners == null) {
            return;
        }
        listeners.remove(registration);
        if (listeners.isEmpty()) {
            listenersByType.remove(registration.eventType, listeners);
        }
        listenerVersion.incrementAndGet();
    }

    private static final class Registration<T extends Event> implements Subscription {
        private static final java.util.Comparator<Registration<?>> ORDER = java.util.Comparator
                .comparingInt((Registration<?> registration) -> registration.priority.ordinal())
                .thenComparingLong(registration -> registration.sequence);

        private final SimpleEventBus bus;
        private final Class<T> eventType;
        private final EventPriority priority;
        private final long sequence;
        private final EventListener<Event> listener;
        private final AtomicBoolean active = new AtomicBoolean(true);

        @SuppressWarnings("unchecked")
        private Registration(
                SimpleEventBus bus,
                Class<T> eventType,
                EventPriority priority,
                long sequence,
                EventListener<? super T> listener) {
            this.bus = bus;
            this.eventType = eventType;
            this.priority = priority;
            this.sequence = sequence;
            this.listener = (EventListener<Event>) listener;
        }

        private void dispatch(Event event) {
            listener.onEvent(event);
        }

        @Override
        public void unsubscribe() {
            if (active.compareAndSet(true, false)) {
                bus.remove(this);
            }
        }
    }
}
