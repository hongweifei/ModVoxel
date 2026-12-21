package dev.modvoxel.engine.world;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 针对无争用的单个世界线程写入器和偶尔的快照工作人员优化的小型不可重入每区块读取器/写入器锁。无争议的作家获取是一个 CAS；快照读者在复制部分调色板和打包数组时共享读取所有权。生成重入由 {@link World} 的区块持有者生成线程字段处理。
 */
final class ChunkLock {

    private static final int WRITER_ACTIVE = 1 << 30;
    private static final int WRITER_WAITING = 1 << 29;
    private static final int READER_MASK = WRITER_WAITING - 1;

    private final AtomicInteger state = new AtomicInteger();

    void lockWrite() {
        int spins = 0;
        while (true) {
            int value = state.get();
            if ((value & (WRITER_ACTIVE | WRITER_WAITING)) == 0) {
                if (value == 0) {
                    if (state.compareAndSet(0, WRITER_ACTIVE)) {
                        return;
                    }
                } else if (state.compareAndSet(value, value | WRITER_WAITING)) {
                    value |= WRITER_WAITING;
                }
            } else if ((value & WRITER_WAITING) != 0 && (value & READER_MASK) == 0) {
                if (state.compareAndSet(value, WRITER_ACTIVE)) {
                    return;
                }
            }
            pause(spins++);
        }
    }

    void unlockWrite() {
        state.set(0);
    }

    void lockRead() {
        int spins = 0;
        while (true) {
            int value = state.get();
            if ((value & (WRITER_ACTIVE | WRITER_WAITING)) == 0) {
                if (state.compareAndSet(value, value + 1)) {
                    return;
                }
            }
            pause(spins++);
        }
    }

    void unlockRead() {
        int value = state.decrementAndGet();
        if (value < 0 || (value & WRITER_ACTIVE) != 0) {
            throw new IllegalMonitorStateException("Chunk read lock is not held");
        }
    }

    private static void pause(int spins) {
        if ((spins & 255) == 0 && spins > 0) {
            Thread.yield();
        } else {
            Thread.onSpinWait();
        }
    }
}
