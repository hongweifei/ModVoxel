package dev.modvoxel.android.input;

import java.util.Objects;

/**
 * Android 帧速率独立时钟客户端：夹紧长帧间隙，暴露相机移动的夹紧帧增量，并通过有界追赶计数累积固定 20 个 TPS 逻辑刻，因此停滞的帧无法触发无界刻螺旋。
 */
public final class GameLoopClock {

    /** 逻辑刻速率匹配桌面客户端和引擎模拟。 */
    public static final int DEFAULT_TICK_RATE = 20;
    /** 馈送到运动和刻累加器的最大帧增量（以秒为单位）。 */
    public static final double MAX_FRAME_DELTA_SECONDS = 0.1;
    /** 为一个渲染的帧执行的最大数量的逻辑刻。 */
    public static final int DEFAULT_MAX_TICKS_PER_FRAME = 5;

    /** 钳位帧增量和固定刻计数为 1 帧。 */
    public record FrameAdvance(float deltaSeconds, int ticks) {
        public FrameAdvance {
            if (!Float.isFinite(deltaSeconds) || deltaSeconds < 0.0f) {
                throw new IllegalArgumentException("deltaSeconds must be finite and non-negative");
            }
            if (ticks < 0) {
                throw new IllegalArgumentException("ticks must not be negative");
            }
        }
    }

    private final long tickNanos;
    private final long maxFrameDeltaNanos;
    private final int maxTicksPerFrame;
    private long lastNanos;
    private long accumulatorNanos;
    private boolean started;

    public GameLoopClock() {
        this(DEFAULT_TICK_RATE, MAX_FRAME_DELTA_SECONDS, DEFAULT_MAX_TICKS_PER_FRAME);
    }

    public GameLoopClock(int tickRate, double maxFrameDeltaSeconds, int maxTicksPerFrame) {
        if (tickRate < 1) {
            throw new IllegalArgumentException("tickRate must be positive, got " + tickRate);
        }
        if (!Double.isFinite(maxFrameDeltaSeconds) || maxFrameDeltaSeconds <= 0.0) {
            throw new IllegalArgumentException("maxFrameDeltaSeconds must be finite and positive");
        }
        if (maxTicksPerFrame < 1) {
            throw new IllegalArgumentException("maxTicksPerFrame must be positive, got " + maxTicksPerFrame);
        }
        this.tickNanos = 1_000_000_000L / tickRate;
        this.maxFrameDeltaNanos = (long) Math.floor(maxFrameDeltaSeconds * 1_000_000_000.0);
        this.maxTicksPerFrame = maxTicksPerFrame;
    }

    /** 重置时钟，以便下一个 {@link #advance(long)} 产生零增量帧。 */
    public void reset() {
        started = false;
        lastNanos = 0L;
        accumulatorNanos = 0L;
    }

    /**
     * 将时钟前进到 {@code nowNanos}（单调纳秒，例如 {@link System#nanoTime()}）。
     */
    public FrameAdvance advance(long nowNanos) {
        if (!started) {
            started = true;
            lastNanos = nowNanos;
            return new FrameAdvance(0.0f, 0);
        }
        long elapsed = nowNanos - lastNanos;
        lastNanos = nowNanos;
        if (elapsed < 0L) {
            elapsed = 0L;
        }
        if (elapsed > maxFrameDeltaNanos) {
            elapsed = maxFrameDeltaNanos;
        }
        accumulatorNanos += elapsed;
        int ticks = 0;
        while (accumulatorNanos >= tickNanos && ticks < maxTicksPerFrame) {
            accumulatorNanos -= tickNanos;
            ticks++;
        }
        if (ticks == maxTicksPerFrame && accumulatorNanos >= tickNanos) {
            // 仅删除超过 1 个刻的积压订单，因此长期摊位无法摊销多个帧。
            accumulatorNanos %= tickNanos;
        }
        return new FrameAdvance(elapsed / 1_000_000_000.0f, ticks);
    }

    /** 当前小数刻累加器（以纳秒为单位）（诊断/测试）。 */
    public long accumulatorNanos() {
        return accumulatorNanos;
    }
}
