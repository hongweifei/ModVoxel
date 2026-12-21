package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/**
 * 生物群系/环境氛围合成：无缝 4 秒风/水/熔岩/洞穴/水下/森林/下界/深冻/传送床，主题循环变体和一次性环境提示。长循环是通过无缝尾部折叠和适度的 DSP
 * 成本构建的，因此可以根据需要延迟合成。
 */
final class AmbientSynth {

    private AmbientSynth() {
    }

    static PcmBuffer synthesize(String[] parts, int sampleRate, long seed) {
        if (parts.length >= 3) {
            String subject = parts[1];
            String action = SynthPaths.join(parts, 2);
            if (subject.equals("underwater")) {
                if (action.contains("enter") || action.contains("exit")) {
                    return PlayerSynth.synthesize("splash", sampleRate, seed);
                }
                return ambientLoop("underwater", sampleRate, seed);
            }
            if (action.contains("addition") || action.equals("enter") || action.equals("exit")
                    || action.contains("rare")) {
                return ambientOneShot(subject, sampleRate, seed);
            }
            return ambientSubjectLoop(subject, sampleRate, seed);
        }
        String kind = SynthPaths.part(parts, 1, "wind");
        if (kind.equals("soul_escape")) {
            return Dsp.finish(SynthFx.fireCrackle(sampleRate, new Dsp.SplitMix64(seed), 0.6, 0.5),
                    sampleRate, Dsp.Finish.small(-21.0).withWet(0.3));
        }
        return ambientLoop(kind, sampleRate, seed);
    }

    static PcmBuffer ambientLoop(String kind, int sampleRate, long seed) {
        String k = kind.toLowerCase(Locale.ROOT);
        if (k.contains("underwater")) {
            return ambientUnderwater(sampleRate, seed);
        }
        if (k.contains("rain")) {
            return WeatherSynth.rain(sampleRate, new Dsp.SplitMix64(seed));
        }
        if (k.contains("snow")) {
            return ambientWindLike(sampleRate, seed, 0.65, 260.0, 1600.0, -25.0, false);
        }
        if (k.contains("deepfreeze")) {
            return ambientDeepFreeze(sampleRate, seed);
        }
        if (k.contains("forest")) {
            return ambientForest(sampleRate, seed);
        }
        if (k.contains("desert")) {
            return ambientWindLike(sampleRate, seed, 0.45, 320.0, 2600.0, -25.0, true);
        }
        if (k.contains("nether")) {
            return ambientNether(sampleRate, seed);
        }
        if (k.contains("water")) {
            return ambientWater(sampleRate, seed);
        }
        if (k.contains("lava")) {
            return ambientLava(sampleRate, seed);
        }
        if (k.contains("cave")) {
            return ambientCave(sampleRate, seed);
        }
        if (k.contains("portal")) {
            return ambientPortal(sampleRate, seed);
        }
        return ambientWindLike(sampleRate, seed, 0.5, 420.0, 2200.0, -24.0, false);
    }

    private static PcmBuffer ambientSubjectLoop(String subject, int sampleRate, long seed) {
        String key = subject.toLowerCase(Locale.ROOT);
        if (key.contains("basalt")) {
            return ambientWindLike(sampleRate, seed, 0.55, 180.0, 900.0, -24.0, false);
        }
        if (key.contains("crimson") || key.contains("warped")) {
            return ambientNether(sampleRate, seed);
        }
        if (key.contains("soul")) {
            return ambientCave(sampleRate, seed);
        }
        if (key.contains("underwater")) {
            return ambientUnderwater(sampleRate, seed);
        }
        return ambientNether(sampleRate, seed);
    }

    private static PcmBuffer ambientOneShot(String subject, int sampleRate, long seed) {
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(Dsp.mixSeed(seed, Dsp.hashString(subject)));
        float[] out = Dsp.alloc(sampleRate, 0.9);
        int choice = rng.nextInt(4);
        if (choice == 0) {
            // 滴
            Dsp.addChirp(out, sampleRate, 0.05, 0.12, 900.0, 1400.0, 0.34, 0.05, 0.006, 0.0, true);
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.02, 0.06, 0.16, 0.02, 800.0, 5200.0);
        } else if (choice == 1) {
            // 遥远的一缕
            Dsp.addChirp(out, sampleRate, 0.05, 0.7, 420.0, 280.0, 0.26, 0.4, 0.08, 0.0, true);
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.7, 0.2, 0.35, 200.0, 1800.0);
        } else if (choice == 2) {
            // 裂纹
            for (int index = 0; index < 5; index++) {
                Dsp.addNoiseBurst(out, rng, sampleRate, rng.nextUnit() * 0.6, 0.03, 0.2, 0.012, 700.0, 4200.0);
            }
        } else {
            // 怪异的钟声
            Dsp.addBell(out, sampleRate, 0.05, 0.6, 392.0 + rng.nextUnit() * 180.0, 0.26, 0.24);
        }
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-21.0, 0.78, 5.0, 30.0, 0.6, 400.0, 0.26, 0.5, 9.0));
    }

    private static PcmBuffer ambientWindLike(int sampleRate, long seed, double gainScale, double lowCut,
            double highCut, double rmsDb, boolean dry) {
        double loopSeconds = 4.0;
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(0.4 * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        double lp = 0.0;
        double lp2 = 0.0;
        double c1 = Dsp.onePoleCoefficient(highCut * 0.45, sampleRate);
        double c2 = Dsp.onePoleCoefficient(highCut, sampleRate);
        double lowHp = 0.0;
        double cHp = Dsp.onePoleCoefficient(lowCut, sampleRate);
        for (int index = 0; index < gen.length; index++) {
            double white = rng.nextSigned();
            lp += c1 * (white - lp);
            lp2 += c2 * (white - lp2);
            lowHp += cHp * (lp - lowHp);
            double t = index / (double) sampleRate;
            double gust = 0.55 + 0.28 * Math.sin(2.0 * Math.PI * t / loopSeconds)
                    + 0.17 * Math.sin(2.0 * Math.PI * 3.0 * t / loopSeconds + 0.9);
            gen[index] = (float) (((lp2 - lowHp) * 0.7 + lp * 0.3) * gust * gainScale);
        }
        float[] loop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(loop, sampleRate, new Dsp.Finish(rmsDb, 0.8, 12.0, 12.0,
                dry ? 0.35 : 0.7, dry ? 0.0 : 700.0, dry ? 0.0 : 0.3, 0.3, 12.0));
    }

    private static PcmBuffer ambientWater(int sampleRate, long seed) {
        double loopSeconds = 4.0;
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(0.3 * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        for (int index = 0; index < 34; index++) {
            double start = rng.nextUnit() * (loopSeconds - 0.2);
            double base = 300.0 + rng.nextUnit() * 520.0;
            Dsp.addChirp(gen, sampleRate, start, 0.12, base, base * (1.25 + rng.nextUnit() * 0.5),
                    0.16 + rng.nextUnit() * 0.12, 0.05, 0.004, index * 0.7, true);
        }
        Dsp.addNoiseBurst(gen, rng, sampleRate, 0.0, loopSeconds, 0.28, 4.0, 260.0, 2400.0);
        Dsp.biquadLowPass(gen, sampleRate, 4200.0, 0.7);
        float[] loop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(loop, sampleRate, new Dsp.Finish(-23.0, 0.8, 12.0, 12.0, 0.75, 550.0, 0.24, 0.4, 12.0));
    }

    private static PcmBuffer ambientLava(int sampleRate, long seed) {
        double loopSeconds = 4.0;
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(0.4 * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        double phase1 = 0.0;
        double phase2 = 0.0;
        double lp = 0.0;
        double c = Dsp.onePoleCoefficient(240.0, sampleRate);
        for (int index = 0; index < gen.length; index++) {
            double t = index / (double) sampleRate;
            phase1 += 2.0 * Math.PI * (48.0 + 4.0 * Math.sin(2.0 * Math.PI * t / loopSeconds)) / sampleRate;
            phase2 += 2.0 * Math.PI * 71.0 / sampleRate;
            double white = rng.nextSigned();
            lp += c * (white - lp);
            double mod = 0.65 + 0.35 * Math.sin(2.0 * Math.PI * 2.0 * t / loopSeconds + 0.6);
            gen[index] = (float) ((Math.sin(phase1) * 0.24 + Math.sin(phase2) * 0.12 + lp * 0.6) * mod);
        }
        for (int index = 0; index < 22; index++) {
            double start = rng.nextUnit() * (loopSeconds - 0.08);
            Dsp.addNoiseBurst(gen, rng, sampleRate, start, 0.05, 0.25, 0.016, 450.0, 2600.0);
        }
        Dsp.biquadLowPass(gen, sampleRate, 2600.0, 0.7);
        float[] loop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(loop, sampleRate, new Dsp.Finish(-21.0, 0.84, 12.0, 12.0, 0.7, 600.0, 0.24, 0.7, 12.0));
    }

    private static PcmBuffer ambientCave(int sampleRate, long seed) {
        double loopSeconds = 4.0;
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(0.4 * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 54.0, 54.0, 0.22, 6.0, 0.0);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 81.0, 81.0, 0.1, 6.0, 1.1);
        Dsp.addNoiseBurst(gen, rng, sampleRate, 0.0, loopSeconds, 0.18, 5.0, 120.0, 820.0);
        for (int index = 0; index < 3; index++) {
            double start = 0.4 + rng.nextUnit() * 2.8;
            Dsp.addChirp(gen, sampleRate, start, 0.16, 520.0 + rng.nextUnit() * 260.0,
                    380.0 + rng.nextUnit() * 180.0, 0.14, 0.07, 0.02, index, true);
        }
        float[] loop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(loop, sampleRate, new Dsp.Finish(-24.0, 0.75, 15.0, 15.0, 0.7, 900.0, 0.26, 0.4, 12.0));
    }

    private static PcmBuffer ambientUnderwater(int sampleRate, long seed) {
        double loopSeconds = 4.0;
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(0.35 * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        Dsp.addNoiseBurst(gen, rng, sampleRate, 0.0, loopSeconds, 0.3, 4.0, 80.0, 900.0);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 42.0, 42.0, 0.18, 6.0, 0.0);
        for (int index = 0; index < 18; index++) {
            double start = rng.nextUnit() * (loopSeconds - 0.15);
            double base = 240.0 + rng.nextUnit() * 420.0;
            Dsp.addChirp(gen, sampleRate, start, 0.1, base, base * 1.4, 0.2, 0.045, 0.006, index, true);
        }
        Dsp.biquadLowPass(gen, sampleRate, 1400.0, 0.7);
        float[] loop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(loop, sampleRate, new Dsp.Finish(-23.5, 0.78, 15.0, 15.0, 0.75, 700.0, 0.26, 0.4, 12.0));
    }

    private static PcmBuffer ambientNether(int sampleRate, long seed) {
        double loopSeconds = 4.0;
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(0.4 * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 38.0, 38.0, 0.26, 6.0, 0.0);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 57.0, 57.0, 0.14, 6.0, 0.7);
        Dsp.addNoiseBurst(gen, rng, sampleRate, 0.0, loopSeconds, 0.26, 4.0, 60.0, 700.0);
        for (int index = 0; index < 10; index++) {
            double start = rng.nextUnit() * (loopSeconds - 0.1);
            Dsp.addNoiseBurst(gen, rng, sampleRate, start, 0.06, 0.22, 0.02, 400.0, 2400.0);
        }
        float[] loop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(loop, sampleRate, new Dsp.Finish(-22.5, 0.82, 12.0, 12.0, 0.7, 650.0, 0.24, 0.6, 12.0));
    }

    private static PcmBuffer ambientForest(int sampleRate, long seed) {
        double loopSeconds = 4.0;
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(0.4 * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        Dsp.addNoiseBurst(gen, rng, sampleRate, 0.0, loopSeconds, 0.32, 4.0, 500.0, 4200.0);
        for (int index = 0; index < 16; index++) {
            double start = rng.nextUnit() * (loopSeconds - 0.25);
            double base = 1800.0 + rng.nextUnit() * 1500.0;
            Dsp.addChirp(gen, sampleRate, start, 0.07, base, base * (0.8 + rng.nextUnit() * 0.6),
                    0.14, 0.03, 0.005, index, true);
            if (rng.nextUnit() < 0.5) {
                Dsp.addChirp(gen, sampleRate, start + 0.08, 0.06, base * 1.2, base * 0.9, 0.1, 0.025, 0.005,
                        index + 0.5, true);
            }
        }
        float[] loop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(loop, sampleRate, new Dsp.Finish(-24.0, 0.76, 12.0, 12.0, 0.75, 650.0, 0.24, 0.35, 12.0));
    }

    private static PcmBuffer ambientDeepFreeze(int sampleRate, long seed) {
        double loopSeconds = 4.0;
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(0.4 * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        Dsp.addNoiseBurst(gen, rng, sampleRate, 0.0, loopSeconds, 0.32, 4.0, 300.0, 2600.0);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 46.0, 46.0, 0.2, 6.0, 0.0);
        for (int index = 0; index < 4; index++) {
            double start = index * 0.9 + rng.nextUnit() * 0.3;
            Dsp.addBell(gen, sampleRate, start, 0.9, 1320.0 + index * 220.0, 0.14, 0.3);
        }
        float[] loop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(loop, sampleRate, new Dsp.Finish(-24.0, 0.78, 15.0, 15.0, 0.75, 900.0, 0.28, 0.35, 12.0));
    }

    private static PcmBuffer ambientPortal(int sampleRate, long seed) {
        double loopSeconds = 4.0;
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(0.35 * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 52.0, 52.0, 0.26, 6.0, 0.0);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 78.0, 78.0, 0.14, 6.0, 1.3);
        Dsp.addNoiseBurst(gen, rng, sampleRate, 0.0, loopSeconds, 0.26, 4.0, 180.0, 3600.0);
        for (int index = 0; index < 6; index++) {
            double start = index * 0.55;
            Dsp.addChirp(gen, sampleRate, start, 0.4, 360.0, 720.0, 0.14, 0.2, 0.08, index, true);
        }
        float[] loop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(loop, sampleRate, new Dsp.Finish(-22.5, 0.8, 15.0, 15.0, 0.75, 800.0, 0.26, 0.5, 12.0));
    }
}
