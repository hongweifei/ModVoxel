package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.audio.data.TrackData;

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
            return rain(sampleRate, rng, TrackData.get().ambientLoop("rain"));
        }
        if (lower.contains("snow")) {
            return AmbientSynth.ambientLoop("snow", sampleRate, seed);
        }
        if (lower.equals("lightning")) {
            return RecipeSynth.synthesize("weather", "lightning", sampleRate, seed);
        }
        return RecipeSynth.synthesize("weather", "thunder", sampleRate, seed);
    }

    static PcmBuffer rain(int sampleRate, Dsp.SplitMix64 rng, TrackData.AmbientLoop loop) {
        double seconds = loop.durationSeconds();
        double loopSeconds = loop.durationSeconds();
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(loop.fadeSeconds() * sampleRate);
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
        float[] generatedLoop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(generatedLoop, sampleRate, AmbientSynth.finish(loop.finish()));
    }
}
