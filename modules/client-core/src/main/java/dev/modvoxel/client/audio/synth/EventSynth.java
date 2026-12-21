package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/** 突袭/村庄/不祥事件 ids 使用的事件/预兆和黄铜角家族提示。 */
final class EventSynth {

    private EventSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        String lower = kind.toLowerCase(Locale.ROOT);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        if (lower.contains("horn")) {
            float[] out = Dsp.alloc(sampleRate, 1.1);
            SynthFx.addBrass(out, sampleRate, rng, 0.0, 1.0, 147.0, 0.55);
            Dsp.addModal(out, sampleRate, 0.0, 294.0, 0.3, 0.2, 0.0, 0.0, 0.02);
            return Dsp.finish(out, sampleRate, new Dsp.Finish(-16.5, 0.9, 15.0, 90.0, 0.5, 380.0, 0.26, 1.1, 9.0));
        }
        float[] out = Dsp.alloc(sampleRate, 1.0);
        Dsp.addTone(out, sampleRate, 0.0, 0.95, 70.0, 58.0, 0.28, 0.5, 0.0);
        Dsp.addBell(out, sampleRate, 0.05, 0.7, 392.0, 0.26, 0.3);
        Dsp.addBell(out, sampleRate, 0.18, 0.6, 466.0, 0.2, 0.26);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.8, 0.18, 0.4, 200.0, 2200.0);
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-19.0, 0.84, 8.0, 40.0, 0.55, 380.0, 0.26, 0.6, 8.0));
    }
}
