package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

/**
 * 响度/峰值安全整理管线：可选饱和度、单声道/立体声扩展，带 Haas/早期反射和短梳/全通混响、DC 阻塞、边缘淡出、RMS 归一化和软峰值限制。
 */
final class DspMastering {

    private DspMastering() {
    }

    /**
     * 将单声道信号完成为单声道或立体声 {@link PcmBuffer}：可选饱和度、早期反射/梳状混响立体声阶段、DC 阻塞、无点击淡入淡出、RMS 归一化和软峰值限制。
     */
    static PcmBuffer finish(float[] mono, int sampleRate, Dsp.Finish finish) {
        if (finish.drive() > 0.0) {
            DspFilters.saturate(mono, finish.drive());
        }
        boolean stereo = finish.stereoWidth() > 0.0 || finish.wet() > 0.0;
        if (!stereo) {
            DspFilters.dcBlock(mono, sampleRate);
            DspFilters.fadeEdges(mono, sampleRate, finish.fadeInMs() / 1000.0, finish.fadeOutMs() / 1000.0);
            normalizeRmsPeak(mono, null, finish.rmsDb(), finish.peakCeiling());
            return new PcmBuffer(sampleRate, mono);
        }
        float[] left = new float[mono.length];
        float[] right = new float[mono.length];
        System.arraycopy(mono, 0, left, 0, mono.length);
        System.arraycopy(mono, 0, right, 0, mono.length);
        applyStereoStage(mono, left, right, sampleRate, finish);
        DspFilters.dcBlock(left, sampleRate);
        DspFilters.dcBlock(right, sampleRate);
        DspFilters.fadeEdges(left, sampleRate, finish.fadeInMs() / 1000.0, finish.fadeOutMs() / 1000.0);
        DspFilters.fadeEdges(right, sampleRate, finish.fadeInMs() / 1000.0, finish.fadeOutMs() / 1000.0);
        normalizeRmsPeak(left, right, finish.rmsDb(), finish.peakCeiling());
        return new PcmBuffer(sampleRate, left, right);
    }

    private static void applyStereoStage(float[] mono, float[] left, float[] right, int sampleRate,
            Dsp.Finish finish) {
        int frames = mono.length;
        double width = Math.max(0.0, Math.min(1.0, finish.stereoWidth()));
        double rightDelaySamples = finish.rightDelayMs() * 0.001 * sampleRate;
        // 微妙的哈斯延迟 + 互补的早期反射创造了无相位泥的宽度。
        int haas = (int) Math.round(rightDelaySamples);
        for (int index = 0; index < frames; index++) {
            if (index >= haas) {
                right[index] = (float) (right[index] * (1.0 - width * 0.35) + mono[index - haas] * width * 0.35);
            }
        }
        double[] earlyMs = {7.1, 11.3, 17.9, 23.7};
        double[] earlyGain = {0.26, 0.2, 0.14, 0.1};
        for (int tap = 0; tap < earlyMs.length; tap++) {
            int delayLeft = (int) Math.round(earlyMs[tap] * 0.001 * sampleRate);
            int delayRight = (int) Math.round((earlyMs[tap] + 0.9 + tap * 0.4) * 0.001 * sampleRate);
            double gain = earlyGain[tap] * width;
            for (int index = delayLeft; index < frames; index++) {
                left[index] += (float) (mono[index - delayLeft] * gain);
            }
            for (int index = delayRight; index < frames; index++) {
                right[index] += (float) (mono[index - delayRight] * gain * (tap % 2 == 0 ? 0.85 : 1.0));
            }
        }
        if (finish.wet() > 0.0 && finish.roomMs() > 0.0) {
            float[] wetLeft = new float[frames];
            float[] wetRight = new float[frames];
            reverbPair(left, right, wetLeft, wetRight, sampleRate, finish.roomMs());
            double wet = finish.wet();
            double dry = 1.0 - wet * 0.4;
            for (int index = 0; index < frames; index++) {
                left[index] = (float) (left[index] * dry + wetLeft[index] * wet);
                right[index] = (float) (right[index] * dry + wetRight[index] * wet);
            }
        }
    }

    /** 用于立体声空间化的短施罗德式梳状/全通混响。 */
    private static void reverbPair(float[] inputLeft, float[] inputRight, float[] wetLeft, float[] wetRight,
            int sampleRate, double roomMs) {
        double scale = Math.max(0.15, Math.min(4.0, roomMs / 300.0));
        double[] baseDelaysMs = {29.7, 37.1, 41.1, 43.7};
        double[] feedback = {0.72, 0.68, 0.64, 0.6};
        for (int comb = 0; comb < baseDelaysMs.length; comb++) {
            double delayMs = baseDelaysMs[comb] * scale;
            int delayLeft = Math.max(1, (int) Math.round(delayMs * 0.001 * sampleRate));
            int delayRight = Math.max(1, (int) Math.round((delayMs + 1.1 + comb * 0.3) * 0.001 * sampleRate));
            double fb = Math.min(0.86, feedback[comb] * (0.65 + 0.35 * Math.min(1.0, roomMs / 600.0)));
            float[] bufferLeft = new float[delayLeft];
            float[] bufferRight = new float[delayRight];
            int posLeft = 0;
            int posRight = 0;
            for (int index = 0; index < inputLeft.length; index++) {
                double in = (inputLeft[index] + inputRight[index]) * 0.5;
                float delayedLeft = bufferLeft[posLeft];
                float delayedRight = bufferRight[posRight];
                bufferLeft[posLeft] = (float) (in + delayedLeft * fb);
                bufferRight[posRight] = (float) (in + delayedRight * fb);
                posLeft = (posLeft + 1) % delayLeft;
                posRight = (posRight + 1) % delayRight;
                wetLeft[index] += delayedLeft * 0.25f;
                wetRight[index] += delayedRight * 0.25f;
            }
        }
        // 每个通道一个全通扩散级。
        allPass(wetLeft, sampleRate, 5.0 * scale, 0.5);
        allPass(wetRight, sampleRate, 6.1 * scale, 0.5);
    }

    private static void allPass(float[] samples, int sampleRate, double delayMs, double gain) {
        int delay = Math.max(1, (int) Math.round(delayMs * 0.001 * sampleRate));
        if (delay >= samples.length) {
            return;
        }
        float[] buffer = new float[delay];
        int pos = 0;
        for (int index = 0; index < samples.length; index++) {
            float delayed = buffer[pos];
            float input = samples[index];
            float output = (float) (-gain * input + delayed);
            buffer[pos] = (float) (input + gain * output);
            pos = (pos + 1) % delay;
            samples[index] = output;
        }
    }

    /** RMS-标准化然后软限制两个通道低于上限。 */
    static void normalizeRmsPeak(float[] left, float[] right, double rmsDb, double peakCeiling) {
        for (int index = 0; index < left.length; index++) {
            if (!Float.isFinite(left[index])) {
                left[index] = 0.0f;
            }
        }
        if (right != null) {
            for (int index = 0; index < right.length; index++) {
                if (!Float.isFinite(right[index])) {
                    right[index] = 0.0f;
                }
            }
        }
        double targetRms = Dsp.dbToLinear(rmsDb);
        double ceiling = Math.max(0.05, Math.min(1.0, peakCeiling));
        for (int pass = 0; pass < 2; pass++) {
            double sum = 0.0;
            int count = 0;
            for (float value : left) {
                sum += value * value;
            }
            count += left.length;
            if (right != null) {
                for (float value : right) {
                    sum += value * value;
                }
                count += right.length;
            }
            double rms = count == 0 ? 0.0 : Math.sqrt(sum / count);
            if (!Double.isFinite(rms) || rms < 1.0e-9) {
                return;
            }
            double gain = targetRms / rms;
            for (int index = 0; index < left.length; index++) {
                left[index] = (float) (left[index] * gain);
            }
            if (right != null) {
                for (int index = 0; index < right.length; index++) {
                    right[index] = (float) (right[index] * gain);
                }
            }
            softLimit(left, ceiling);
            if (right != null) {
                softLimit(right, ceiling);
            }
            // 如果限制器削减了太多响度，则又一个化妆+限制通道会收敛。
            double limitedSum = 0.0;
            int limitedCount = 0;
            for (float value : left) {
                limitedSum += value * value;
            }
            limitedCount += left.length;
            if (right != null) {
                for (float value : right) {
                    limitedSum += value * value;
                }
                limitedCount += right.length;
            }
            double limitedRms = Math.sqrt(limitedSum / Math.max(1, limitedCount));
            if (limitedRms >= targetRms * 0.82 || pass == 1) {
                break;
            }
        }
    }

    /** 平滑的软拐点限制器可将任何输入映射到 {@code [-ceiling, ceiling]}。 */
    static void softLimit(float[] samples, double ceiling) {
        double knee = ceiling * 0.68;
        double span = Math.max(1.0e-5, ceiling - knee);
        for (int index = 0; index < samples.length; index++) {
            double value = samples[index];
            double magnitude = Math.abs(value);
            if (magnitude > knee) {
                double limited = knee + span * Math.tanh((magnitude - knee) / span);
                samples[index] = (float) Math.copySign(limited, value);
            }
        }
    }
}
