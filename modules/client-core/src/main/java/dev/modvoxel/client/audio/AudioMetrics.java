package dev.modvoxel.client.audio;

import dev.modvoxel.api.sound.PcmBuffer;

/** 通过自测试和证据导出共享小型分配意识 PCM 分析助手。 */
final class AudioMetrics {

    private AudioMetrics() {
    }

    /** 立体声通道之间的皮尔逊相关性；对于单声道/静音缓冲区，返回 {@code 1.0}。 */
    static double stereoCorrelation(PcmBuffer buffer) {
        if (!buffer.isStereo()) {
            return 1.0;
        }
        double sumLR = 0.0;
        double sumLL = 0.0;
        double sumRR = 0.0;
        for (int index = 0; index < buffer.length(); index++) {
            double l = buffer.sample(index);
            double r = buffer.rightSample(index);
            sumLR += l * r;
            sumLL += l * l;
            sumRR += r * r;
        }
        if (sumLL < 1.0e-12 || sumRR < 1.0e-12) {
            return 1.0;
        }
        return sumLR / Math.sqrt(sumLL * sumRR);
    }
}
