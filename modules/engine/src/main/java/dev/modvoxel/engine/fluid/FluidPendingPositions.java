package dev.modvoxel.engine.fluid;

import java.util.Arrays;

/**
 * 从方块坐标到预定到期时间刻的免分配开放寻址映射。待处理的流体位置按照世界进行重复数据删除，无需盒装 {@code BlockPos} 键。
 *
 * <p>引擎内部：实例由一个 {@link FluidSimulation} 拥有，并且不是线程安全的。</p>
 */
final class FluidPendingPositions {

    static final long ABSENT = Long.MIN_VALUE;

    private int[] xs = new int[16];
    private int[] ys = new int[16];
    private int[] zs = new int[16];
    private long[] due = new long[16];
    private int size;
    private int mask = 15;
    private int resizeAt = 8;

    FluidPendingPositions() {
        Arrays.fill(due, ABSENT);
    }

    int size() {
        return size;
    }

    long get(int x, int y, int z) {
        int index = hash(x, y, z) & mask;
        while (due[index] != ABSENT) {
            if (xs[index] == x && ys[index] == y && zs[index] == z) {
                return due[index];
            }
            index = (index + 1) & mask;
        }
        return ABSENT;
    }

    void put(int x, int y, int z, long value) {
        if (size + 1 > resizeAt) {
            grow();
        }
        putNoGrow(x, y, z, value);
    }

    private void putNoGrow(int x, int y, int z, long value) {
        int index = hash(x, y, z) & mask;
        while (due[index] != ABSENT) {
            if (xs[index] == x && ys[index] == y && zs[index] == z) {
                due[index] = value;
                return;
            }
            index = (index + 1) & mask;
        }
        xs[index] = x;
        ys[index] = y;
        zs[index] = z;
        due[index] = value;
        size++;
    }

    long remove(int x, int y, int z) {
        int index = hash(x, y, z) & mask;
        while (due[index] != ABSENT) {
            if (xs[index] == x && ys[index] == y && zs[index] == z) {
                long previous = due[index];
                due[index] = ABSENT;
                size--;
                int next = (index + 1) & mask;
                while (due[next] != ABSENT) {
                    int rx = xs[next];
                    int ry = ys[next];
                    int rz = zs[next];
                    long rv = due[next];
                    due[next] = ABSENT;
                    size--;
                    putNoGrow(rx, ry, rz, rv);
                    next = (next + 1) & mask;
                }
                return previous;
            }
            index = (index + 1) & mask;
        }
        return ABSENT;
    }

    private void grow() {
        int newCapacity = due.length << 1;
        int[] oldXs = xs;
        int[] oldYs = ys;
        int[] oldZs = zs;
        long[] oldDue = due;
        xs = new int[newCapacity];
        ys = new int[newCapacity];
        zs = new int[newCapacity];
        due = new long[newCapacity];
        Arrays.fill(due, ABSENT);
        mask = newCapacity - 1;
        resizeAt = newCapacity / 2;
        size = 0;
        for (int i = 0; i < oldDue.length; i++) {
            if (oldDue[i] != ABSENT) {
                putNoGrow(oldXs[i], oldYs[i], oldZs[i], oldDue[i]);
            }
        }
    }

    private static int hash(int x, int y, int z) {
        int h = x * 0x9E3779B9;
        h = (h ^ (h >>> 16)) * 0x85EBCA6B;
        h ^= y * 0xC2B2AE35;
        h = (h ^ (h >>> 13)) * 0x27D4EB2F;
        h ^= z;
        h ^= h >>> 16;
        return h;
    }
}
