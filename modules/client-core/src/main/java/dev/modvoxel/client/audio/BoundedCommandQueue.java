package dev.modvoxel.client.audio;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * 有界无锁多生产者/多消费者队列，用于将音频命令从客户端线程传递到混音器。基于 Vyukov 有界 MPMC 环：槽位携带单调递增的序列号，因此生产者和消费者无需锁定即可使用 CAS
 * 索取单元。容量四舍五入为 2 的幂；满时 {@link #offer(Object)} 返回 {@code false}，空时 {@link #poll()} 返回 {@code null}。
 */
public final class BoundedCommandQueue<E> {

    private final AtomicReferenceArray<E> buffer;
    private final AtomicLongArray sequence;
    private final int capacity;
    private final int mask;
    private final AtomicLong enqueueIndex = new AtomicLong();
    private final AtomicLong dequeueIndex = new AtomicLong();

    public BoundedCommandQueue(int capacity) {
        if (capacity < 2) {
            throw new IllegalArgumentException("Queue capacity must be at least 2, got " + capacity);
        }
        int rounded = Integer.highestOneBit(capacity - 1) << 1;
        this.capacity = rounded;
        this.mask = rounded - 1;
        this.buffer = new AtomicReferenceArray<>(rounded);
        this.sequence = new AtomicLongArray(rounded);
        for (int index = 0; index < rounded; index++) {
            sequence.set(index, index);
        }
    }

    public int capacity() {
        return capacity;
    }

    /** 当空间可用时追加一个元素；从来没有方块。 */
    public boolean offer(E value) {
        Objects.requireNonNull(value, "value");
        while (true) {
            long position = enqueueIndex.get();
            int cell = (int) (position & mask);
            long available = sequence.get(cell) - position;
            if (available == 0L) {
                if (enqueueIndex.compareAndSet(position, position + 1)) {
                    buffer.lazySet(cell, value);
                    sequence.set(cell, position + 1);
                    return true;
                }
            } else if (available < 0L) {
                return false;
            }
        }
    }

    /** 删除最旧的元素，或者当队列为空时返回 {@code null}。 */
    public E poll() {
        while (true) {
            long position = dequeueIndex.get();
            int cell = (int) (position & mask);
            long available = sequence.get(cell) - (position + 1);
            if (available == 0L) {
                if (dequeueIndex.compareAndSet(position, position + 1)) {
                    E value = buffer.get(cell);
                    buffer.lazySet(cell, null);
                    sequence.set(cell, position + mask + 1);
                    return value;
                }
            } else if (available < 0L) {
                return null;
            }
        }
    }

    /** 排队元素的大约数量（飞行中的生产者/消费者可能会偏差一）。 */
    public int size() {
        long size = enqueueIndex.get() - dequeueIndex.get();
        if (size <= 0L) {
            return 0;
        }
        return (int) Math.min(capacity, size);
    }
}
