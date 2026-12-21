package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.audio.data.TrackData;

import java.util.List;
import java.util.Locale;

/**
 * 生物群系/环境氛围合成：无缝 4 秒风/水/熔岩/洞穴/水下/森林/下界/深冻/传送床，主题循环变体和一次性环境提示。长循环是通过无缝尾部折叠和适度的 DSP
 * 成本构建的，因此可以根据需要延迟合成。循环选择规则、时长、淡出与整理参数来自 {@code modvoxel:audio/tracks.json}。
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
        TrackData data = TrackData.get();
        String lower = kind.toLowerCase(Locale.ROOT);
        String loopId = resolveLoop(data.ambientLoopRules(), lower, data.ambientDefaultLoop());
        return synthesizeLoop(data.ambientLoop(loopId), sampleRate, seed);
    }

    private static PcmBuffer synthesizeLoop(TrackData.AmbientLoop loop, int sampleRate, long seed) {
        return switch (loop.type()) {
            case "wind_like" -> ambientWindLike(sampleRate, seed, loop);
            case "water" -> ambientWater(sampleRate, seed, loop);
            case "lava" -> ambientLava(sampleRate, seed, loop);
            case "cave" -> ambientCave(sampleRate, seed, loop);
            case "underwater" -> ambientUnderwater(sampleRate, seed, loop);
            case "nether" -> ambientNether(sampleRate, seed, loop);
            case "forest" -> ambientForest(sampleRate, seed, loop);
            case "deepfreeze" -> ambientDeepFreeze(sampleRate, seed, loop);
            case "portal" -> ambientPortal(sampleRate, seed, loop);
            case "rain" -> WeatherSynth.rain(sampleRate, new Dsp.SplitMix64(seed), loop);
            default -> throw new IllegalStateException("Unknown ambient loop type: " + loop.type());
        };
    }

    private static PcmBuffer ambientSubjectLoop(String subject, int sampleRate, long seed) {
        TrackData data = TrackData.get();
        String key = subject.toLowerCase(Locale.ROOT);
        String loopId = resolveLoop(data.ambientSubjectRules(), key, data.ambientDefaultSubjectLoop());
        return synthesizeLoop(data.ambientLoop(loopId), sampleRate, seed);
    }

    private static String resolveLoop(List<TrackData.AmbientLoopRule> rules, String key, String fallback) {
        for (TrackData.AmbientLoopRule rule : rules) {
            for (String keyword : rule.matchAny()) {
                if (key.contains(keyword)) {
                    return rule.loop();
                }
            }
        }
        return fallback;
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

    private static PcmBuffer ambientWindLike(int sampleRate, long seed, TrackData.AmbientLoop loop) {
        double loopSeconds = loop.durationSeconds();
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(loop.fadeSeconds() * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        double lp = 0.0;
        double lp2 = 0.0;
        double c1 = Dsp.onePoleCoefficient(loop.highCutHz() * 0.45, sampleRate);
        double c2 = Dsp.onePoleCoefficient(loop.highCutHz(), sampleRate);
        double lowHp = 0.0;
        double cHp = Dsp.onePoleCoefficient(loop.lowCutHz(), sampleRate);
        for (int index = 0; index < gen.length; index++) {
            double white = rng.nextSigned();
            lp += c1 * (white - lp);
            lp2 += c2 * (white - lp2);
            lowHp += cHp * (lp - lowHp);
            double t = index / (double) sampleRate;
            double gust = 0.55 + 0.28 * Math.sin(2.0 * Math.PI * t / loopSeconds)
                    + 0.17 * Math.sin(2.0 * Math.PI * 3.0 * t / loopSeconds + 0.9);
            gen[index] = (float) (((lp2 - lowHp) * 0.7 + lp * 0.3) * gust * loop.gainScale());
        }
        float[] generatedLoop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(generatedLoop, sampleRate, finish(loop.finish()));
    }

    private static PcmBuffer ambientWater(int sampleRate, long seed, TrackData.AmbientLoop loop) {
        double loopSeconds = loop.durationSeconds();
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(loop.fadeSeconds() * sampleRate);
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
        float[] generatedLoop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(generatedLoop, sampleRate, finish(loop.finish()));
    }

    private static PcmBuffer ambientLava(int sampleRate, long seed, TrackData.AmbientLoop loop) {
        double loopSeconds = loop.durationSeconds();
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(loop.fadeSeconds() * sampleRate);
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
        float[] generatedLoop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(generatedLoop, sampleRate, finish(loop.finish()));
    }

    private static PcmBuffer ambientCave(int sampleRate, long seed, TrackData.AmbientLoop loop) {
        double loopSeconds = loop.durationSeconds();
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(loop.fadeSeconds() * sampleRate);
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
        float[] generatedLoop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(generatedLoop, sampleRate, finish(loop.finish()));
    }

    private static PcmBuffer ambientUnderwater(int sampleRate, long seed, TrackData.AmbientLoop loop) {
        double loopSeconds = loop.durationSeconds();
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(loop.fadeSeconds() * sampleRate);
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
        float[] generatedLoop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(generatedLoop, sampleRate, finish(loop.finish()));
    }

    private static PcmBuffer ambientNether(int sampleRate, long seed, TrackData.AmbientLoop loop) {
        double loopSeconds = loop.durationSeconds();
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(loop.fadeSeconds() * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 38.0, 38.0, 0.26, 6.0, 0.0);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 57.0, 57.0, 0.14, 6.0, 0.7);
        Dsp.addNoiseBurst(gen, rng, sampleRate, 0.0, loopSeconds, 0.26, 4.0, 60.0, 700.0);
        for (int index = 0; index < 10; index++) {
            double start = rng.nextUnit() * (loopSeconds - 0.1);
            Dsp.addNoiseBurst(gen, rng, sampleRate, start, 0.06, 0.22, 0.02, 400.0, 2400.0);
        }
        float[] generatedLoop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(generatedLoop, sampleRate, finish(loop.finish()));
    }

    private static PcmBuffer ambientForest(int sampleRate, long seed, TrackData.AmbientLoop loop) {
        double loopSeconds = loop.durationSeconds();
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(loop.fadeSeconds() * sampleRate);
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
        float[] generatedLoop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(generatedLoop, sampleRate, finish(loop.finish()));
    }

    private static PcmBuffer ambientDeepFreeze(int sampleRate, long seed, TrackData.AmbientLoop loop) {
        double loopSeconds = loop.durationSeconds();
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(loop.fadeSeconds() * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        Dsp.addNoiseBurst(gen, rng, sampleRate, 0.0, loopSeconds, 0.32, 4.0, 300.0, 2600.0);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 46.0, 46.0, 0.2, 6.0, 0.0);
        for (int index = 0; index < 4; index++) {
            double start = index * 0.9 + rng.nextUnit() * 0.3;
            Dsp.addBell(gen, sampleRate, start, 0.9, 1320.0 + index * 220.0, 0.14, 0.3);
        }
        float[] generatedLoop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(generatedLoop, sampleRate, finish(loop.finish()));
    }

    private static PcmBuffer ambientPortal(int sampleRate, long seed, TrackData.AmbientLoop loop) {
        double loopSeconds = loop.durationSeconds();
        int loopFrames = (int) Math.round(loopSeconds * sampleRate);
        int fadeFrames = (int) Math.round(loop.fadeSeconds() * sampleRate);
        float[] gen = new float[loopFrames + fadeFrames];
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 52.0, 52.0, 0.26, 6.0, 0.0);
        Dsp.addTone(gen, sampleRate, 0.0, loopSeconds, 78.0, 78.0, 0.14, 6.0, 1.3);
        Dsp.addNoiseBurst(gen, rng, sampleRate, 0.0, loopSeconds, 0.26, 4.0, 180.0, 3600.0);
        for (int index = 0; index < 6; index++) {
            double start = index * 0.55;
            Dsp.addChirp(gen, sampleRate, start, 0.4, 360.0, 720.0, 0.14, 0.2, 0.08, index, true);
        }
        float[] generatedLoop = Dsp.seamlessLoop(gen, loopFrames, fadeFrames, sampleRate);
        return Dsp.finish(generatedLoop, sampleRate, finish(loop.finish()));
    }

    static Dsp.Finish finish(TrackData.FinishSpec spec) {
        return new Dsp.Finish(spec.rmsDb(), spec.peakCeiling(), spec.fadeInMs(), spec.fadeOutMs(),
                spec.stereoWidth(), spec.roomMs(), spec.wet(), spec.drive(), spec.rightDelayMs());
    }
}
