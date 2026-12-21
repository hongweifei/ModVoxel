package dev.modvoxel.client.scene;

/**
 * 桌面和 Android 客户端共享的确定性液体动画时间 API。动画时间仅取决于帧索引和固定帧速率，不依赖挂钟时间或每区块状态，因此屏幕截图和多帧稳定性检查可重现。
 */
public final class LiquidAnimationClock {

    /** 用于确定性液体时间的默认客户端捕获/渲染帧速率。 */
    public static final float DEFAULT_FRAMES_PER_SECOND = 60.0f;

    private LiquidAnimationClock() {
    }

    /** 默认 60 FPS 时钟下从零开始的帧索引的动画时间（以秒为单位）。 */
    public static float timeSeconds(long frameIndex) {
        return timeSeconds(frameIndex, DEFAULT_FRAMES_PER_SECOND);
    }

    /** 以调用者提供的帧速率从零开始的帧索引的动画时间（以秒为单位）。 */
    public static float timeSeconds(long frameIndex, float framesPerSecond) {
        if (frameIndex < 0L) {
            throw new IllegalArgumentException("frameIndex must be non-negative");
        }
        if (!Float.isFinite(framesPerSecond) || framesPerSecond <= 0.0f) {
            throw new IllegalArgumentException("framesPerSecond must be finite and positive");
        }
        return frameIndex / framesPerSecond;
    }

    /**
     * {@code [0, frameCount)} 中液体材质动画速率的确定性帧阶段。
     */
    public static float phase(float timeSeconds, float animationFps, int frameCount) {
        if (!Float.isFinite(timeSeconds)) {
            throw new IllegalArgumentException("timeSeconds must be finite");
        }
        if (!Float.isFinite(animationFps) || animationFps <= 0.0f) {
            throw new IllegalArgumentException("animationFps must be finite and positive");
        }
        if (frameCount < 2) {
            throw new IllegalArgumentException("frameCount must be at least 2");
        }
        float raw = timeSeconds * animationFps;
        float wrapped = raw % frameCount;
        return wrapped < 0.0f ? wrapped + frameCount : wrapped;
    }
}
