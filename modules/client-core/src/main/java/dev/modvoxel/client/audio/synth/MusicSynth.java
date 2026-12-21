package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/**
 * 原创程序音乐循环：菜单、世界日/夜、深度冷冻、水下和四个点唱机变体。曲目使用确定性和弦进行、附加打击垫、模态铃声/低音和可选的底鼓/帽子模式，呈现为立体声 8-12 秒循环。
 */
final class MusicSynth {

    private MusicSynth() {
    }

    static PcmBuffer synthesizeDisc(String kind, int sampleRate, long seed) {
        long hash = Dsp.mixSeed(seed, Dsp.hashString(kind));
        String[] tracks = {"jukebox_1", "jukebox_2", "jukebox_3", "jukebox_4"};
        return synthesize(tracks[(int) Math.floorMod(hash, tracks.length)], sampleRate, seed);
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        String lower = kind.toLowerCase(Locale.ROOT);
        long hash = Dsp.mixSeed(seed, Dsp.hashString(lower));
        if (lower.contains("menu") || lower.contains("creative") || lower.equals("credits")) {
            return trackMenu(sampleRate, hash);
        }
        if (lower.contains("under_water") || lower.contains("underwater")) {
            return trackUnderwater(sampleRate, hash);
        }
        if (lower.contains("nether") || lower.contains("deep_dark") || lower.contains("frozen")
                || lower.contains("snowy") || lower.contains("grove") || lower.contains("jagged")
                || lower.contains("dripstone") || lower.contains("sulfur") || lower.contains("deepfreeze")) {
            return trackDeepFreeze(sampleRate, hash);
        }
        if (lower.contains("night") || lower.contains("swamp") || lower.contains("badlands")
                || lower.contains("end") || lower.contains("dragon") || lower.contains("old_growth")) {
            return trackNight(sampleRate, hash);
        }
        if (lower.contains("jukebox")) {
            int variant = (int) Math.floorMod(hash, 4) + 1;
            String suffix = lower.substring(lower.lastIndexOf('_') + 1);
            try {
                variant = Math.max(1, Math.min(4, Integer.parseInt(suffix)));
            } catch (NumberFormatException ignored) {
                // 保留哈希变体
            }
            return trackJukebox(sampleRate, hash, variant);
        }
        if (lower.contains("game") || lower.contains("overworld") || lower.contains("day")) {
            return trackDay(sampleRate, hash);
        }
        return trackMenu(sampleRate, hash);
    }

    private static PcmBuffer trackMenu(int sampleRate, long hash) {
        int transpose = (int) Math.floorMod(hash, 3) * 2;
        return composeTrack(sampleRate, hash, 10.0, 2.5,
                new int[][] {
                        {60 + transpose, 64 + transpose, 67 + transpose, 71 + transpose},
                        {57 + transpose, 60 + transpose, 64 + transpose, 67 + transpose},
                        {53 + transpose, 57 + transpose, 60 + transpose, 64 + transpose},
                        {55 + transpose, 59 + transpose, 62 + transpose, 65 + transpose}},
                new int[] {72, 76, 79, 74, 71, 67, 72, 79},
                0.55, 0.55, 0.16, 0.14, false, true);
    }

    private static PcmBuffer trackDay(int sampleRate, long hash) {
        int transpose = (int) Math.floorMod(hash, 4);
        return composeTrack(sampleRate, hash, 12.0, 2.4,
                new int[][] {
                        {60 + transpose, 64 + transpose, 67 + transpose},
                        {57 + transpose, 60 + transpose, 64 + transpose},
                        {53 + transpose, 57 + transpose, 60 + transpose},
                        {55 + transpose, 59 + transpose, 62 + transpose},
                        {60 + transpose, 64 + transpose, 67 + transpose}, {57 + transpose, 60 + transpose, 64 + transpose}},
                new int[] {72, 74, 76, 79, 81, 79, 76, 74, 72, 71, 74, 79},
                0.38, 0.45, 0.28, 0.16, true, false);
    }

    private static PcmBuffer trackNight(int sampleRate, long hash) {
        int transpose = (int) Math.floorMod(hash, 3) - 1;
        return composeTrack(sampleRate, hash, 12.0, 3.0,
                new int[][] {
                        {57 + transpose, 60 + transpose, 64 + transpose},
                        {53 + transpose, 57 + transpose, 60 + transpose},
                        {48 + transpose, 52 + transpose, 55 + transpose},
                        {52 + transpose, 55 + transpose, 59 + transpose}},
                new int[] {76, 72, 74, 69, 72, 67, 71, 64},
                0.56, 0.4, 0.12, 0.1, false, false);
    }

    private static PcmBuffer trackDeepFreeze(int sampleRate, long hash) {
        int transpose = (int) Math.floorMod(hash, 3);
        float[] out = Dsp.alloc(sampleRate, 12.0);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(hash);
        double[] drone = {36 + transpose, 48 + transpose, 55 + transpose};
        for (double midi : drone) {
            Dsp.addPad(out, sampleRate, 0.0, 12.0, Dsp.midiToHz((int) midi), 0.16, 1.2, 2.0);
        }
        int[][] chords = {
                {60 + transpose, 63 + transpose, 67 + transpose},
                {57 + transpose, 60 + transpose, 64 + transpose},
                {55 + transpose, 59 + transpose, 62 + transpose},
                {53 + transpose, 57 + transpose, 60 + transpose}};
        for (int chord = 0; chord < chords.length; chord++) {
            double start = chord * 3.0;
            for (int note : chords[chord]) {
                Dsp.addPad(out, sampleRate, start, 3.3, Dsp.midiToHz(note), 0.09, 0.6, 0.9);
            }
        }
        for (int index = 0; index < 16; index++) {
            double time = index * 0.72 + rng.nextUnit() * 0.08;
            int midi = 72 + transpose + (index * 3) % 10;
            Dsp.addBell(out, sampleRate, time, 1.2, Dsp.midiToHz(midi), 0.16, 0.5);
        }
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 12.0, 0.12, 8.0, 200.0, 2400.0);
        Dsp.biquadLowPass(out, sampleRate, 5200.0, 0.7);
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-19.0, 0.86, 20.0, 40.0, 0.8, 1600.0, 0.3, 0.4, 14.0));
    }

    private static PcmBuffer trackUnderwater(int sampleRate, long hash) {
        float[] out = Dsp.alloc(sampleRate, 10.0);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(hash);
        int transpose = (int) Math.floorMod(hash, 3);
        int[][] chords = {
                {48 + transpose, 52 + transpose, 55 + transpose},
                {53 + transpose, 57 + transpose, 60 + transpose},
                {50 + transpose, 54 + transpose, 57 + transpose},
                {45 + transpose, 48 + transpose, 52 + transpose}};
        for (int chord = 0; chord < chords.length; chord++) {
            double start = chord * 2.5;
            for (int note : chords[chord]) {
                Dsp.addPad(out, sampleRate, start, 2.8, Dsp.midiToHz(note), 0.13, 0.8, 1.0);
            }
        }
        for (int index = 0; index < 8; index++) {
            double start = index * 1.15 + rng.nextUnit() * 0.2;
            double hz = 880.0 + index * 90.0;
            Dsp.addBell(out, sampleRate, start, 0.8, hz, 0.18, 0.35);
        }
        for (int index = 0; index < 20; index++) {
            double start = rng.nextUnit() * 9.2;
            double base = 240.0 + rng.nextUnit() * 320.0;
            Dsp.addChirp(out, sampleRate, start, 0.1, base, base * 1.4, 0.12, 0.05, 0.008, index, true);
        }
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 10.0, 0.16, 8.0, 80.0, 900.0);
        Dsp.biquadLowPass(out, sampleRate, 1800.0, 0.7);
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-19.5, 0.84, 20.0, 40.0, 0.8, 1200.0, 0.3, 0.4, 13.0));
    }

    private static PcmBuffer trackJukebox(int sampleRate, long hash, int variant) {
        int transpose = (variant * 2) % 5;
        double chordSeconds = variant % 2 == 0 ? 1.5 : 1.75;
        int[][] chords = switch (variant) {
            case 2 -> new int[][] {
                    {53 + transpose, 57 + transpose, 60 + transpose},
                    {58 + transpose, 62 + transpose, 65 + transpose},
                    {55 + transpose, 59 + transpose, 62 + transpose},
                    {50 + transpose, 54 + transpose, 57 + transpose}};
            case 3 -> new int[][] {
                    {55 + transpose, 59 + transpose, 62 + transpose},
                    {50 + transpose, 54 + transpose, 57 + transpose},
                    {48 + transpose, 52 + transpose, 55 + transpose},
                    {53 + transpose, 57 + transpose, 60 + transpose}};
            case 4 -> new int[][] {
                    {60 + transpose, 64 + transpose, 67 + transpose},
                    {55 + transpose, 59 + transpose, 62 + transpose},
                    {57 + transpose, 60 + transpose, 64 + transpose},
                    {53 + transpose, 57 + transpose, 60 + transpose}};
            default -> new int[][] {
                    {50 + transpose, 54 + transpose, 57 + transpose},
                    {55 + transpose, 59 + transpose, 62 + transpose},
                    {57 + transpose, 60 + transpose, 64 + transpose},
                    {52 + transpose, 55 + transpose, 59 + transpose}};
        };
        int[] melody = switch (variant) {
            case 2 -> new int[] {72, 74, 77, 81, 79, 77, 74, 72, 69, 72, 74, 77};
            case 3 -> new int[] {76, 79, 83, 86, 83, 79, 76, 74, 71, 74, 79, 76};
            case 4 -> new int[] {72, 76, 79, 84, 83, 79, 76, 74, 72, 76, 81, 79};
            default -> new int[] {69, 72, 74, 77, 76, 74, 72, 69, 70, 74, 77, 81};
        };
        return composeTrack(sampleRate, hash, 8.0, chordSeconds, chords, melody,
                0.25, 0.4, 0.3, 0.2, true, false);
    }

    private static PcmBuffer composeTrack(int sampleRate, long seed, double durationSeconds,
            double chordSeconds, int[][] chords, int[] melody, double melodyStep, double melodyGain,
            double padGain, double bassGain, boolean upbeat, boolean soft) {
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(Dsp.mixSeed(seed, 0x4D55534943L));
        float[] out = Dsp.alloc(sampleRate, durationSeconds);
        int chordCount = Math.min(chords.length, (int) Math.ceil(durationSeconds / chordSeconds));
        for (int chordIndex = 0; chordIndex < chordCount; chordIndex++) {
            double start = chordIndex * chordSeconds;
            double length = Math.min(chordSeconds + 0.45, durationSeconds - start);
            if (length <= 0.0) {
                break;
            }
            int[] chord = chords[chordIndex];
            for (int noteIndex = 0; noteIndex < chord.length; noteIndex++) {
                Dsp.addPad(out, sampleRate, start, length, Dsp.midiToHz(chord[noteIndex]),
                        padGain, 0.35, 0.7);
            }
            Dsp.addPad(out, sampleRate, start, length, Dsp.midiToHz(chord[0] - 12), padGain * 1.1, 0.25, 0.7);
            if (bassGain > 0.0) {
                int steps = Math.max(1, (int) Math.floor(chordSeconds / (upbeat ? 0.25 : 0.5)));
                for (int step = 0; step < steps; step++) {
                    double time = start + step * (upbeat ? 0.25 : 0.5);
                    if (time >= durationSeconds) {
                        break;
                    }
                    int bassMidi = chord[step % chord.length] - 24;
                    Dsp.addModal(out, sampleRate, time, Dsp.midiToHz(bassMidi), 0.14, bassGain, step * 0.3,
                            0.0, 0.02);
                }
            }
            if (upbeat) {
                // 自动点唱机曲目的轻踢/帽子模式。
                int beats = (int) Math.floor(chordSeconds / 0.375);
                for (int beat = 0; beat < beats; beat++) {
                    double time = start + beat * 0.375;
                    if (time >= durationSeconds) {
                        break;
                    }
                    if (beat % 4 == 0) {
                        Dsp.addThump(out, sampleRate, time, 110.0, 48.0, 0.28, 0.055);
                    } else {
                        Dsp.addNoiseBurst(out, rng, sampleRate, time, 0.035, 0.1, 0.012, 4500.0, 11000.0);
                    }
                }
            }
        }
        double melodyEnd = Math.min(durationSeconds, melodyStep * melody.length * 4.0);
        double time = 0.0;
        int noteIndex = 0;
        while (time < melodyEnd - 0.05) {
            int midi = melody[noteIndex % melody.length];
            if (soft) {
                Dsp.addBell(out, sampleRate, time, Math.max(0.4, melodyStep * 2.2), Dsp.midiToHz(midi),
                        melodyGain * (0.72 + rng.nextUnit() * 0.3), 0.34);
            } else {
                Dsp.addModal(out, sampleRate, time, Dsp.midiToHz(midi), 0.12, melodyGain * 0.8, 0.0, 0.0, 0.02);
                Dsp.addModal(out, sampleRate, time, Dsp.midiToHz(midi) * 2.0, 0.06, melodyGain * 0.25, 0.3, 0.0, 0.02);
                if (upbeat && noteIndex % 4 == 2) {
                    Dsp.addBell(out, sampleRate, time + 0.125, 0.3, Dsp.midiToHz(midi + 12), melodyGain * 0.3, 0.14);
                }
            }
            time += melodyStep;
            noteIndex++;
        }
        Dsp.biquadLowPass(out, sampleRate, soft ? 4800.0 : 6800.0, 0.7);
        return Dsp.finish(out, sampleRate, Dsp.Finish.music(soft ? -19.5 : -18.0));
    }
}
