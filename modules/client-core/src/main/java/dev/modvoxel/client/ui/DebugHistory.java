package dev.modvoxel.client.ui;

/**
 * 用于调试图的固定容量环缓冲区 FPS 和帧时间样本。每帧免分配；桌面覆盖层为每个渲染的帧推送一个样本。
 */
public final class DebugHistory {

    public static final int CAPACITY = 64;

    private final double[] fps = new double[CAPACITY];
    private final float[] frameMillis = new float[CAPACITY];
    private final int[] particles = new int[CAPACITY];
    private int size;
    private int head;

    public void record(double fpsValue, float frameMillisValue) {
        record(fpsValue, frameMillisValue, 0);
    }

    public void record(double fpsValue, float frameMillisValue, int particleCount) {
        double safeFps = Double.isFinite(fpsValue) ? Math.max(0.0, Math.min(10000.0, fpsValue)) : 0.0;
        float safeFrame = Float.isFinite(frameMillisValue) ? Math.max(0.0f, Math.min(10000.0f, frameMillisValue)) : 0.0f;
        fps[head] = safeFps;
        frameMillis[head] = safeFrame;
        particles[head] = Math.max(0, particleCount);
        head = (head + 1) % CAPACITY;
        if (size < CAPACITY) {
            size++;
        }
    }

    public int size() {
        return size;
    }

    public void clear() {
        size = 0;
        head = 0;
    }

    /** 从旧到新的示例索引助手（0 = 最旧）。 */
    public double fpsAt(int chronologicalIndex) {
        if (chronologicalIndex < 0 || chronologicalIndex >= size) {
            return 0.0;
        }
        int start = (head - size + CAPACITY) % CAPACITY;
        return fps[(start + chronologicalIndex) % CAPACITY];
    }

    public float frameMillisAt(int chronologicalIndex) {
        if (chronologicalIndex < 0 || chronologicalIndex >= size) {
            return 0.0f;
        }
        int start = (head - size + CAPACITY) % CAPACITY;
        return frameMillis[(start + chronologicalIndex) % CAPACITY];
    }

    public double maxFps() {
        double max = 1.0;
        for (int index = 0; index < size; index++) {
            max = Math.max(max, fpsAt(index));
        }
        return max;
    }

    public float maxFrameMillis() {
        float max = 1.0f;
        for (int index = 0; index < size; index++) {
            max = Math.max(max, frameMillisAt(index));
        }
        return max;
    }

    public int particlesAt(int chronologicalIndex) {
        if (chronologicalIndex < 0 || chronologicalIndex >= size) {
            return 0;
        }
        int start = (head - size + CAPACITY) % CAPACITY;
        return particles[(start + chronologicalIndex) % CAPACITY];
    }

    public int maxParticles() {
        int max = 1;
        for (int index = 0; index < size; index++) {
            max = Math.max(max, particlesAt(index));
        }
        return max;
    }
}
