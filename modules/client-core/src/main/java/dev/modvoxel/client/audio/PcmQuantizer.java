package dev.modvoxel.client.audio;

/**
 * 由混合器输出路径和无头 WAV 证据导出共享的确定性 TPDF 抖动浮点到 16 位 PCM 转换。将量化保持在一个位置，以便运行时音频和导出的词干逐位一致。
 */
final class PcmQuantizer {

    private PcmQuantizer() {
    }

    /** 使用源自 {@code ditherState} 的确定性 TPDF 抖动量化一个归一化样本。 */
    static short toPcm16(float sample, int ditherState) {
        if (sample == 0.0f) {
            return 0;
        }
        double value = sample * 32767.0;
        long hash = (ditherState * 0x9E3779B97F4A7C15L) ^ 0xBF58476D1CE4E5B9L;
        hash ^= hash >>> 30;
        hash *= 0xBF58476D1CE4E5B9L;
        hash ^= hash >>> 27;
        double dither = ((hash & 0xFFFF) / 65536.0 - 0.5) + (((hash >>> 16) & 0xFFFF) / 65536.0 - 0.5);
        int rounded = (int) Math.round(value + dither);
        if (rounded > Short.MAX_VALUE) {
            rounded = Short.MAX_VALUE;
        } else if (rounded < Short.MIN_VALUE) {
            rounded = Short.MIN_VALUE;
        }
        return (short) rounded;
    }
}
