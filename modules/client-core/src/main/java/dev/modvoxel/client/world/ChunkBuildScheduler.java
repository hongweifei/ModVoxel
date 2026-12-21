package dev.modvoxel.client.world;

import dev.modvoxel.render.mesh.ChunkMesh;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * 用于异步区块快照/网格划分的有界优先级工作池。每个区块键都有一个所需的 {@code version}；排队的过时版本将被跳过，被取代或取消的构建的结果将被丢弃，并且已完成的 CPU 网格受到反压的限制，直到渲染线程上传它们。这里没有渲染线程或 GPU 工作发生。
 */
public final class ChunkBuildScheduler implements AutoCloseable {

    /** 从渲染线程构建一个区块网格；取消是各部门之间的建议。 */
    @FunctionalInterface
    public interface MeshBuilder {
        ChunkMesh build(int chunkX, int chunkZ, long version, BooleanSupplier cancelled);
    }

    /** 一个不可变的已完成网格等待渲染线程上传。 */
    public record BuildResult(long key, int chunkX, int chunkZ, long version, int priority, ChunkMesh mesh) {
    }

    private static final class Task {
        private final long key;
        private final int chunkX;
        private final int chunkZ;
        private final long version;
        private final int priority;

        private Task(long key, int chunkX, int chunkZ, long version, int priority) {
            this.key = key;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.version = version;
            this.priority = priority;
        }
    }

    private final Object lock = new Object();
    private final MeshBuilder builder;
    private final int workerCount;
    private final int maxCompleted;
    /** 默认工人上限；为渲染线程留下一个核心并避免手机超额订阅。 */
    public static final int DEFAULT_MAX_WORKERS = 4;

    private final List<Thread> workers = new ArrayList<>();
    private final Map<Long, Task> pendingByKey = new HashMap<>();
    private final LongVersionMap desiredVersion = new LongVersionMap();
    private final PriorityQueue<Task> pending = new PriorityQueue<>(
            Comparator.comparingInt((Task task) -> task.priority).thenComparingLong(task -> task.key));
    private final PriorityQueue<BuildResult> completed = new PriorityQueue<>(
            Comparator.comparingInt((BuildResult result) -> result.priority)
                    .thenComparingLong(result -> result.key));
    private volatile boolean closed;
    private volatile RuntimeException failure;
    private long scheduledCount;
    private long completedCount;
    private long discardedCount;

    public ChunkBuildScheduler(MeshBuilder builder) {
        this(builder, defaultWorkerCount(), Math.max(4, defaultWorkerCount() + 8));
    }

    /** 创建具有显式工作人员计数和默认完成容量的调度程序。 */
    public ChunkBuildScheduler(MeshBuilder builder, int workerCount) {
        this(builder, workerCount, Math.max(4, workerCount + 8));
    }

    public ChunkBuildScheduler(MeshBuilder builder, int workerCount, int maxCompleted) {
        this.builder = Objects.requireNonNull(builder, "builder");
        if (workerCount < 1) {
            throw new IllegalArgumentException("workerCount must be positive, got " + workerCount);
        }
        if (maxCompleted < 1) {
            throw new IllegalArgumentException("maxCompleted must be positive, got " + maxCompleted);
        }
        this.workerCount = workerCount;
        this.maxCompleted = maxCompleted;
        for (int index = 0; index < workerCount; index++) {
            Thread thread = new Thread(this::workerLoop, "modvoxel-chunk-worker-" + index);
            thread.setDaemon(true);
            workers.add(thread);
            thread.start();
        }
    }

    public static int defaultWorkerCount() {
        int cores = Runtime.getRuntime().availableProcessors();
        return Math.max(1, Math.min(DEFAULT_MAX_WORKERS, cores - 1));
    }

    public static long key(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
    }

    /**
     * 同步原始长对长映射存储所需版本，无需装箱。工作人员取消检查使用的查找不会分配。
     */
    private static final class LongVersionMap {
        private static final byte EMPTY = 0;
        private static final byte USED = 1;
        private static final byte DELETED = 2;

        private long[] keys = new long[256];
        private long[] values = new long[256];
        private byte[] states = new byte[256];
        private int size;
        private int threshold = 192;

        synchronized long get(long key) {
            int slot = findSlot(key);
            return slot >= 0 ? values[slot] : Long.MIN_VALUE;
        }

        synchronized boolean matches(long key, long value) {
            int slot = findSlot(key);
            return slot >= 0 && values[slot] == value;
        }

        synchronized void put(long key, long value) {
            int slot = findSlot(key);
            if (slot >= 0) {
                values[slot] = value;
                return;
            }
            if (size + 1 > threshold) {
                rehash(keys.length * 2);
            }
            int index = probe(key);
            while (states[index] == USED) {
                index = (index + 1) & (keys.length - 1);
            }
            if (states[index] != USED) {
                if (states[index] == EMPTY) {
                    size++;
                }
                states[index] = USED;
                keys[index] = key;
                values[index] = value;
            }
        }

        synchronized void remove(long key) {
            int slot = findSlot(key);
            if (slot >= 0) {
                states[slot] = DELETED;
                size--;
            }
        }

        synchronized void clear() {
            java.util.Arrays.fill(states, EMPTY);
            size = 0;
        }

        synchronized void removeIf(Predicate<Long> predicate) {
            for (int index = 0; index < keys.length; index++) {
                if (states[index] == USED && predicate.test(keys[index])) {
                    states[index] = DELETED;
                    size--;
                }
            }
        }

        synchronized void retainOnly(Set<Long> keep) {
            for (int index = 0; index < keys.length; index++) {
                if (states[index] == USED && !keep.contains(keys[index])) {
                    states[index] = DELETED;
                    size--;
                }
            }
        }

        private int probe(long key) {
            long mixed = key ^ (key >>> 33);
            mixed *= 0xff51afd7ed558ccdL;
            mixed ^= mixed >>> 33;
            return (int) mixed & (keys.length - 1);
        }

        private int findSlot(long key) {
            int index = probe(key);
            while (states[index] != EMPTY) {
                if (states[index] == USED && keys[index] == key) {
                    return index;
                }
                index = (index + 1) & (keys.length - 1);
            }
            return -1;
        }

        private void rehash(int capacity) {
            long[] oldKeys = keys;
            long[] oldValues = values;
            byte[] oldStates = states;
            keys = new long[capacity];
            values = new long[capacity];
            states = new byte[capacity];
            threshold = (int) (capacity * 0.75f);
            size = 0;
            for (int index = 0; index < oldKeys.length; index++) {
                if (oldStates[index] == USED) {
                    put(oldKeys[index], oldValues[index]);
                }
            }
        }
    }

    /**
     * 请求网格构建某个版本的区块。首先处理较低的 {@code priority} 值（通常是距相机距离区块的平方）。
     */
    public void schedule(int chunkX, int chunkZ, long version, int priority) {
        long key = key(chunkX, chunkZ);
        synchronized (lock) {
            if (closed) {
                return;
            }
            long currentDesired = desiredVersion.get(key);
            if (currentDesired != Long.MIN_VALUE && currentDesired > version) {
                return;
            }
            desiredVersion.put(key, version);
            Task existing = pendingByKey.get(key);
            if (existing != null && existing.version > version) {
                return;
            }
            if (existing != null && existing.version == version && existing.priority <= priority) {
                return;
            }
            Task task = new Task(key, chunkX, chunkZ, version, priority);
            pendingByKey.put(key, task);
            pending.add(task);
            scheduledCount++;
            lock.notifyAll();
        }
    }

    /** 将区块键标记为不再需要；排队/正在进行的结果变得陈旧。 */
    public void cancel(long key) {
        synchronized (lock) {
            desiredVersion.remove(key);
            pendingByKey.remove(key);
        }
    }

    /** 取消 {@code keep} 中不存在的所有所需键。 */
    public void retainOnly(Set<Long> keep) {
        synchronized (lock) {
            desiredVersion.retainOnly(keep);
            pendingByKey.keySet().removeIf(key -> !keep.contains(key));
        }
    }

    /** 取消所有与 {@code predicate} 匹配的所需键。 */
    public void cancelIf(Predicate<Long> predicate) {
        Objects.requireNonNull(predicate, "predicate");
        synchronized (lock) {
            desiredVersion.removeIf(predicate);
            pendingByKey.keySet().removeIf(predicate);
        }
    }

    private boolean isCurrent(long key, long version) {
        return !closed && desiredVersion.matches(key, version);
    }

    private void workerLoop() {
        while (!closed) {
            Task task;
            synchronized (lock) {
                while (true) {
                    if (closed || failure != null) {
                        return;
                    }
                    Task candidate = pending.poll();
                    if (candidate == null) {
                        if (completed.size() >= maxCompleted) {
                            waitOnLock();
                            continue;
                        }
                        waitOnLock();
                        continue;
                    }
                    if (pendingByKey.get(candidate.key) != candidate) {
                        continue;
                    }
                    pendingByKey.remove(candidate.key);
                    task = candidate;
                    break;
                }
            }
            try {
                BooleanSupplier cancelled = () -> !isCurrent(task.key, task.version);
                if (!isCurrent(task.key, task.version)) {
                    incrementDiscarded();
                    continue;
                }
                ChunkMesh mesh = builder.build(task.chunkX, task.chunkZ, task.version, cancelled);
                if (mesh == null || !isCurrent(task.key, task.version)) {
                    incrementDiscarded();
                    continue;
                }
                synchronized (lock) {
                    while (!closed && failure == null && completed.size() >= maxCompleted
                            && isCurrent(task.key, task.version)) {
                        waitOnLock();
                    }
                    if (closed || failure != null) {
                        return;
                    }
                    if (!isCurrent(task.key, task.version)) {
                        discardedCount++;
                        continue;
                    }
                    completed.add(new BuildResult(
                            task.key, task.chunkX, task.chunkZ, task.version, task.priority, mesh));
                    completedCount++;
                }
            } catch (RuntimeException | Error error) {
                synchronized (lock) {
                    if (failure == null) {
                        failure = error instanceof RuntimeException runtime
                                ? runtime
                                : new IllegalStateException("Chunk worker failed", error);
                    }
                    lock.notifyAll();
                }
                return;
            }
        }
    }

    private void waitOnLock() {
        try {
            lock.wait();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            closed = true;
        }
    }

    private synchronized void incrementDiscarded() {
        synchronized (lock) {
            discardedCount++;
        }
    }

    /**
     * 返回最多 {@code maxResults} 个当前结果，一旦收集到至少一个结果，就在可选时间预算（如果非零）后停止。过时的结果将被丢弃。
     */
    public List<BuildResult> poll(int maxResults, long budgetNanos) {
        if (maxResults < 0) {
            throw new IllegalArgumentException("maxResults must not be negative");
        }
        if (budgetNanos < 0) {
            throw new IllegalArgumentException("budgetNanos must not be negative");
        }
        long start = System.nanoTime();
        List<BuildResult> results = new ArrayList<>();
        synchronized (lock) {
            checkFailure();
            while (results.size() < maxResults) {
                if (!results.isEmpty() && budgetNanos > 0L && System.nanoTime() - start >= budgetNanos) {
                    break;
                }
                BuildResult result = pollOneLocked();
                if (result == null) {
                    break;
                }
                results.add(result);
            }
        }
        return results;
    }

    /** 返回一个当前结果或 null；过时的结果将被耗尽并丢弃。 */
    public BuildResult pollNext() {
        synchronized (lock) {
            checkFailure();
            return pollOneLocked();
        }
    }

    private BuildResult pollOneLocked() {
        while (true) {
            BuildResult result = completed.poll();
            if (result == null) {
                return null;
            }
            if (isCurrent(result.key, result.version)) {
                lock.notifyAll();
                return result;
            }
            discardedCount++;
            lock.notifyAll();
        }
    }

    private void checkFailure() {
        RuntimeException error = failure;
        if (error != null) {
            throw error;
        }
    }

    /** 渲染线程上传或取消后尝试唤醒等待的工作人员。 */
    public void signal() {
        synchronized (lock) {
            lock.notifyAll();
        }
    }

    public int pendingCount() {
        synchronized (lock) {
            return pendingByKey.size();
        }
    }

    public int completedCount() {
        synchronized (lock) {
            return completed.size();
        }
    }

    public int workerCount() {
        return workerCount;
    }

    public long scheduledCount() {
        synchronized (lock) {
            return scheduledCount;
        }
    }

    public long retainedCompletedCount() {
        synchronized (lock) {
            return completedCount;
        }
    }

    public long discardedCount() {
        synchronized (lock) {
            return discardedCount;
        }
    }

    public boolean isDesired(long key, long version) {
        return isCurrent(key, version);
    }

    @Override
    public void close() {
        synchronized (lock) {
            if (closed) {
                return;
            }
            closed = true;
            desiredVersion.clear();
            pendingByKey.clear();
            pending.clear();
            completed.clear();
            lock.notifyAll();
        }
        for (Thread worker : workers) {
            worker.interrupt();
        }
        for (Thread worker : workers) {
            try {
                worker.join(2000L);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
