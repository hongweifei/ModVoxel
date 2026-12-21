package dev.modvoxel.client.audio.synth;

/**
 * 多个声音系列使用共享原始合成纹理：冒泡的水声、火焰爆裂声、熔岩床和黄铜喇叭声部。从历史整体库和材质合成器中提取，因此每种效果都有一个实现。
 */
final class SynthFx {

    private SynthFx() {
    }

    static void addBubbles(float[] out, int sampleRate, Dsp.SplitMix64 rng, double spread, int count,
            double gain) {
        for (int index = 0; index < count; index++) {
            double start = rng.nextUnit() * Math.max(0.01, spread);
            double base = 360.0 + rng.nextUnit() * 520.0;
            double duration = 0.04 + rng.nextUnit() * 0.06;
            Dsp.addChirp(out, sampleRate, start, duration, base, base * (1.25 + rng.nextUnit() * 0.5),
                    gain * (0.6 + rng.nextUnit() * 0.5), duration * 0.45, 0.004, index * 0.4, true);
        }
    }

    static float[] fireCrackle(int sampleRate, Dsp.SplitMix64 rng, double seconds, double gain) {
        float[] out = Dsp.alloc(sampleRate, seconds);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, seconds, 0.3 * gain, seconds * 0.5, 150.0, 2400.0);
        int pops = (int) Math.max(4, seconds * 22);
        for (int index = 0; index < pops; index++) {
            Dsp.addNoiseBurst(out, rng, sampleRate, rng.nextUnit() * Math.max(0.01, seconds - 0.03),
                    0.02 + rng.nextUnit() * 0.02, 0.22 * gain, 0.008, 900.0, 6000.0);
        }
        return out;
    }

    static float[] moltenLavaSound(int sampleRate, Dsp.SplitMix64 rng) {
        float[] out = Dsp.alloc(sampleRate, 0.55);
        Dsp.addThump(out, sampleRate, 0.0, 100.0, 42.0, 0.45, 0.12);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.45, 0.4, 0.16, 50.0, 700.0);
        for (int index = 0; index < 5; index++) {
            Dsp.addNoiseBurst(out, rng, sampleRate, rng.nextUnit() * 0.35, 0.04, 0.26, 0.016, 500.0, 2600.0);
        }
        Dsp.addTone(out, sampleRate, 0.0, 0.5, 66.0, 46.0, 0.28, 0.18, 0.0);
        return out;
    }

    static void addBrass(float[] out, int sampleRate, Dsp.SplitMix64 rng, double startSeconds,
            double durationSeconds, double hz, double gain) {
        int start = (int) Math.round(startSeconds * sampleRate);
        int frames = Math.max(1, (int) Math.round(durationSeconds * sampleRate));
        double phase = 0.0;
        double vibratoPhase = 0.0;
        double attack = 0.07;
        for (int index = 0; index < frames; index++) {
            int target = start + index;
            if (target < 0 || target >= out.length) {
                continue;
            }
            double t = index / (double) sampleRate;
            double remaining = durationSeconds - t;
            vibratoPhase += 2.0 * Math.PI * 5.2 / sampleRate;
            double v = 1.0 + Math.sin(vibratoPhase) * 0.006;
            phase += 2.0 * Math.PI * hz * v / sampleRate;
            double wave = Math.sin(phase) * 0.55 + Math.sin(phase * 2.0) * 0.28
                    + Math.sin(phase * 3.0) * 0.16 + Math.sin(phase * 4.0) * 0.08;
            double env = Math.min(1.0, t / attack) * Math.min(1.0, remaining / 0.12);
            env *= 0.82 + 0.18 * Math.exp(-t / 0.25);
            out[target] += (float) (wave * env * gain);
        }
        Dsp.addNoiseBurst(out, rng, sampleRate, startSeconds, Math.min(0.08, durationSeconds),
                gain * 0.14, 0.03, 500.0, 3200.0);
    }

    /** 未知模组声音 ID 的确定性通用后备提示。 */
    static dev.modvoxel.api.sound.PcmBuffer genericCue(dev.modvoxel.api.ResourceLocation id, int rate, long seed) {
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(Dsp.mixSeed(seed, Dsp.hashString(id.toString())));
        double base = 320.0 + rng.nextUnit() * 520.0;
        float[] out = Dsp.alloc(rate, 0.2);
        Dsp.addModal(out, rate, 0.0, base, 0.05, 0.4, 0.0, 0.0, 0.01);
        Dsp.addModal(out, rate, 0.0, base * 1.5, 0.035, 0.18, 0.3, 0.0, 0.01);
        Dsp.addNoiseBurst(out, rng, rate, 0.0, 0.06, 0.16, 0.016, 600.0, 4200.0);
        return Dsp.finish(out, rate, Dsp.Finish.small(-20.0).withWet(0.1));
    }
}
