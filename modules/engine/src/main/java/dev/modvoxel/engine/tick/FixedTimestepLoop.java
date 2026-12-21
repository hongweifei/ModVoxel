package dev.modvoxel.engine.tick;

import java.util.function.LongConsumer;

/**
 * 固定时间步长累加器独立于任何实时时钟或循环实现。
 *
 * <p>调用者将经过的纳秒传递给 {@link #advance(long, LongConsumer)}。该循环为每个完成的刻运行提供的回调，并通过 {@link #interpolationAlpha()} 保留小数余数以用于渲染插值。每次通话的上限可以防止长时间的打嗝螺旋式上升；超出上限的多余整数刻将被丢弃并计算。</p>
 *
 * <p>不是线程安全的。</p>
 */
public final class FixedTimestepLoop {

    private final long tickNanos;
    private final int maxTicksPerAdvance;
    private long accumulatedNanos;
    private long tickCount;
    private long droppedTicks;

    public FixedTimestepLoop(long tickNanos, int maxTicksPerAdvance) {
        if (tickNanos <= 0) {
            throw new IllegalArgumentException("tickNanos must be positive");
        }
        if (maxTicksPerAdvance < 1) {
            throw new IllegalArgumentException("maxTicksPerAdvance must be at least 1");
        }
        this.tickNanos = tickNanos;
        this.maxTicksPerAdvance = maxTicksPerAdvance;
    }

    /**
     * 添加经过的时间并运行至配置的最大到期数刻。
     *
     * @param elapsedNanos 非负的经过时间（以纳秒为单位）
     * @param onTick 回调接收新的刻数字，从 1 开始
     * @return 本次调用执行的刻数量
     * @throws IllegalArgumentException 如果 elapsedNanos 为负数
     */
    public int advance(long elapsedNanos, LongConsumer onTick) {
        if (elapsedNanos < 0) {
            throw new IllegalArgumentException("Elapsed time must not be negative: " + elapsedNanos);
        }
        if (onTick == null) {
            throw new NullPointerException("onTick");
        }
        accumulatedNanos = Math.addExact(accumulatedNanos, elapsedNanos);
        int ticks = 0;
        while (accumulatedNanos >= tickNanos && ticks < maxTicksPerAdvance) {
            accumulatedNanos -= tickNanos;
            ticks++;
            tickCount++;
            onTick.accept(tickCount);
        }
        if (accumulatedNanos >= tickNanos) {
            long excessTicks = accumulatedNanos / tickNanos;
            accumulatedNanos %= tickNanos;
            droppedTicks = Math.addExact(droppedTicks, excessTicks);
        }
        return ticks;
    }

    public long tickNanos() {
        return tickNanos;
    }

    public long tickCount() {
        return tickCount;
    }

    public long droppedTicks() {
        return droppedTicks;
    }

    /** 下一个刻的分数已经累积在 {@code [0, 1)} 中。 */
    public double interpolationAlpha() {
        return (double) accumulatedNanos / (double) tickNanos;
    }
}
