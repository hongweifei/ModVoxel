package dev.modvoxel.client.audio;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoundedCommandQueueTest {

    @Test
    void handlesBoundedFifoAndConcurrentProducersAndConsumers() throws InterruptedException {
        fifoAndBoundedCapacity();
        multiProducerMultiConsumerLosesNothing();
    }

    private void fifoAndBoundedCapacity() {
        BoundedCommandQueue<Integer> queue = new BoundedCommandQueue<>(3);
        assertEquals(4, queue.capacity(), "capacity rounds up to a power of two");
        assertNull(queue.poll());
        assertTrue(queue.offer(1));
        assertTrue(queue.offer(2));
        assertTrue(queue.offer(3));
        assertTrue(queue.offer(4));
        assertFalse(queue.offer(5), "full queue rejects without blocking");
        assertEquals(4, queue.size());
        assertEquals(1, queue.poll());
        assertEquals(2, queue.poll());
        assertEquals(3, queue.poll());
        assertEquals(4, queue.poll());
        assertNull(queue.poll());
        assertTrue(queue.offer(6));
        assertEquals(6, queue.poll());
        assertThrows(IllegalArgumentException.class, () -> new BoundedCommandQueue<>(1));
        assertThrows(NullPointerException.class, () -> queue.offer(null));
    }

    private void multiProducerMultiConsumerLosesNothing() throws InterruptedException {
        int producers = 4;
        int perProducer = 3000;
        int consumers = 3;
        BoundedCommandQueue<Integer> queue = new BoundedCommandQueue<>(64);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger produced = new AtomicInteger();
        AtomicInteger consumed = new AtomicInteger();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        List<Integer> received = java.util.Collections.synchronizedList(new ArrayList<>());
        List<Thread> threads = new ArrayList<>();
        for (int p = 0; p < producers; p++) {
            final int producer = p;
            Thread thread = new Thread(() -> {
                try {
                    start.await();
                    for (int index = 0; index < perProducer; index++) {
                        int value = producer * perProducer + index;
                        while (!queue.offer(value)) {
                            Thread.onSpinWait();
                        }
                        produced.incrementAndGet();
                    }
                } catch (Throwable error) {
                    failure.compareAndSet(null, error);
                }
            }, "producer-" + p);
            threads.add(thread);
            thread.start();
        }
        for (int c = 0; c < consumers; c++) {
            Thread thread = new Thread(() -> {
                try {
                    start.await();
                    while (consumed.get() < producers * perProducer) {
                        Integer value = queue.poll();
                        if (value != null) {
                            consumed.incrementAndGet();
                            received.add(value);
                        } else {
                            Thread.onSpinWait();
                        }
                    }
                } catch (Throwable error) {
                    failure.compareAndSet(null, error);
                }
            }, "consumer-" + c);
            threads.add(thread);
            thread.start();
        }
        start.countDown();
        for (Thread thread : threads) {
            thread.join(20_000L);
            assertFalse(thread.isAlive(), "worker thread hung: " + thread.getName());
        }
        assertNull(failure.get(), () -> "worker failure: " + failure.get());
        assertEquals(producers * perProducer, produced.get());
        assertEquals(producers * perProducer, consumed.get());
        assertEquals(producers * perProducer, received.size());
        assertEquals(0, queue.size());
        // 每个产生的值都被观察一次（通过总和+布尔集进行多重集检查）。
        java.util.Set<Integer> unique = new java.util.HashSet<>(received);
        assertEquals(producers * perProducer, unique.size());
    }
}
