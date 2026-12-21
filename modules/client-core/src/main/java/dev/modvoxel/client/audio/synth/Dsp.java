package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

/**
 * 所有程序合成器使用的确定性 DSP 工具包外观：SplitMix64 噪声源、物理建模模态谐振器、颗粒影响、包络调制状态变量滤波器、饱和度、立体声早期反射/梳状混响、响度归一化和峰值限制。
 *
 * <p>按照 {@link DspOscillators}、{@link DspFilters} 和 {@link DspMastering} 的职责组织实施；这个外观保持合成器系列使用的稳定调用表面不变。内部样本循环是免分配的，因此合成可以在专用音频/预热线程上运行，而不会为每个样本创建垃圾。</p>
 */
final class Dsp {

    private Dsp() {
    }

    /** 具有签名/无符号助手的确定性 SplitMix64 生成器。 */
    static final class SplitMix64 {
        private long state;

        SplitMix64(long seed) {
            this.state = seed;
        }

        long nextLong() {
            long z = (state += 0x9E3779B97F4A7C15L);
            z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
            z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
            return z ^ (z >>> 31);
        }

        /** {@code [-1, 1]} 中的统一值。 */
        double nextSigned() {
            return (nextLong() >>> 11) * 0x1.0p-52 - 1.0;
        }

        double nextUnit() {
            return (nextLong() >>> 11) * 0x1.0p-53;
        }

        double range(double min, double max) {
            return min + (max - min) * nextUnit();
        }

        int nextInt(int bound) {
            if (bound <= 0) {
                throw new IllegalArgumentException("bound must be positive");
            }
            return (int) Math.floorMod(nextLong(), bound);
        }
    }

    /** 可变状态变量滤波器，具有廉价的每样本截止调制。 */
    static final class Svf {
        private double low;
        private double band;

        void reset() {
            low = 0.0;
            band = 0.0;
        }

        /** 返回过滤后的样本；模式 0 低通，1 带通，2 高通。 */
        double process(double input, double cutoffHz, double q, int sampleRate, int mode) {
            // Chamberlin SVF 仅对小 f 稳定；钳位至 ~Nyquist/6。
            double fc = Math.max(10.0, Math.min(cutoffHz, sampleRate * 0.16));
            double f = 2.0 * Math.sin(Math.PI * fc / sampleRate);
            double damp = 1.0 / Math.max(0.2, q);
            low += f * band;
            double high = input - low - damp * band;
            band += f * high;
            return switch (mode) {
                case 0 -> low;
                case 1 -> band;
                default -> high;
            };
        }
    }

    /** 最终确定参数：响度目标、峰值上限、边缘淡入淡出、立体声/混响和驱动。 */
    record Finish(double rmsDb, double peakCeiling, double fadeInMs, double fadeOutMs,
            double stereoWidth, double roomMs, double wet, double drive, double rightDelayMs) {
        static Finish impact(double rmsDb) {
            return new Finish(rmsDb, 0.89, 1.0, 6.0, 0.55, 90.0, 0.16, 1.2, 6.0);
        }

        static Finish small(double rmsDb) {
            return new Finish(rmsDb, 0.89, 0.6, 4.0, 0.3, 45.0, 0.08, 0.8, 3.0);
        }

        static Finish ui(double rmsDb) {
            return new Finish(rmsDb, 0.89, 0.4, 4.0, 0.0, 0.0, 0.0, 0.6, 0.0);
        }

        static Finish ambient(double rmsDb) {
            return new Finish(rmsDb, 0.85, 20.0, 20.0, 0.8, 900.0, 0.28, 0.5, 11.0);
        }

        static Finish music(double rmsDb) {
            return new Finish(rmsDb, 0.89, 15.0, 25.0, 0.85, 1300.0, 0.24, 0.5, 13.0);
        }

        Finish withWet(double newWet) {
            return new Finish(rmsDb, peakCeiling, fadeInMs, fadeOutMs, stereoWidth, roomMs, newWet, drive, rightDelayMs);
        }

        Finish withDrive(double newDrive) {
            return new Finish(rmsDb, peakCeiling, fadeInMs, fadeOutMs, stereoWidth, roomMs, wet, newDrive, rightDelayMs);
        }

        Finish withPeak(double newPeak) {
            return new Finish(rmsDb, newPeak, fadeInMs, fadeOutMs, stereoWidth, roomMs, wet, drive, rightDelayMs);
        }
    }

    static long mixSeed(long seed, long salt) {
        long z = seed ^ (salt * 0x9E3779B97F4A7C15L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    static long hashString(String text) {
        long hash = 0xCBF29CE484222325L;
        for (int index = 0; index < text.length(); index++) {
            hash ^= text.charAt(index);
            hash *= 0x100000001B3L;
        }
        return hash;
    }

    static float[] alloc(int sampleRate, double seconds) {
        return new float[Math.max(1, (int) Math.round(sampleRate * Math.max(0.0, seconds)))];
    }

    static float[] allocFrames(int frames) {
        return new float[Math.max(1, frames)];
    }

    static double dbToLinear(double db) {
        return Math.pow(10.0, db / 20.0);
    }

    static double linearToDb(double linear) {
        return 20.0 * Math.log10(Math.max(1.0e-9, linear));
    }

    static void addTone(float[] out, int sampleRate, double startSeconds, double durationSeconds,
            double startHz, double endHz, double gain, double decaySeconds, double phaseOffset) {
        DspOscillators.addTone(out, sampleRate, startSeconds, durationSeconds, startHz, endHz,
                gain, decaySeconds, phaseOffset);
    }

    static void addChirp(float[] out, int sampleRate, double startSeconds, double durationSeconds,
            double startHz, double endHz, double gain, double decaySeconds, double attackSeconds,
            double phaseOffset, boolean exponential) {
        DspOscillators.addChirp(out, sampleRate, startSeconds, durationSeconds, startHz, endHz,
                gain, decaySeconds, attackSeconds, phaseOffset, exponential);
    }

    static void addModal(float[] out, int sampleRate, double startSeconds, double frequency,
            double decaySeconds, double gain, double phaseOffset, double pitchDropRatio,
            double pitchEnvDecay) {
        DspOscillators.addModal(out, sampleRate, startSeconds, frequency, decaySeconds, gain,
                phaseOffset, pitchDropRatio, pitchEnvDecay);
    }

    static void addModalBank(float[] out, int sampleRate, double startSeconds, double[] frequencies,
            double[] gains, double decaySeconds, SplitMix64 rng, double detune) {
        DspOscillators.addModalBank(out, sampleRate, startSeconds, frequencies, gains, decaySeconds, rng, detune);
    }

    static void addNoiseBurst(float[] out, SplitMix64 rng, int sampleRate, double startSeconds,
            double durationSeconds, double gain, double decaySeconds, double lowCutHz, double highCutHz) {
        DspOscillators.addNoiseBurst(out, rng, sampleRate, startSeconds, durationSeconds, gain,
                decaySeconds, lowCutHz, highCutHz);
    }

    static void addGranularImpacts(float[] out, SplitMix64 rng, int sampleRate, double startSeconds,
            double spreadSeconds, int grains, double gain, double lowCutHz, double highCutHz,
            double grainSeconds) {
        DspOscillators.addGranularImpacts(out, rng, sampleRate, startSeconds, spreadSeconds, grains,
                gain, lowCutHz, highCutHz, grainSeconds);
    }

    static void addThump(float[] out, int sampleRate, double startSeconds, double startHz,
            double endHz, double gain, double decaySeconds) {
        DspOscillators.addThump(out, sampleRate, startSeconds, startHz, endHz, gain, decaySeconds);
    }

    static void sweepFilter(float[] samples, int sampleRate, int mode, double startCutoff,
            double endCutoff, double q, double startSeconds, double durationSeconds) {
        DspFilters.sweepFilter(samples, sampleRate, mode, startCutoff, endCutoff, q, startSeconds, durationSeconds);
    }

    static double onePoleCoefficient(double cutoffHz, int sampleRate) {
        return DspFilters.onePoleCoefficient(cutoffHz, sampleRate);
    }

    static void biquadLowPass(float[] samples, int sampleRate, double cutoffHz, double q) {
        DspFilters.biquadLowPass(samples, sampleRate, cutoffHz, q);
    }

    static void biquadHighPass(float[] samples, int sampleRate, double cutoffHz, double q) {
        DspFilters.biquadHighPass(samples, sampleRate, cutoffHz, q);
    }

    static void biquadBandPass(float[] samples, int sampleRate, double cutoffHz, double q) {
        DspFilters.biquadBandPass(samples, sampleRate, cutoffHz, q);
    }

    static void dcBlock(float[] samples, int sampleRate) {
        DspFilters.dcBlock(samples, sampleRate);
    }

    static void saturate(float[] samples, double drive) {
        DspFilters.saturate(samples, drive);
    }

    static void fadeEdges(float[] samples, int sampleRate, double fadeInSeconds, double fadeOutSeconds) {
        DspFilters.fadeEdges(samples, sampleRate, fadeInSeconds, fadeOutSeconds);
    }

    static float[] seamlessLoop(float[] generated, int loopFrames, int fadeFrames, int sampleRate) {
        return DspFilters.seamlessLoop(generated, loopFrames, fadeFrames, sampleRate);
    }

    static double midiToHz(int midi) {
        return DspOscillators.midiToHz(midi);
    }

    static void addBell(float[] out, int sampleRate, double startSeconds, double durationSeconds,
            double hz, double gain, double decaySeconds) {
        DspOscillators.addBell(out, sampleRate, startSeconds, durationSeconds, hz, gain, decaySeconds);
    }

    static void addPad(float[] out, int sampleRate, double startSeconds, double durationSeconds,
            double hz, double gain, double attackSeconds, double releaseSeconds) {
        DspOscillators.addPad(out, sampleRate, startSeconds, durationSeconds, hz, gain, attackSeconds, releaseSeconds);
    }

    static PcmBuffer finish(float[] mono, int sampleRate, Finish finish) {
        return DspMastering.finish(mono, sampleRate, finish);
    }
}
