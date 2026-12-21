package dev.modvoxel.client.audio;

/**
 * 桌面和 Android 客户端共享距离驱动的脚步节奏。步行使用 1.9-方块步幅（{@code PlayerBody.WALK_SPEED} 时~0.44 秒），短跑使用 2.7-方块步幅（{@code PlayerBody.SPRINT_SPEED} 时~0.44
 * 秒），潜行使用更短、更慢的 1.25-方块步幅。只有接地的水平运动才会累积；静止不动、空中/飞行帧以及令人难以置信的大 1-帧跳跃会重置相位。每帧最多发出一个步骤。
 */
final class FootstepCadence {

    static final double WALK_STRIDE = 1.9;
    static final double SPRINT_STRIDE = 2.7;
    static final double SNEAK_STRIDE = 1.25;
    private static final double MIN_MOVEMENT = 1.0e-6;
    private static final double MAX_FRAME_MOVEMENT = 6.0;

    private double lastX;
    private double lastZ;
    private double distance;
    private boolean initialized;

    /**
     * 将节奏前进 1 帧。
     *
     * @return true 何时应播放脚步声帧
     */
    boolean update(double x, double z, boolean onGround, boolean flying, boolean sneaking,
            boolean sprinting) {
        if (!Double.isFinite(x) || !Double.isFinite(z) || !onGround || flying) {
            reset();
            return false;
        }
        if (!initialized) {
            lastX = x;
            lastZ = z;
            distance = 0.0;
            initialized = true;
            return false;
        }
        double dx = x - lastX;
        double dz = z - lastZ;
        lastX = x;
        lastZ = z;
        double moved = Math.sqrt(dx * dx + dz * dz);
        if (!(moved > MIN_MOVEMENT)) {
            distance = 0.0;
            return false;
        }
        if (moved > MAX_FRAME_MOVEMENT) {
            distance = 0.0;
            return false;
        }
        distance += moved;
        double stride = sneaking ? SNEAK_STRIDE : (sprinting ? SPRINT_STRIDE : WALK_STRIDE);
        if (distance + 1.0e-9 < stride) {
            return false;
        }
        distance = 0.0;
        return true;
    }

    /** 重置累计步幅距离而不影响当前位置。 */
    void reset() {
        initialized = false;
        distance = 0.0;
    }
}
