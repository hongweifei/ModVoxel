package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.audio.data.TrackData;

import java.util.Locale;

/**
 * 原创程序音乐循环：菜单、世界日/夜、深度冷冻、水下和四个点唱机变体。曲目使用确定性和弦进行、附加打击垫、模态铃声/低音和可选的底鼓/帽子模式，呈现为立体声 8-12 秒循环。
 * 选择顺序、和弦、旋律、增益、音色整理参数来自 {@code modvoxel:audio/tracks.json}；DSP/随机/整理管线保留在代码中。
 */
final class MusicSynth {

    private MusicSynth() {
    }

    static PcmBuffer synthesizeDisc(String kind, int sampleRate, long seed) {
        TrackData data = TrackData.get();
        TrackData.JukeboxConfig jukebox = data.jukebox();
        long hash = Dsp.mixSeed(seed, Dsp.hashString(kind));
        int variant = jukebox.minVariant() + Math.floorMod(hash, jukebox.defaultVariantModulo());
        return synthesize(jukebox.trackPrefix() + variant, sampleRate, seed);
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        TrackData data = TrackData.get();
        String lower = kind.toLowerCase(Locale.ROOT);
        long hash = Dsp.mixSeed(seed, Dsp.hashString(lower));
        TrackData.MusicTrack track = null;
        for (TrackData.MusicSelectionRule rule : data.musicRules()) {
            if (!containsAny(lower, rule.matchAny()) && !rule.exactAny().contains(lower)) {
                continue;
            }
            if (rule.jukebox()) {
                track = data.musicTrack(selectJukeboxTrack(data, lower, hash));
            } else {
                track = data.musicTrack(rule.track());
            }
            break;
        }
        if (track == null) {
            track = data.musicTrack(data.musicDefaultTrack());
        }
        if (track instanceof TrackData.ComposeTrack compose) {
            return composeTrack(compose, sampleRate, hash);
        }
        if (track instanceof TrackData.DeepfreezeTrack deepfreeze) {
            return trackDeepfreeze(deepfreeze, sampleRate, hash);
        }
        if (track instanceof TrackData.UnderwaterTrack underwater) {
            return trackUnderwater(underwater, sampleRate, hash);
        }
        throw new IllegalStateException("Unknown music track type: " + track.getClass().getName());
    }

    private static String selectJukeboxTrack(TrackData data, String lower, long hash) {
        TrackData.JukeboxConfig jukebox = data.jukebox();
        int variant = jukebox.minVariant() + Math.floorMod(hash, jukebox.defaultVariantModulo());
        String suffix = lower.substring(lower.lastIndexOf('_') + 1);
        try {
            variant = Math.max(jukebox.minVariant(),
                    Math.min(jukebox.maxVariant(), Integer.parseInt(suffix)));
        } catch (NumberFormatException ignored) {
            // 保留哈希变体
        }
        return jukebox.trackPrefix() + variant;
    }

    private static PcmBuffer composeTrack(TrackData.ComposeTrack track, int sampleRate, long hash) {
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(Dsp.mixSeed(hash, track.seedSalt()));
        int transpose = Math.floorMod(hash, track.transposeModulo()) * track.transposeMultiplier()
                + track.transposeOffset();
        int[][] chords = track.chords();
        int[] melody = track.melody();
        double durationSeconds = track.durationSeconds();
        double chordSeconds = track.chordSeconds();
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
                Dsp.addPad(out, sampleRate, start, length, Dsp.midiToHz(chord[noteIndex] + transpose),
                        track.padGain(), 0.35, 0.7);
            }
            Dsp.addPad(out, sampleRate, start, length, Dsp.midiToHz(chord[0] + transpose - 12),
                    track.padGain() * 1.1, 0.25, 0.7);
            if (track.bassGain() > 0.0) {
                int steps = Math.max(1, (int) Math.floor(chordSeconds / (track.upbeat() ? 0.25 : 0.5)));
                for (int step = 0; step < steps; step++) {
                    double time = start + step * (track.upbeat() ? 0.25 : 0.5);
                    if (time >= durationSeconds) {
                        break;
                    }
                    int bassMidi = chord[step % chord.length] + transpose - 24;
                    Dsp.addModal(out, sampleRate, time, Dsp.midiToHz(bassMidi), 0.14, track.bassGain(),
                            step * 0.3, 0.0, 0.02);
                }
            }
            if (track.upbeat()) {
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
        double melodyStep = track.melodyStep();
        double melodyEnd = Math.min(durationSeconds, melodyStep * melody.length * 4.0);
        double time = 0.0;
        int noteIndex = 0;
        while (time < melodyEnd - 0.05) {
            int midi = melody[noteIndex % melody.length];
            if (track.soft()) {
                Dsp.addBell(out, sampleRate, time, Math.max(0.4, melodyStep * 2.2), Dsp.midiToHz(midi),
                        track.melodyGain() * (0.72 + rng.nextUnit() * 0.3), 0.34);
            } else {
                Dsp.addModal(out, sampleRate, time, Dsp.midiToHz(midi), 0.12, track.melodyGain() * 0.8,
                        0.0, 0.0, 0.02);
                Dsp.addModal(out, sampleRate, time, Dsp.midiToHz(midi) * 2.0, 0.06,
                        track.melodyGain() * 0.25, 0.3, 0.0, 0.02);
                if (track.upbeat() && noteIndex % 4 == 2) {
                    Dsp.addBell(out, sampleRate, time + 0.125, 0.3, Dsp.midiToHz(midi + 12),
                            track.melodyGain() * 0.3, 0.14);
                }
            }
            time += melodyStep;
            noteIndex++;
        }
        Dsp.biquadLowPass(out, sampleRate, track.lowPassHz(), 0.7);
        return Dsp.finish(out, sampleRate, finish(track.finish()));
    }

    private static PcmBuffer trackDeepfreeze(TrackData.DeepfreezeTrack track, int sampleRate, long hash) {
        int transpose = Math.floorMod(hash, track.transposeModulo());
        double durationSeconds = track.durationSeconds();
        float[] out = Dsp.alloc(sampleRate, durationSeconds);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(hash);
        for (int midi : track.droneMidi()) {
            Dsp.addPad(out, sampleRate, 0.0, durationSeconds, Dsp.midiToHz(midi + transpose),
                    track.dronePadGain(), track.dronePadAttackSeconds(), track.dronePadReleaseSeconds());
        }
        int[][] chords = track.chords();
        for (int chordIndex = 0; chordIndex < chords.length; chordIndex++) {
            double start = chordIndex * track.chordStepSeconds();
            for (int note : chords[chordIndex]) {
                Dsp.addPad(out, sampleRate, start, track.chordPadDurationSeconds(),
                        Dsp.midiToHz(note + transpose), track.chordPadGain(), track.chordPadAttackSeconds(),
                        track.chordPadReleaseSeconds());
            }
        }
        for (int index = 0; index < track.bellCount(); index++) {
            double time = index * track.bellStepSeconds() + rng.nextUnit() * track.bellJitterSeconds();
            int midi = track.bellMidiBase() + transpose
                    + (index * track.bellMidiStep()) % track.bellMidiSpan();
            Dsp.addBell(out, sampleRate, time, track.bellDurationSeconds(), Dsp.midiToHz(midi),
                    track.bellGain(), track.bellDecaySeconds());
        }
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, track.noiseDurationSeconds(), track.noiseGain(),
                track.noiseDecaySeconds(), track.noiseLowHz(), track.noiseHighHz());
        Dsp.biquadLowPass(out, sampleRate, track.lowPassHz(), track.lowPassQ());
        return Dsp.finish(out, sampleRate, finish(track.finish()));
    }

    private static PcmBuffer trackUnderwater(TrackData.UnderwaterTrack track, int sampleRate, long hash) {
        int transpose = Math.floorMod(hash, track.transposeModulo());
        double durationSeconds = track.durationSeconds();
        float[] out = Dsp.alloc(sampleRate, durationSeconds);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(hash);
        int[][] chords = track.chords();
        for (int chordIndex = 0; chordIndex < chords.length; chordIndex++) {
            double start = chordIndex * track.chordStepSeconds();
            for (int note : chords[chordIndex]) {
                Dsp.addPad(out, sampleRate, start, track.padDurationSeconds(),
                        Dsp.midiToHz(note + transpose), track.padGain(), track.padAttackSeconds(),
                        track.padReleaseSeconds());
            }
        }
        for (int index = 0; index < track.bellCount(); index++) {
            double start = index * track.bellStartStepSeconds()
                    + rng.nextUnit() * track.bellStartJitterSeconds();
            double hz = track.bellBaseHz() + index * track.bellStepHz();
            Dsp.addBell(out, sampleRate, start, track.bellDurationSeconds(), hz, track.bellGain(),
                    track.bellDecaySeconds());
        }
        for (int index = 0; index < track.chirpCount(); index++) {
            double start = rng.nextUnit() * track.chirpSpreadStartSeconds();
            double base = track.chirpBaseHz() + rng.nextUnit() * track.chirpBaseRangeHz();
            Dsp.addChirp(out, sampleRate, start, track.chirpDurationSeconds(), base,
                    base * track.chirpFrequencyRatio(), track.chirpGain(), track.chirpDecaySeconds(),
                    track.chirpAttackSeconds(), index, true);
        }
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, track.noiseDurationSeconds(), track.noiseGain(),
                track.noiseDecaySeconds(), track.noiseLowHz(), track.noiseHighHz());
        Dsp.biquadLowPass(out, sampleRate, track.lowPassHz(), track.lowPassQ());
        return Dsp.finish(out, sampleRate, finish(track.finish()));
    }

    private static boolean containsAny(String value, java.util.List<String> keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static Dsp.Finish finish(TrackData.FinishSpec spec) {
        return new Dsp.Finish(spec.rmsDb(), spec.peakCeiling(), spec.fadeInMs(), spec.fadeOutMs(),
                spec.stereoWidth(), spec.roomMs(), spec.wet(), spec.drive(), spec.rightDelayMs());
    }
}
