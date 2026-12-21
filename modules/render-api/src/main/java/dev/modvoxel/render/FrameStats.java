package dev.modvoxel.render;

/**
 * 不可变的每帧计时和工作负载测量。
 *
 * @param frameIndex 单调递增帧数
 * @param cpuFrameNanos CPU 准备和提交帧所花费的时间，非负数
 * @param gpuFrameNanos GPU 为帧报告的时间，非负数
 * @param drawCalls 抽奖提交数量，非负数
 * @param triangles 提交的三角形数量，非负
 * @param chunksRendered 提交区块的数量，非负数
 */
public record FrameStats(
        long frameIndex,
        long cpuFrameNanos,
        long gpuFrameNanos,
        int drawCalls,
        int triangles,
        int chunksRendered) {

    public FrameStats {
        if (frameIndex < 0 || cpuFrameNanos < 0 || gpuFrameNanos < 0
                || drawCalls < 0 || triangles < 0 || chunksRendered < 0) {
            throw new IllegalArgumentException("FrameStats values must be non-negative");
        }
    }
}
