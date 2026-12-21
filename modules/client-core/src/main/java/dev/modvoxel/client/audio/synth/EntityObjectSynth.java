package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

/**
 * 非生物实体声音合成：射弹、喷溅药水、闪电/雷霆、物品帧、矿车、船、TNT 保险丝、掉落物品提示、爆炸、消耗和交互动作。
 */
final class EntityObjectSynth {

    private EntityObjectSynth() {
    }

    static PcmBuffer explosion(int sampleRate, Dsp.SplitMix64 rng, double scale) {
        double duration = 1.1 * scale;
        float[] out = Dsp.alloc(sampleRate, duration);
        Dsp.addThump(out, sampleRate, 0.0, 110.0, 26.0, 0.8, 0.28);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration * 0.95, 0.85, duration * 0.28, 30.0, 2400.0);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.22, 0.55, 0.06, 350.0, 7000.0);
        Dsp.addGranularImpacts(out, rng, sampleRate, 0.06, duration * 0.5, 12, 0.22, 250.0, 5200.0, 0.03);
        Dsp.biquadLowPass(out, sampleRate, 620.0, 0.7);
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-14.5, 0.92, 1.0, 18.0, 0.65, 380.0, 0.3, 1.5, 10.0));
    }

    static PcmBuffer consume(int sampleRate, Dsp.SplitMix64 rng, boolean drink) {
        double duration = drink ? 0.42 : 0.36;
        float[] out = Dsp.alloc(sampleRate, duration);
        if (drink) {
            for (int index = 0; index < 3; index++) {
                double start = index * 0.11;
                Dsp.addChirp(out, sampleRate, start, 0.09, 520.0 - index * 60.0, 210.0, 0.45, 0.045, 0.008,
                        index * 0.5, true);
                Dsp.addNoiseBurst(out, rng, sampleRate, start, 0.06, 0.2, 0.03, 300.0, 1800.0);
            }
        } else {
            for (int index = 0; index < 3; index++) {
                double start = index * 0.1;
                Dsp.addNoiseBurst(out, rng, sampleRate, start, 0.07, 0.55, 0.025, 700.0, 3800.0);
                Dsp.addTone(out, sampleRate, start, 0.06, 190.0 + index * 25.0, 140.0, 0.22, 0.025, index);
            }
        }
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.1));
    }

    static PcmBuffer water(int sampleRate, Dsp.SplitMix64 rng, boolean swim) {
        double duration = swim ? 0.28 : 0.38;
        float[] out = Dsp.alloc(sampleRate, duration);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, swim ? 0.45 : 0.62, duration * 0.32,
                250.0, swim ? 2200.0 : 5200.0);
        for (int index = 0; index < (swim ? 2 : 5); index++) {
            double start = 0.02 + index * 0.04;
            double base = 380.0 + index * 110.0;
            Dsp.addChirp(out, sampleRate, start, 0.08, base, base * 1.6, 0.22, 0.035, 0.004, index, true);
        }
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.14));
    }

    static PcmBuffer equip(int sampleRate, Dsp.SplitMix64 rng) {
        float[] out = Dsp.alloc(sampleRate, 0.24);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.18, 0.35, 0.05, 500.0, 4200.0);
        Dsp.addModal(out, sampleRate, 0.02, 620.0, 0.04, 0.3, 0.0, 0.0, 0.01);
        Dsp.addModal(out, sampleRate, 0.06, 940.0, 0.03, 0.2, 0.4, 0.0, 0.01);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.1));
    }

    static PcmBuffer use(int sampleRate, Dsp.SplitMix64 rng, SoundArchetype archetype) {
        if (archetype == SoundArchetype.ITEM_FRAME) {
            return woodClick(sampleRate, rng);
        }
        float[] out = Dsp.alloc(sampleRate, 0.22);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.04, 0.35, 0.014, 900.0, 6500.0);
        Dsp.addModal(out, sampleRate, 0.0, 520.0, 0.035, 0.32, 0.0, 0.0, 0.01);
        Dsp.addThump(out, sampleRate, 0.0, 150.0, 80.0, 0.3, 0.05);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.1));
    }

    static PcmBuffer woodClick(int sampleRate, Dsp.SplitMix64 rng) {
        float[] out = Dsp.alloc(sampleRate, 0.18);
        Dsp.addModal(out, sampleRate, 0.0, 280.0, 0.05, 0.4, 0.0, 0.0, 0.01);
        Dsp.addModal(out, sampleRate, 0.0, 470.0, 0.03, 0.22, 0.3, 0.0, 0.01);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.04, 0.3, 0.014, 600.0, 3600.0);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.1));
    }

    static PcmBuffer minecart(int sampleRate, Dsp.SplitMix64 rng) {
        float[] out = Dsp.alloc(sampleRate, 0.35);
        for (int index = 0; index < 4; index++) {
            Dsp.addModal(out, sampleRate, index * 0.07, 320.0 + index * 40.0, 0.06, 0.28, index, 0.0, 0.01);
            Dsp.addNoiseBurst(out, rng, sampleRate, index * 0.07, 0.03, 0.2, 0.012, 800.0, 5200.0);
        }
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.16));
    }

    static PcmBuffer tnt(int sampleRate, Dsp.SplitMix64 rng) {
        float[] out = Dsp.alloc(sampleRate, 0.55);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.5, 0.5, 0.25, 2200.0, 9500.0);
        Dsp.addChirp(out, sampleRate, 0.0, 0.5, 900.0, 1600.0, 0.1, 0.3, 0.02, 0.0, true);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.1));
    }

    static PcmBuffer itemCue(int sampleRate, Dsp.SplitMix64 rng) {
        float[] out = Dsp.alloc(sampleRate, 0.22);
        Dsp.addBell(out, sampleRate, 0.0, 0.08, 784.0, 0.35, 0.045);
        Dsp.addBell(out, sampleRate, 0.05, 0.14, 1175.0, 0.4, 0.055);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.08));
    }

    static PcmBuffer whoosh(int sampleRate, Dsp.SplitMix64 rng, double duration, double gain) {
        float[] out = Dsp.alloc(sampleRate, duration);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, gain * 0.7, duration * 0.35, 500.0, 5200.0);
        Dsp.sweepFilter(out, sampleRate, 1, 1800.0, 520.0, 2.0, 0.0, duration);
        Dsp.addChirp(out, sampleRate, 0.0, duration * 0.6, 420.0, 260.0, gain * 0.25, duration * 0.18, 0.01, 0.0, true);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.12));
    }

    static PcmBuffer potionBreak(int sampleRate, Dsp.SplitMix64 rng) {
        float[] out = Dsp.alloc(sampleRate, 0.4);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.08, 0.55, 0.018, 1600.0, 9500.0);
        for (int index = 0; index < 5; index++) {
            Dsp.addModal(out, sampleRate, index * 0.01, 1800.0 + index * 420.0, 0.04, 0.25, index, 0.0, 0.01);
        }
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.02, 0.3, 0.35, 0.08, 250.0, 3600.0);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-17.5).withWet(0.16));
    }

    static PcmBuffer thunder(int sampleRate, Dsp.SplitMix64 rng) {
        float[] out = Dsp.alloc(sampleRate, 2.4);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.16, 0.9, 0.025, 1200.0, 9000.0);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.02, 2.2, 0.7, 0.65, 28.0, 1400.0);
        Dsp.addThump(out, sampleRate, 0.05, 74.0, 28.0, 0.7, 0.45);
        Dsp.biquadLowPass(out, sampleRate, 900.0, 0.7);
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-15.5, 0.9, 1.0, 30.0, 0.7, 600.0, 0.32, 1.2, 14.0));
    }
}
