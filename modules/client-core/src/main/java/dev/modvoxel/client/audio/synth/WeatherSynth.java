package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/**
 * 天气合成：无缝 4 秒雨床、雪景委托、闪电裂纹、雷霆轰鸣。由天气系列和环境后备使用。
 */
final class WeatherSynth {

    private WeatherSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        String lower = kind.toLowerCase(Locale.ROOT);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        if (lower.contains("rain")) {
            return rain(sampleRate, rng);
        }
        if (lower.contains("snow")) {
            return AmbientSynth.ambientLoop("snow", sampleRate, seed);
        }
        if (lower.equals("lightning")) {
            float[] out = Dsp.alloc(sampleRate, 0.5);
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.16, 0.85, 0.025, 1200.0, 9500.0);
            Dsp.addThump(out, sampleRate, 0.0, 88.0, 34.0, 0.6, 0.16);
            Dsp.biquadHighPass(out, sampleRate, 180.0, 0.7);
            return Dsp.finish(out, sampleRate, new Dsp.Finish(-15.5, 0.92, 0.5, 12.0, 0.6, 300.0, 0.26, 1.2, 8.0));
        }
        // 雷
        float[] out = Dsp.alloc(sampleRate, 2.6);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.18, 0.9, 0.028, 1100.0, 9000.0);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.02, 2.3, 0.72, 0.68, 26.0, 1500.0);
        Dsp.addThump(out, sampleRate, 0.05, 76.0, 26.0, 0.72, 0.48);
        Dsp.biquadLowPass(out, sampleRate, 920.0, 0.7);
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-15.0, 0.92, 1.0, 40.0, 0.7, 650.0, 0.32, 1.2, 14.0));
    }

    static PcmBuffer rain(int sampleRate, Dsp.SplitMix64 rng) {
        double seconds = 4.0;
        double loopSeconds = 4.0;
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(0.25 * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.Svf filter = new Dsp.Svf();
        Dsp.SplitMix64 noise = new Dsp.SplitMix64(Dsp.mixSeed(rng.nextLong(), 0x7261696EL));
        for (int index = 0; index < gen.length; index++) {
            double white = noise.nextSigned();
            double band = filter.process(white, 1800.0, 0.7, sampleRate, 1);
            double t = index / (double) sampleRate;
            double gust = 0.72 + 0.28 * Math.sin(2.0 * Math.PI * t / loopSeconds);
            gen[index] = (float) ((white * 0.28 + band * 0.55) * gust);
        }
        for (int index = 0; index < 140; index++) {
            double start = rng.nextUnit() * (loopSeconds - 0.05);
            int pos = (int) (start * sampleRate);
            double hz = 1200.0 + rng.nextUnit() * 2600.0;
            int len = (int) (sampleRate * 0.012);
            for (int k = 0; k < len && pos + k < gen.length; k++) {
                double env = Math.exp(-k / (len * 0.3));
                gen[pos + k] += (float) (Math.sin(2.0 * Math.PI * hz * k / sampleRate) * env * 0.14);
            }
        }
        float[] loop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(loop, sampleRate, new Dsp.Finish(-23.0, 0.8, 10.0, 10.0, 0.75, 500.0, 0.24, 0.4, 12.0));
    }
}
