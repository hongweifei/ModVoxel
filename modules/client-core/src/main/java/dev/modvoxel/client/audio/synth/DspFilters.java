package dev.modvoxel.client.audio.synth;

/**
 * 就地过滤、包络/淡入淡出和循环折叠 DSP 助手：Chamberlin SVF 扫描、RBJ 双二阶、单极平滑、DC 阻塞、tanh 饱和度和升余弦淡入淡出/无缝循环。
 */
final class DspFilters {

    private DspFilters() {
    }

    /** 将包络调制状态变量滤波器应用于适当的缓冲区。 */
    static void sweepFilter(float[] samples, int sampleRate, int mode, double startCutoff,
            double endCutoff, double q, double startSeconds, double durationSeconds) {
        Dsp.Svf filter = new Dsp.Svf();
        int start = Math.max(0, (int) Math.round(startSeconds * sampleRate));
        int frames = Math.min(samples.length - start, Math.max(1, (int) Math.round(durationSeconds * sampleRate)));
        if (frames <= 0) {
            return;
        }
        for (int index = 0; index < frames; index++) {
            double progress = index / (double) frames;
            double cutoff = startCutoff * Math.pow(endCutoff / startCutoff, progress);
            samples[start + index] = (float) filter.process(samples[start + index], cutoff, q, sampleRate, mode);
        }
    }

    static double onePoleCoefficient(double cutoffHz, int sampleRate) {
        if (cutoffHz <= 0.0) {
            return 1.0;
        }
        double clamped = Math.min(cutoffHz, sampleRate * 0.45);
        return 1.0 - Math.exp(-2.0 * Math.PI * clamped / sampleRate);
    }

    /** 就地 RBJ 双二阶滤波器。 */
    static void biquadLowPass(float[] samples, int sampleRate, double cutoffHz, double q) {
        applyBiquad(samples, sampleRate, cutoffHz, q, 0);
    }

    static void biquadHighPass(float[] samples, int sampleRate, double cutoffHz, double q) {
        applyBiquad(samples, sampleRate, cutoffHz, q, 1);
    }

    static void biquadBandPass(float[] samples, int sampleRate, double cutoffHz, double q) {
        applyBiquad(samples, sampleRate, cutoffHz, q, 2);
    }

    private static void applyBiquad(float[] samples, int sampleRate, double cutoffHz, double q, int type) {
        double frequency = Math.min(cutoffHz, sampleRate * 0.45);
        double omega = 2.0 * Math.PI * frequency / sampleRate;
        double sin = Math.sin(omega);
        double cos = Math.cos(omega);
        double alpha = sin / (2.0 * Math.max(0.1, q));
        double b0;
        double b1;
        double b2;
        switch (type) {
            case 0 -> {
                b0 = (1.0 - cos) * 0.5;
                b1 = 1.0 - cos;
                b2 = (1.0 - cos) * 0.5;
            }
            case 1 -> {
                b0 = (1.0 + cos) * 0.5;
                b1 = -(1.0 + cos);
                b2 = (1.0 + cos) * 0.5;
            }
            default -> {
                b0 = alpha;
                b1 = 0.0;
                b2 = -alpha;
            }
        }
        double a0 = 1.0 + alpha;
        double a1 = -2.0 * cos;
        double a2 = 1.0 - alpha;
        double x1 = 0.0;
        double x2 = 0.0;
        double y1 = 0.0;
        double y2 = 0.0;
        for (int index = 0; index < samples.length; index++) {
            double x = samples[index];
            double y = (b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2) / a0;
            samples[index] = (float) y;
            x2 = x1;
            x1 = x;
            y2 = y1;
            y1 = y;
        }
    }

    /** 通过温和的单极高通（~18 Hz）消除 DC 偏移。 */
    static void dcBlock(float[] samples, int sampleRate) {
        double coefficient = onePoleCoefficient(18.0, sampleRate);
        double previousInput = 0.0;
        double previousOutput = 0.0;
        for (int index = 0; index < samples.length; index++) {
            double input = samples[index];
            double output = input - previousInput + (1.0 - coefficient) * previousOutput;
            previousInput = input;
            previousOutput = output;
            samples[index] = (float) output;
        }
    }

    /** 带驱动的软饱和（tanh）；温暖瞬态而无需硬削波。 */
    static void saturate(float[] samples, double drive) {
        if (drive <= 0.0) {
            return;
        }
        double norm = 1.0 / Math.tanh(Math.max(0.01, drive));
        for (int index = 0; index < samples.length; index++) {
            double x = samples[index] * drive;
            samples[index] = (float) (Math.tanh(x) * norm);
        }
    }

    /** 在两端应用升余弦淡入淡出，以保证开头和结尾无点击声。 */
    static void fadeEdges(float[] samples, int sampleRate, double fadeInSeconds, double fadeOutSeconds) {
        int fadeIn = Math.min(samples.length / 2, (int) Math.round(sampleRate * Math.max(0.0, fadeInSeconds)));
        int fadeOut = Math.min(samples.length / 2, (int) Math.round(sampleRate * Math.max(0.0, fadeOutSeconds)));
        for (int index = 0; index < fadeIn; index++) {
            double gain = 0.5 - 0.5 * Math.cos(Math.PI * index / fadeIn);
            samples[index] *= (float) gain;
        }
        for (int index = 0; index < fadeOut; index++) {
            double gain = 0.5 - 0.5 * Math.cos(Math.PI * index / fadeOut);
            samples[samples.length - 1 - index] *= (float) gain;
        }
    }

    /**
     * 通过将生成的尾部淡入淡出到头部来无缝地制作固定的缓冲区循环。输入必须比返回的循环长至少 {@code fadeFrames}。
     */
    static float[] seamlessLoop(float[] generated, int loopFrames, int fadeFrames, int sampleRate) {
        int fade = Math.min(fadeFrames, Math.max(1, loopFrames / 4));
        float[] loop = new float[loopFrames];
        if (generated.length < loopFrames + fade) {
            System.arraycopy(generated, 0, loop, 0, Math.min(generated.length, loopFrames));
            fadeEdges(loop, sampleRate, 0.005, 0.005);
            return loop;
        }
        System.arraycopy(generated, 0, loop, 0, loopFrames - fade);
        for (int index = 0; index < fade; index++) {
            double blend = 0.5 - 0.5 * Math.cos(Math.PI * index / fade);
            int loopIndex = loopFrames - fade + index;
            loop[loopIndex] = (float) (generated[loopIndex] * (1.0 - blend)
                    + generated[loopFrames + index] * blend);
        }
        fadeEdges(loop, sampleRate, 0.004, 0.004);
        return loop;
    }
}
