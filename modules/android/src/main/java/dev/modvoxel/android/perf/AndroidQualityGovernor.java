package dev.modvoxel.android.perf;

/**
 * 帧 AUTO
 * 质量预设的时间调节器。在窗口上平均帧，然后调整地形渲染比例和（仅当比例已经最小时）具有单独的慢/快阈值、连续窗口要求和冷却时间的渲染距离，因此单个阈值周围的帧时间噪声无法振荡每个窗口的设置。纯 Java 用于测试。
 */
public final class AndroidQualityGovernor {

    public static final float SCALE_STEP = 0.125f;
    public static final int DEFAULT_WINDOW_FRAMES = 12;
    public static final double DEFAULT_DOWN_THRESHOLD_MS = 18.0;
    public static final double DEFAULT_UP_THRESHOLD_MS = 14.0;
    public static final int DEFAULT_DOWN_WINDOWS = 1;
    public static final int DEFAULT_UP_WINDOWS = 4;
    public static final int DEFAULT_COOLDOWN_WINDOWS = 1;
    public static final int DEFAULT_GRACE_FRAMES = 15;

    private final float minScale;
    private final float maxScale;
    private final int windowFrames;
    private final double downThresholdMs;
    private final double upThresholdMs;
    private final int downWindows;
    private final int upWindows;
    private final int cooldownWindows;
    private final int minDistance;
    private final int maxDistance;

    private float scale;
    private int distance;
    private int graceRemaining;
    private int windowCount;
    private double windowSumMs;
    private int slowWindows;
    private int fastWindows;
    private int cooldownRemaining;
    private boolean scaleChanged;
    private boolean distanceChanged;

    /** 创建一个具有显式调整的调节器；对于确定性单元测试很有用。 */
    public AndroidQualityGovernor(
            float initialScale,
            float minScale,
            float maxScale,
            int windowFrames,
            double downThresholdMs,
            double upThresholdMs,
            int downWindows,
            int upWindows,
            int cooldownWindows,
            int graceFrames,
            int initialDistance,
            int minDistance,
            int maxDistance) {
        if (!Float.isFinite(initialScale) || !Float.isFinite(minScale) || !Float.isFinite(maxScale)
                || minScale <= 0.0f || maxScale > 1.0f || minScale > maxScale
                || initialScale < minScale || initialScale > maxScale) {
            throw new IllegalArgumentException("Invalid render scale bounds");
        }
        if (windowFrames < 1 || downWindows < 1 || upWindows < 1 || cooldownWindows < 0
                || graceFrames < 0 || minDistance < 1 || maxDistance < minDistance) {
            throw new IllegalArgumentException("Invalid governor tuning");
        }
        if (!Double.isFinite(downThresholdMs) || !Double.isFinite(upThresholdMs)
                || upThresholdMs <= 0.0 || downThresholdMs <= upThresholdMs) {
            throw new IllegalArgumentException("Frame-time thresholds must satisfy 0 < up < down");
        }
        if (initialDistance < minDistance || initialDistance > maxDistance) {
            throw new IllegalArgumentException("initialDistance outside [minDistance, maxDistance]");
        }
        this.scale = initialScale;
        this.minScale = minScale;
        this.maxScale = maxScale;
        this.windowFrames = windowFrames;
        this.downThresholdMs = downThresholdMs;
        this.upThresholdMs = upThresholdMs;
        this.downWindows = downWindows;
        this.upWindows = upWindows;
        this.cooldownWindows = cooldownWindows;
        this.graceRemaining = graceFrames;
        this.distance = initialDistance;
        this.minDistance = minDistance;
        this.maxDistance = maxDistance;
    }

    /** 标准 AUTO 调节器：1.0 -> 0.5 比例，渲染距离低至 {@code minDistance}。 */
    public static AndroidQualityGovernor forAuto(int initialDistance, int minDistance) {
        return new AndroidQualityGovernor(
                1.0f, 0.5f, 1.0f,
                DEFAULT_WINDOW_FRAMES,
                DEFAULT_DOWN_THRESHOLD_MS,
                DEFAULT_UP_THRESHOLD_MS,
                DEFAULT_DOWN_WINDOWS,
                DEFAULT_UP_WINDOWS,
                DEFAULT_COOLDOWN_WINDOWS,
                DEFAULT_GRACE_FRAMES,
                initialDistance, Math.min(minDistance, initialDistance), initialDistance);
    }

    public float scale() {
        return scale;
    }

    public int distance() {
        return distance;
    }

    /** 以毫秒为单位馈送一个帧间隔；返回当前比例。 */
    public float observe(double frameMs) {
        if (!Double.isFinite(frameMs) || frameMs <= 0.0) {
            return scale;
        }
        if (graceRemaining > 0) {
            graceRemaining--;
            return scale;
        }
        windowSumMs += Math.min(frameMs, 1000.0);
        windowCount++;
        if (windowCount < windowFrames) {
            return scale;
        }
        double averageMs = windowSumMs / windowCount;
        windowSumMs = 0.0;
        windowCount = 0;
        if (cooldownRemaining > 0) {
            cooldownRemaining--;
            slowWindows = 0;
            fastWindows = 0;
            return scale;
        }
        if (averageMs > downThresholdMs) {
            fastWindows = 0;
            slowWindows++;
            if (slowWindows >= downWindows) {
                if (scale > minScale) {
                    float next = Math.max(minScale, scale - SCALE_STEP);
                    if (next != scale) {
                        scale = next;
                        scaleChanged = true;
                        cooldownRemaining = cooldownWindows;
                    }
                } else if (distance > minDistance) {
                    distance--;
                    distanceChanged = true;
                    cooldownRemaining = cooldownWindows * 2;
                }
                slowWindows = 0;
            }
        } else if (averageMs < upThresholdMs) {
            slowWindows = 0;
            fastWindows++;
            if (fastWindows >= upWindows) {
                if (scale < maxScale) {
                    float next = Math.min(maxScale, roundScale(scale + SCALE_STEP));
                    if (next != scale) {
                        scale = next;
                        scaleChanged = true;
                        cooldownRemaining = cooldownWindows;
                    }
                } else if (distance < maxDistance && fastWindows >= upWindows * 2) {
                    distance++;
                    distanceChanged = true;
                    cooldownRemaining = cooldownWindows * 2;
                }
                if (fastWindows >= upWindows * 2) {
                    fastWindows = 0;
                }
            }
        } else {
            slowWindows = 0;
            fastWindows = 0;
        }
        return scale;
    }

    private static float roundScale(float value) {
        return Math.round(value * 1000.0f) / 1000.0f;
    }

    /** 比例变化后返回 true 一次；清除标志。 */
    public boolean consumeScaleChanged() {
        boolean changed = scaleChanged;
        scaleChanged = false;
        return changed;
    }

    /** 渲染距离更改后返回 true 一次；清除标志。 */
    public boolean consumeDistanceChanged() {
        boolean changed = distanceChanged;
        distanceChanged = false;
        return changed;
    }
}
