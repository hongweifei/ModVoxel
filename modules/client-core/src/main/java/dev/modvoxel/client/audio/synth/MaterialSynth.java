package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/**
 * 音频块材料和交互式音频块动作的分层物理建模合成：模态谐振器组、过滤噪声激励、颗粒碎片冲击、音调下降的重击声、饱和度、早期反射和短梳混响，然后是 RMS 归一化和软峰值限制。每种材料都有独特的光谱/衰减曲线；动作会改变能量、阻尼、粒度和持续时间。
 */
final class MaterialSynth {

    private MaterialSynth() {
    }

    static PcmBuffer synthesize(MaterialKind material, String action, int sampleRate, long seed) {
        String normalized = normalizeAction(action);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(Dsp.mixSeed(seed, material.ordinal() * 0x9E3779B97F4A7C15L));
        MaterialProfiles.Profile profile = MaterialProfiles.profile(material);
        double variation = 0.97 + rng.nextUnit() * 0.06;
        double actionDuration = switch (normalized) {
            case "break" -> profile.duration();
            case "place" -> profile.duration() * 0.58;
            case "step" -> profile.duration() * 0.46;
            case "hit" -> profile.duration() * 0.34;
            case "fall" -> profile.duration() * 1.15;
            case "land" -> profile.duration() * 0.85;
            case "open" -> 0.58;
            case "close" -> 0.48;
            case "use" -> 0.42;
            case "chime" -> 0.85;
            case "click" -> 0.14;
            case "fill" -> 0.5;
            case "empty" -> 0.45;
            default -> profile.duration() * 0.6;
        };
        double energy = switch (normalized) {
            case "step" -> 0.5;
            case "hit" -> 0.68;
            case "place" -> 0.82;
            case "fall", "land" -> 1.08;
            default -> 1.0;
        };
        float[] out = Dsp.alloc(sampleRate, actionDuration);
        double pitch = profile.pitch() * variation * switch (normalized) {
            case "step" -> 0.92;
            case "hit" -> 1.06;
            case "place" -> 1.0;
            case "fall", "land" -> 0.86;
            default -> 1.0;
        };
        double decayScale = switch (normalized) {
            case "break" -> 1.0;
            case "place" -> 0.68;
            case "step" -> 0.48;
            case "hit" -> 0.36;
            case "fall", "land" -> 1.1;
            default -> 0.85;
        };

        boolean special = synthesizeInteractive(out, material, normalized, profile, sampleRate, rng, pitch, energy);
        if (!special) {
            double[] freqs = new double[profile.modalFreqs().length];
            for (int index = 0; index < freqs.length; index++) {
                freqs[index] = profile.modalFreqs()[index] * pitch;
            }
            Dsp.addModalBank(out, sampleRate, 0.0, freqs, profile.modalGains(),
                    profile.modalDecay() * decayScale, rng, 0.025);
            if (profile.noiseGain() > 0.0) {
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, actionDuration * 0.9,
                        profile.noiseGain() * energy, profile.noiseDecay() * decayScale,
                        profile.noiseLow(), profile.noiseHigh());
            }
            if (profile.thumpGain() > 0.0) {
                Dsp.addThump(out, sampleRate, 0.0, profile.thumpStart() * pitch, profile.thumpEnd() * pitch,
                        profile.thumpGain() * energy, profile.thumpDecay() * decayScale);
            }
            if (profile.clickGain() > 0.0) {
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.025, profile.clickGain() * energy,
                        0.008, 1400.0, 9000.0);
            }
            int grains = switch (normalized) {
                case "break" -> profile.grains();
                case "fall", "land" -> Math.max(2, profile.grains() - 1);
                case "place" -> Math.max(1, profile.grains() / 2);
                case "hit" -> 1;
                case "step" -> 1;
                default -> 0;
            };
            if (grains > 0) {
                Dsp.addGranularImpacts(out, rng, sampleRate, 0.02, actionDuration * 0.5, grains,
                        0.16 * energy, profile.noiseLow(), Math.min(12000.0, profile.noiseHigh() * 1.3),
                        profile.grainSeconds());
            }
            if (material == MaterialKind.WATER || material == MaterialKind.LAVA) {
                SynthFx.addBubbles(out, sampleRate, rng, actionDuration * 0.6, material == MaterialKind.LAVA ? 4 : 6,
                        material == MaterialKind.LAVA ? 0.22 : 0.16);
            }
            if (material == MaterialKind.LAVA) {
                Dsp.addTone(out, sampleRate, 0.0, actionDuration, 58.0, 40.0, 0.5, 0.22, 0.0);
            }
        }
        // 多孔/结晶材料具有较短的共振尾部和空间。
        Dsp.Finish finish = Dsp.Finish.impact(profile.rmsDb())
                .withWet(profile.wet())
                .withDrive(profile.drive());
        return Dsp.finish(out, sampleRate, finish);
    }

    private static boolean synthesizeInteractive(float[] out, MaterialKind material, String action,
            MaterialProfiles.Profile profile, int sampleRate, Dsp.SplitMix64 rng, double pitch, double energy) {
        if (material == MaterialKind.DOOR || material == MaterialKind.TRAPDOOR || material == MaterialKind.CHEST
                || material == MaterialKind.BARREL || material == MaterialKind.COPPER_CHEST
                || material == MaterialKind.FURNACE) {
            if (action.equals("open") || action.equals("close")) {
                boolean opening = action.equals("open");
                double duration = Math.min(0.7, out.length / (double) sampleRate);
                double startHz = opening ? 210.0 : 520.0;
                double endHz = opening ? 560.0 : 190.0;
                // 吱吱声：窄带共振噪声扫描加上铰链音。
                float[] creak = Dsp.alloc(sampleRate, duration);
                Dsp.addNoiseBurst(creak, rng, sampleRate, 0.0, duration, 0.5, duration * 0.6, 250.0, 3600.0);
                Dsp.sweepFilter(creak, sampleRate, 1, startHz, endHz, 9.0, 0.0, duration);
                for (int index = 0; index < out.length && index < creak.length; index++) {
                    out[index] += creak[index] * 1.8f;
                }
                double hingePitch = material == MaterialKind.TRAPDOOR ? 1.35 : 1.0;
                Dsp.addChirp(out, sampleRate, 0.0, duration * 0.8, startHz * 1.8 * pitch * hingePitch,
                        endHz * 1.8 * pitch * hingePitch, 0.16, duration * 0.35, 0.02, 0.0, true);
                double latchTime = opening ? duration * 0.78 : 0.02;
                Dsp.addModal(out, sampleRate, latchTime, (material == MaterialKind.COPPER_CHEST ? 980.0 : 740.0) * pitch,
                        0.03, 0.32, 0.0, 0.0, 0.01);
                Dsp.addNoiseBurst(out, rng, sampleRate, latchTime, 0.03, 0.28, 0.012, 1400.0, 7000.0);
                Dsp.addThump(out, sampleRate, opening ? 0.0 : duration * 0.65, 120.0 * pitch, 62.0 * pitch,
                        0.42 * energy, 0.055);
                return true;
            }
            if (action.equals("use") || action.equals("click")) {
                double duration = Math.min(0.45, out.length / (double) sampleRate);
                Dsp.addModal(out, sampleRate, 0.0, 640.0 * pitch, 0.035, 0.35, 0.0, 0.0, 0.01);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.04, 0.32, 0.014, 900.0, 6500.0);
                if (material == MaterialKind.FURNACE) {
                    Dsp.addNoiseBurst(out, rng, sampleRate, 0.04, duration, 0.25, 0.18, 120.0, 1400.0);
                    Dsp.addTone(out, sampleRate, 0.0, duration, 84.0, 70.0, 0.2, 0.2, 0.0);
                } else if (material == MaterialKind.CHEST || material == MaterialKind.BARREL
                        || material == MaterialKind.COPPER_CHEST) {
                    Dsp.addThump(out, sampleRate, 0.0, 150.0 * pitch, 80.0 * pitch, 0.4, 0.06);
                }
                return true;
            }
        }
        if (material == MaterialKind.ANVIL) {
            if (action.equals("open") || action.equals("close") || action.equals("use")
                    || action.equals("chime") || action.equals("click")) {
                double duration = out.length / (double) sampleRate;
                double[] freqs = {340.0 * pitch, 820.0 * pitch, 1390.0 * pitch, 2180.0 * pitch, 3240.0 * pitch};
                double[] gains = {0.5, 0.36, 0.26, 0.18, 0.11};
                Dsp.addModalBank(out, sampleRate, 0.0, freqs, gains, 0.42, rng, 0.012);
                Dsp.addThump(out, sampleRate, 0.0, 140.0 * pitch, 64.0 * pitch, 0.5, 0.07);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.06, 0.35, 0.02, 1200.0, 8000.0);
                Dsp.addModal(out, sampleRate, Math.min(0.12, duration * 0.3), 1960.0 * pitch, 0.08, 0.2, 0.0, 0.0, 0.01);
                return true;
            }
        }
        if (material == MaterialKind.BREWING) {
            double duration = out.length / (double) sampleRate;
            SynthFx.addBubbles(out, sampleRate, rng, duration * 0.9, 10, 0.2);
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.22, duration * 0.5, 250.0, 1800.0);
            Dsp.addModal(out, sampleRate, 0.02, 980.0 * pitch, 0.09, 0.18, 0.0, 0.0, 0.01);
            Dsp.addModal(out, sampleRate, 0.12, 1320.0 * pitch, 0.08, 0.12, 0.4, 0.0, 0.01);
            return true;
        }
        if (material == MaterialKind.ENCHANTING) {
            double duration = out.length / (double) sampleRate;
            int notes = 6;
            for (int index = 0; index < notes; index++) {
                double time = index * (duration * 0.12);
                double hz = Dsp.midiToHz(72 + (index * 5) % 12 + index) * pitch;
                Dsp.addBell(out, sampleRate, time, Math.max(0.25, duration - time), hz, 0.26, 0.16);
            }
            Dsp.addPad(out, sampleRate, 0.0, duration, Dsp.midiToHz(60) * pitch, 0.16, 0.12, 0.25);
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.14, duration * 0.5, 1800.0, 7500.0);
            return true;
        }
        if (material == MaterialKind.PORTAL) {
            double duration = out.length / (double) sampleRate;
            Dsp.addPad(out, sampleRate, 0.0, duration, 62.0 * pitch, 0.35, 0.2, 0.3);
            Dsp.addPad(out, sampleRate, 0.0, duration, 93.0 * pitch, 0.2, 0.2, 0.3);
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.35, duration * 0.8, 180.0, 4200.0);
            Dsp.sweepFilter(out, sampleRate, 1, 260.0, 1900.0, 3.5, 0.0, duration);
            for (int index = 0; index < 5; index++) {
                Dsp.addChirp(out, sampleRate, index * duration * 0.17, 0.18, 420.0 + index * 70.0,
                        760.0 + index * 90.0, 0.18, 0.09, 0.02, index, true);
            }
            return true;
        }
        if (action.equals("chime")) {
            double duration = out.length / (double) sampleRate;
            int count = material == MaterialKind.GLASS || material == MaterialKind.CALCITE ? 5 : 4;
            for (int index = 0; index < count; index++) {
                double hz = (620.0 + index * 310.0 + rng.nextUnit() * 120.0) * pitch;
                Dsp.addBell(out, sampleRate, index * 0.045, Math.max(0.25, duration - index * 0.045),
                        hz, 0.3, 0.16);
            }
            return true;
        }
        if (action.equals("click")) {
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.03, 0.4, 0.01, 1100.0, 7500.0);
            Dsp.addModal(out, sampleRate, 0.0, 560.0 * pitch, 0.025, 0.35, 0.0, 0.0, 0.01);
            return true;
        }
        if (action.equals("fill") || action.equals("empty")) {
            double duration = out.length / (double) sampleRate;
            SynthFx.addBubbles(out, sampleRate, rng, duration * 0.8, 8, 0.2);
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.4, duration * 0.4, 300.0, 3600.0);
            return true;
        }
        return false;
    }

    private static String normalizeAction(String action) {
        if (action == null || action.isBlank()) {
            return "break";
        }
        String lower = action.toLowerCase(Locale.ROOT);
        if (lower.contains("break") || lower.contains("destroy")) {
            return "break";
        }
        if (lower.contains("place") || lower.contains("spawn")) {
            return "place";
        }
        if (lower.contains("step") || lower.contains("gallop")) {
            return "step";
        }
        if (lower.contains("fall")) {
            return "fall";
        }
        if (lower.contains("land")) {
            return "land";
        }
        if (lower.contains("hit") || lower.contains("crack") || lower.contains("break")) {
            return "hit";
        }
        if (lower.contains("open") || lower.contains("close") || lower.contains("use")
                || lower.contains("chime") || lower.contains("resonate") || lower.contains("click")
                || lower.contains("fill") || lower.contains("empty")) {
            for (String candidate : new String[] {"open", "close", "chime", "click", "fill", "empty", "use"}) {
                if (lower.contains(candidate)) {
                    return candidate;
                }
            }
        }
        return "use";
    }

}
