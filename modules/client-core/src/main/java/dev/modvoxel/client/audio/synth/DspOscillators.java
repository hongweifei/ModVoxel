package dev.modvoxel.client.audio.synth;

/**
 * 确定性振荡器和瞬态 DSP 原语：线性调频/音调、递归模态谐振器、模态库、过滤噪声突发、颗粒冲击、重击声、铃声和垫音。对于调用者的预分配输出缓冲区，每个循环都是免分配的。
 */
final class DspOscillators {

    private DspOscillators() {
    }

    /** 添加具有线性频率滑翔和无咔嗒声起音/尾音的衰减正弦音。 */
    static void addTone(float[] out, int sampleRate, double startSeconds, double durationSeconds,
            double startHz, double endHz, double gain, double decaySeconds, double phaseOffset) {
        addChirp(out, sampleRate, startSeconds, durationSeconds, startHz, endHz, gain, decaySeconds,
                0.002, phaseOffset, false);
    }

    /**
     * 添加调频音调。当 {@code exponential} 为 true 时，音高从 {@code startHz} 指数级滑移至 {@code endHz}；否则呈线性。
     */
    static void addChirp(float[] out, int sampleRate, double startSeconds, double durationSeconds,
            double startHz, double endHz, double gain, double decaySeconds, double attackSeconds,
            double phaseOffset, boolean exponential) {
        int start = (int) Math.round(startSeconds * sampleRate);
        int frames = Math.max(1, (int) Math.round(durationSeconds * sampleRate));
        double phase = phaseOffset;
        double attack = Math.max(1.0e-5, Math.min(attackSeconds, durationSeconds * 0.5));
        double tailFrames = Math.min(frames, sampleRate * 0.008);
        for (int index = 0; index < frames; index++) {
            int target = start + index;
            double t = index / (double) sampleRate;
            double progress = index / (double) frames;
            double frequency = exponential
                    ? startHz * Math.pow(endHz / startHz, progress)
                    : startHz + (endHz - startHz) * progress;
            phase += 2.0 * Math.PI * frequency / sampleRate;
            if (target < 0 || target >= out.length) {
                continue;
            }
            double envelope = Math.exp(-t / Math.max(1.0e-4, decaySeconds));
            if (t < attack) {
                envelope *= 0.5 - 0.5 * Math.cos(Math.PI * t / attack);
            }
            double remaining = frames - index;
            if (remaining < tailFrames) {
                envelope *= remaining / tailFrames;
            }
            out[target] += (float) (Math.sin(phase) * gain * envelope);
        }
    }

    /**
     * 添加物理启发的模态谐振器：阻尼正弦曲线，具有可选的初始音调下降（张力释放）和轻微的相位偏移。
     */
    static void addModal(float[] out, int sampleRate, double startSeconds, double frequency,
            double decaySeconds, double gain, double phaseOffset, double pitchDropRatio,
            double pitchEnvDecay) {
        if (frequency <= 0.0 || frequency >= sampleRate * 0.48) {
            return;
        }
        int start = (int) Math.round(startSeconds * sampleRate);
        double duration = Math.max(0.02, decaySeconds * 5.0);
        int frames = Math.max(1, (int) Math.round(duration * sampleRate));
        double angular = 2.0 * Math.PI * frequency / sampleRate;
        double sinW = Math.sin(angular);
        double cosW = Math.cos(angular);
        double sinPhase = Math.sin(phaseOffset);
        double cosPhase = Math.cos(phaseOffset);
        double decayFactor = Math.exp(-1.0 / (Math.max(1.0e-4, decaySeconds) * sampleRate));
        double envelope = gain;
        int attackFrames = Math.min(frames / 2, (int) Math.round(Math.min(0.0025, duration * 0.1) * sampleRate));
        int tailFrames = Math.min(frames / 2, Math.max(1, (int) Math.round(sampleRate * 0.006)));
        for (int index = 0; index < frames; index++) {
            int target = start + index;
            double amp = envelope;
            if (index < attackFrames) {
                double progress = index / (double) attackFrames;
                amp *= progress * progress * (3.0 - 2.0 * progress);
            }
            int remaining = frames - index;
            if (remaining < tailFrames) {
                amp *= remaining / (double) tailFrames;
            }
            if (target >= 0 && target < out.length) {
                out[target] += (float) (sinPhase * amp);
            }
            double nextSin = sinPhase * cosW + cosPhase * sinW;
            double nextCos = cosPhase * cosW - sinPhase * sinW;
            sinPhase = nextSin;
            cosPhase = nextCos;
            envelope *= decayFactor;
        }
    }

    /** 添加一组带有轻微确定性失谐的模态分音。 */
    static void addModalBank(float[] out, int sampleRate, double startSeconds, double[] frequencies,
            double[] gains, double decaySeconds, Dsp.SplitMix64 rng, double detune) {
        for (int index = 0; index < frequencies.length; index++) {
            double frequency = frequencies[index] * (1.0 + (rng.nextUnit() - 0.5) * 2.0 * detune);
            double decay = decaySeconds * (0.55 + 0.9 / (1.0 + index * 0.35));
            addModal(out, sampleRate, startSeconds + rng.nextUnit() * 0.002, frequency, decay,
                    gains[index], rng.nextUnit() * Math.PI * 2.0, 0.015, 0.025);
        }
    }

    /**
     * 添加短暂的瞬态咔哒声/噪音颗粒（用于撞击和颗粒碎片）。局部频带由单极低通和随后的高通差值形成。
     */
    static void addNoiseBurst(float[] out, Dsp.SplitMix64 rng, int sampleRate, double startSeconds,
            double durationSeconds, double gain, double decaySeconds, double lowCutHz, double highCutHz) {
        int start = (int) Math.round(startSeconds * sampleRate);
        int frames = Math.max(1, (int) Math.round(durationSeconds * sampleRate));
        double lpState = 0.0;
        double hpState = 0.0;
        double lpCoefficient = DspFilters.onePoleCoefficient(highCutHz, sampleRate);
        double hpCoefficient = DspFilters.onePoleCoefficient(lowCutHz, sampleRate);
        int attackFrames = Math.max(1, Math.min(frames / 2, (int) Math.round(Math.min(0.0025, durationSeconds * 0.15) * sampleRate)));
        int tailFrames = Math.max(1, Math.min(frames / 2, (int) Math.round(sampleRate * 0.005)));
        double decayFactor = Math.exp(-1.0 / (Math.max(1.0e-4, decaySeconds) * sampleRate));
        double envelope = gain;
        boolean fullBand = highCutHz >= sampleRate * 0.45;
        for (int index = 0; index < frames; index++) {
            int target = start + index;
            double white = rng.nextSigned();
            lpState += lpCoefficient * (white - lpState);
            double highPassed = lpState - hpState;
            hpState += hpCoefficient * (lpState - hpState);
            double value = fullBand ? white : highPassed;
            double amp = envelope;
            if (index < attackFrames) {
                amp *= index / (double) attackFrames;
            }
            int remaining = frames - index;
            if (remaining < tailFrames) {
                amp *= remaining / (double) tailFrames;
            }
            if (target >= 0 && target < out.length) {
                out[target] += (float) (value * amp);
            }
            envelope *= decayFactor;
        }
    }

    /** 添加一些具有确定性定时和音高扩展的微影响（碎片/颗粒）。 */
    static void addGranularImpacts(float[] out, Dsp.SplitMix64 rng, int sampleRate, double startSeconds,
            double spreadSeconds, int grains, double gain, double lowCutHz, double highCutHz,
            double grainSeconds) {
        for (int index = 0; index < grains; index++) {
            double time = startSeconds + rng.nextUnit() * spreadSeconds;
            double localGain = gain * (0.45 + rng.nextUnit() * 0.55);
            double cutoff = lowCutHz + rng.nextUnit() * Math.max(1.0, highCutHz - lowCutHz);
            addNoiseBurst(out, rng, sampleRate, time, grainSeconds * (0.6 + rng.nextUnit() * 0.8),
                    localGain, grainSeconds * 0.35, cutoff * 0.55, Math.min(highCutHz * 1.4, cutoff * 2.6));
        }
    }

    /** 添加具有指数音高下降的低频重击声。 */
    static void addThump(float[] out, int sampleRate, double startSeconds, double startHz,
            double endHz, double gain, double decaySeconds) {
        addChirp(out, sampleRate, startSeconds, Math.max(0.05, decaySeconds * 5.0), startHz, endHz,
                gain, decaySeconds, 0.002, 0.0, true);
    }

    static double midiToHz(int midi) {
        return 440.0 * Math.pow(2.0, (midi - 69) / 12.0);
    }

    static void addBell(float[] out, int sampleRate, double startSeconds, double durationSeconds,
            double hz, double gain, double decaySeconds) {
        addModal(out, sampleRate, startSeconds, hz, decaySeconds, gain, 0.0, 0.0, 0.01);
        addModal(out, sampleRate, startSeconds, hz * 2.0, decaySeconds * 0.5, gain * 0.28, 0.4, 0.0, 0.01);
        addModal(out, sampleRate, startSeconds, hz * 3.01, decaySeconds * 0.34, gain * 0.13, 0.9, 0.0, 0.01);
    }

    static void addPad(float[] out, int sampleRate, double startSeconds, double durationSeconds,
            double hz, double gain, double attackSeconds, double releaseSeconds) {
        int start = (int) Math.round(startSeconds * sampleRate);
        int frames = Math.max(1, (int) Math.round(durationSeconds * sampleRate));
        double detune = 1.0035;
        // 循环振荡器避免了长焊盘层中的每个样本触发。
        double wA = 2.0 * Math.PI * hz / sampleRate;
        double wB = 2.0 * Math.PI * hz * detune / sampleRate;
        double wC = 2.0 * Math.PI * hz * 0.5 / sampleRate;
        double wA2 = wA * 2.0;
        double sinA = 0.0;
        double cosA = 1.0;
        double sinB = 0.0;
        double cosB = 1.0;
        double sinC = 0.0;
        double cosC = 1.0;
        double sinA2 = 0.0;
        double cosA2 = 1.0;
        double cosWA = Math.cos(wA);
        double sinWA = Math.sin(wA);
        double cosWB = Math.cos(wB);
        double sinWB = Math.sin(wB);
        double cosWC = Math.cos(wC);
        double sinWC = Math.sin(wC);
        double cosWA2 = Math.cos(wA2);
        double sinWA2 = Math.sin(wA2);
        int attackFrames = Math.max(1, Math.min(frames, (int) Math.round(attackSeconds * sampleRate)));
        int releaseFrames = Math.max(1, Math.min(frames, (int) Math.round(releaseSeconds * sampleRate)));
        for (int index = 0; index < frames; index++) {
            double envelope = 1.0;
            if (index < attackFrames) {
                double progress = index / (double) attackFrames;
                envelope = progress * progress * (3.0 - 2.0 * progress);
            }
            int remaining = frames - index;
            if (remaining < releaseFrames) {
                envelope = Math.min(envelope, remaining / (double) releaseFrames);
            }
            int target = start + index;
            if (target >= 0 && target < out.length) {
                double wave = sinA * 0.52 + sinB * 0.22 + sinA2 * 0.1 + sinC * 0.16;
                out[target] += (float) (wave * gain * envelope);
            }
            double nA = sinA * cosWA + cosA * sinWA;
            double nCosA = cosA * cosWA - sinA * sinWA;
            sinA = nA;
            cosA = nCosA;
            double nB = sinB * cosWB + cosB * sinWB;
            double nCosB = cosB * cosWB - sinB * sinWB;
            sinB = nB;
            cosB = nCosB;
            double nC = sinC * cosWC + cosC * sinWC;
            double nCosC = cosC * cosWC - sinC * sinWC;
            sinC = nC;
            cosC = nCosC;
            double nA2 = sinA2 * cosWA2 + cosA2 * sinWA2;
            double nCosA2 = cosA2 * cosWA2 - sinA2 * sinWA2;
            sinA2 = nA2;
            cosA2 = nCosA2;
        }
    }
}
