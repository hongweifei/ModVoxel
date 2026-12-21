package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.audio.data.ArchetypeData;

/**
 * 特定于原型的生物/动作合成（骷髅碰撞声、苦力怕嘶嘶声、蜘蛛吱吱声、粘液挤压声、蜜蜂嗡嗡声、鸟鸣声、水生咔哒声、守护者/恶魂/烈焰/魔像/守望者风格和生物脚步/跳跃）。对于一般的有声生物，回落到
 * {@link EntityVoiceSynth}。
 */
final class EntityCreatureSynth {

    private EntityCreatureSynth() {
    }

    static PcmBuffer creature(SoundArchetype archetype, String family, int sampleRate,
            Dsp.SplitMix64 rng, double subjectPitch, double subjectFormant) {
        ArchetypeData data = ArchetypeData.get();
        ArchetypeData.CreatureHandler handler = data.creatureHandler(archetype);
        if (handler == null) {
            return EntityVoiceSynth.voiceCreature(archetype, family, sampleRate, rng, subjectPitch, subjectFormant);
        }
        return switch (handler) {
            case CLATTER -> clatter(sampleRate, rng, family, subjectPitch);
            case HISS -> hiss(sampleRate, rng, family);
            case CHITTER -> chitter(sampleRate, rng, family, subjectPitch);
            case SQUISH -> squish(sampleRate, rng, family, subjectPitch, data.isHotSquish(archetype));
            case BUZZ -> buzz(sampleRate, rng, family);
            case CHIRPS -> chirps(sampleRate, rng, family, data.chirpsPitchScale(archetype));
            case AQUATIC -> aquatic(sampleRate, rng, family, archetype);
            case GUARDIAN -> guardian(sampleRate, rng, family);
            case WAIL -> wail(sampleRate, rng, family, subjectPitch);
            case BLAZE -> blaze(sampleRate, rng, family);
            case DEEP_ROAR -> deepRoar(sampleRate, rng, family, archetype, subjectPitch);
            case CREAK -> creak(sampleRate, rng, family);
            case BREEZE -> breeze(sampleRate, rng, family);
            case CHIME_VOICE -> chimeVoice(sampleRate, rng, family, data.isVexChime(archetype));
            case GOLEM -> golem(sampleRate, rng, family, subjectPitch);
        };
    }

    static PcmBuffer movement(SoundArchetype archetype, String family, int sampleRate,
            Dsp.SplitMix64 rng, double subjectPitch) {
        ArchetypeData.Movement data = ArchetypeData.get().movement();
        double duration = family.equals("jump") ? data.jumpDuration() : data.stepDuration();
        float[] out = Dsp.alloc(sampleRate, duration);
        boolean heavy = data.heavyArchetypes().contains(archetype);
        boolean light = data.lightArchetypes().contains(archetype);
        double base = (heavy ? data.heavyBaseHz() : light ? data.lightBaseHz() : data.defaultBaseHz())
                * subjectPitch;
        Dsp.addThump(out, sampleRate, 0.0, base, base * 0.55,
                heavy ? data.heavyGain() : data.defaultGain(),
                heavy ? data.heavyDecay() : data.defaultDecay());
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration * 0.7,
                heavy ? data.heavyNoiseGain() : data.defaultNoiseGain(), duration * 0.25,
                heavy ? data.heavyNoiseLow() : data.defaultNoiseLow(),
                heavy ? data.heavyNoiseHigh() : data.defaultNoiseHigh());
        Dsp.addGranularImpacts(out, rng, sampleRate, 0.01, duration * 0.4,
                heavy ? data.heavyGrains() : data.defaultGrains(), 0.12, 400.0, 4200.0, 0.018);
        if (data.clickArchetypes().contains(archetype)) {
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.04, 0.25, 0.012, 1800.0, 7000.0);
        }
        return Dsp.finish(out, sampleRate, Dsp.Finish.impact(
                heavy ? data.heavyRmsDb() : data.defaultRmsDb()).withWet(0.12));
    }

    private static PcmBuffer clatter(int sampleRate, Dsp.SplitMix64 rng, String family, double subjectPitch) {
        double duration = family.equals("death") ? 0.85 : family.equals("hurt") ? 0.38 : 0.5;
        float[] out = Dsp.alloc(sampleRate, duration);
        int clicks = family.equals("death") ? 14 : family.equals("attack") ? 8 : 6;
        double spread = duration * 0.65;
        for (int index = 0; index < clicks; index++) {
            double start = rng.nextUnit() * spread;
            double hz = (420.0 + rng.nextUnit() * 1400.0) * subjectPitch;
            Dsp.addModal(out, sampleRate, start, hz, 0.018 + rng.nextUnit() * 0.03,
                    0.28 + rng.nextUnit() * 0.2, rng.nextUnit() * 6.0, 0.0, 0.01);
            Dsp.addNoiseBurst(out, rng, sampleRate, start, 0.025, 0.32, 0.01, 1400.0, 7500.0);
        }
        if (family.equals("ambient") || family.equals("attack")) {
            EntityVoiceSynth.addVoice(out, sampleRate, rng, 0.0, duration * 0.7, 180.0 * subjectPitch,
                    140.0 * subjectPitch, 520.0, 1350.0, 0.6, 0.5, 4.0, 0.02, 0.35, 0.2, true, true);
        }
        return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-18.0).withWet(0.2));
    }

    private static PcmBuffer hiss(int sampleRate, Dsp.SplitMix64 rng, String family) {
        double duration = family.equals("death") ? 0.85 : family.equals("hurt") ? 0.3 : 0.7;
        float[] out = Dsp.alloc(sampleRate, duration);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.65, duration * 0.55, 1400.0, 8500.0);
        Dsp.sweepFilter(out, sampleRate, 1, family.equals("attack") ? 900.0 : 2600.0, 5200.0, 2.0, 0.0, duration);
        if (family.equals("death") || family.equals("hurt")) {
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.02, 0.12, 0.35, 0.04, 300.0, 3000.0);
        }
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.16));
    }

    private static PcmBuffer chitter(int sampleRate, Dsp.SplitMix64 rng, String family, double subjectPitch) {
        double duration = family.equals("death") ? 0.6 : 0.4;
        float[] out = Dsp.alloc(sampleRate, duration);
        int clicks = family.equals("death") ? 16 : 10;
        for (int index = 0; index < clicks; index++) {
            double start = index * (duration * 0.7 / clicks) + rng.nextUnit() * 0.01;
            double hz = (1300.0 + rng.nextUnit() * 1900.0) * subjectPitch;
            Dsp.addModal(out, sampleRate, start, hz, 0.012, 0.25, rng.nextUnit() * 6.0, 0.0, 0.01);
            Dsp.addNoiseBurst(out, rng, sampleRate, start, 0.018, 0.2, 0.008, 1800.0, 9000.0);
        }
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.18, duration * 0.4, 2200.0, 8000.0);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.14));
    }

    private static PcmBuffer squish(int sampleRate, Dsp.SplitMix64 rng, String family, double subjectPitch,
            boolean hot) {
        double duration = family.equals("death") ? 0.7 : family.equals("hurt") ? 0.32 : 0.45;
        float[] out = Dsp.alloc(sampleRate, duration);
        double base = 180.0 * subjectPitch;
        Dsp.addChirp(out, sampleRate, 0.0, duration * 0.7, base * 1.3, base * 0.55, 0.45,
                duration * 0.3, 0.01, 0.0, true);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration * 0.8, 0.5, duration * 0.28, 180.0, 2200.0);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.03, 0.08, 0.35, 0.025, 500.0, 4200.0);
        if (family.equals("attack")) {
            Dsp.addThump(out, sampleRate, 0.0, 130.0, 62.0, 0.35, 0.05);
        }
        if (hot) {
            for (int index = 0; index < 4; index++) {
                Dsp.addNoiseBurst(out, rng, sampleRate, rng.nextUnit() * duration * 0.6, 0.03, 0.18,
                        0.012, 700.0, 3600.0);
            }
            Dsp.addTone(out, sampleRate, 0.0, duration, 62.0, 48.0, 0.2, 0.2, 0.0);
        }
        return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.5).withWet(0.14));
    }

    private static PcmBuffer buzz(int sampleRate, Dsp.SplitMix64 rng, String family) {
        double duration = family.equals("death") ? 0.5 : 0.4;
        float[] out = Dsp.alloc(sampleRate, duration);
        double phase = 0.0;
        double amPhase = 0.0;
        for (int index = 0; index < out.length; index++) {
            double t = index / (double) sampleRate;
            amPhase += 2.0 * Math.PI * 38.0 / sampleRate;
            double hz = 185.0 * (1.0 + 0.03 * Math.sin(2.0 * Math.PI * 6.0 * t));
            phase += 2.0 * Math.PI * hz / sampleRate;
            double wave = Math.sin(phase) + 0.4 * Math.sin(phase * 2.0) + 0.2 * Math.sin(phase * 3.0);
            double am = 0.55 + 0.45 * Math.sin(amPhase);
            double env = Math.min(1.0, t / 0.03) * Math.exp(-t / (duration * 0.7));
            out[index] += (float) (wave * am * env * 0.35);
        }
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration * 0.8, 0.16, duration * 0.3, 600.0, 4200.0);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.1));
    }

    private static PcmBuffer chirps(int sampleRate, Dsp.SplitMix64 rng, String family, double pitchScale) {
        double duration = family.equals("death") ? 0.5 : 0.42;
        float[] out = Dsp.alloc(sampleRate, duration);
        int count = family.equals("death") ? 5 : 4;
        for (int index = 0; index < count; index++) {
            double start = index * (duration * 0.7 / count);
            double base = (1800.0 + rng.nextUnit() * 1500.0) * pitchScale;
            double end = base * (family.equals("attack") ? 0.7 : 1.35);
            Dsp.addChirp(out, sampleRate, start, 0.07 + rng.nextUnit() * 0.05, base, end, 0.4,
                    0.035, 0.004, index, true);
            Dsp.addTone(out, sampleRate, start, 0.05, base * 2.0, end * 2.0, 0.1, 0.025, 0.2);
        }
        if (family.equals("attack")) {
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.12, 0.25, 0.03, 900.0, 6500.0);
        }
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.12));
    }

    private static PcmBuffer aquatic(int sampleRate, Dsp.SplitMix64 rng, String family,
            SoundArchetype archetype) {
        double duration = family.equals("death") ? 0.6 : family.equals("attack") ? 0.35 : 0.45;
        float[] out = Dsp.alloc(sampleRate, duration);
        if (archetype == SoundArchetype.DOLPHIN) {
            for (int index = 0; index < 3; index++) {
                double start = index * 0.09;
                Dsp.addChirp(out, sampleRate, start, 0.07, 2600.0, 4200.0, 0.4, 0.04, 0.004, index, true);
            }
        } else if (archetype == SoundArchetype.SQUID) {
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.5, duration * 0.25, 180.0, 1800.0);
            Dsp.addChirp(out, sampleRate, 0.02, 0.12, 280.0, 150.0, 0.35, 0.06, 0.01, 0.0, true);
        } else {
            for (int index = 0; index < 6; index++) {
                double start = rng.nextUnit() * duration * 0.7;
                double base = 380.0 + rng.nextUnit() * 700.0;
                Dsp.addChirp(out, sampleRate, start, 0.05 + rng.nextUnit() * 0.05, base, base * 1.6,
                        0.3, 0.025, 0.004, index, true);
            }
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration * 0.8, 0.32, duration * 0.22, 250.0, 2600.0);
        }
        if (family.equals("hurt") || family.equals("death")) {
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.16, 0.3, 0.04, 400.0, 3800.0);
        }
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.16));
    }

    private static PcmBuffer guardian(int sampleRate, Dsp.SplitMix64 rng, String family) {
        double duration = family.equals("death") ? 0.8 : 0.45;
        float[] out = Dsp.alloc(sampleRate, duration);
        double base = family.equals("attack") ? 420.0 : 280.0;
        Dsp.addChirp(out, sampleRate, 0.0, duration * 0.7, base * 2.4, base * 0.7, 0.4, duration * 0.22,
                0.01, 0.0, true);
        Dsp.addModal(out, sampleRate, 0.0, base * 3.0, 0.12, 0.28, 0.0, 0.0, 0.01);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration * 0.8, 0.26, duration * 0.25, 350.0, 3200.0);
        return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.5).withWet(0.22));
    }

    private static PcmBuffer wail(int sampleRate, Dsp.SplitMix64 rng, String family, double subjectPitch) {
        double duration = family.equals("death") ? 1.1 : family.equals("hurt") ? 0.5 : 0.95;
        float[] out = Dsp.alloc(sampleRate, duration);
        EntityVoiceSynth.addVoice(out, sampleRate, rng, 0.0, duration * 0.9, 520.0 * subjectPitch, 360.0 * subjectPitch,
                900.0, 2100.0, 0.35, 0.65, 3.5, 0.04, 0.7, duration * 0.4, true, false);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.32, duration * 0.35, 300.0, 3600.0);
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-17.0, 0.89, 8.0, 20.0, 0.55, 220.0, 0.24, 1.0, 8.0));
    }

    private static PcmBuffer blaze(int sampleRate, Dsp.SplitMix64 rng, String family) {
        double duration = family.equals("death") ? 0.7 : 0.45;
        float[] out = Dsp.alloc(sampleRate, duration);
        EntityVoiceSynth.addVoice(out, sampleRate, rng, 0.0, duration * 0.8, 240.0, 170.0, 620.0, 1700.0,
                0.55, 0.5, 6.0, 0.03, 0.55, duration * 0.25, true, true);
        for (int index = 0; index < 10; index++) {
            Dsp.addNoiseBurst(out, rng, sampleRate, rng.nextUnit() * duration * 0.8, 0.025, 0.22,
                    0.012, 900.0, 6500.0);
        }
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.25, duration * 0.3, 180.0, 2200.0);
        return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.0).withWet(0.18));
    }

    private static PcmBuffer deepRoar(int sampleRate, Dsp.SplitMix64 rng, String family,
            SoundArchetype archetype, double subjectPitch) {
        double duration = switch (family) {
            case "death" -> archetype == SoundArchetype.DRAGON ? 1.6 : 1.1;
            case "hurt" -> 0.5;
            case "attack" -> 0.9;
            default -> 0.95;
        };
        double base = switch (archetype) {
            case DRAGON -> 68.0;
            case WITHER -> 84.0;
            default -> 74.0;
        } * subjectPitch;
        float[] out = Dsp.alloc(sampleRate, duration);
        EntityVoiceSynth.addVoice(out, sampleRate, rng, 0.0, duration * 0.9, base,
                base * (family.equals("death") ? 0.55 : 0.8), 240.0, 620.0, 0.65, 0.45, 3.2, 0.04, 0.85,
                duration * 0.4, true, true);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.35, duration * 0.35, 80.0, 1800.0);
        Dsp.addThump(out, sampleRate, 0.0, 72.0, 36.0, 0.55, 0.18);
        if (archetype == SoundArchetype.WARDEN) {
            Dsp.addTone(out, sampleRate, 0.0, duration, 44.0, 40.0, 0.28, 0.4, 0.0);
        }
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-16.5, 0.89, 5.0, 18.0, 0.6, 240.0, 0.22, 1.4, 9.0));
    }

    private static PcmBuffer creak(int sampleRate, Dsp.SplitMix64 rng, String family) {
        double duration = 0.7;
        float[] out = Dsp.alloc(sampleRate, duration);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration * 0.8, 0.45, duration * 0.4, 160.0, 2600.0);
        Dsp.sweepFilter(out, sampleRate, 1, 190.0, 520.0, 10.0, 0.0, duration * 0.8);
        Dsp.addModal(out, sampleRate, 0.0, 180.0, 0.12, 0.35, 0.0, 0.0, 0.01);
        Dsp.addGranularImpacts(out, rng, sampleRate, 0.0, duration * 0.6, 5, 0.18, 300.0, 2600.0, 0.02);
        return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-18.0).withWet(0.2));
    }

    private static PcmBuffer breeze(int sampleRate, Dsp.SplitMix64 rng, String family) {
        double duration = 0.55;
        float[] out = Dsp.alloc(sampleRate, duration);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration, 0.6, duration * 0.4, 400.0, 5200.0);
        Dsp.sweepFilter(out, sampleRate, 1, 600.0, 2400.0, 2.5, 0.0, duration);
        Dsp.addChirp(out, sampleRate, 0.05, 0.25, 520.0, 880.0, 0.2, 0.12, 0.03, 0.0, true);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.2));
    }

    private static PcmBuffer chimeVoice(int sampleRate, Dsp.SplitMix64 rng, String family, boolean vex) {
        double duration = 0.4;
        float[] out = Dsp.alloc(sampleRate, duration);
        int notes = vex ? 5 : 3;
        for (int index = 0; index < notes; index++) {
            double hz = (vex ? 1400.0 : 980.0) * Math.pow(1.26, index);
            Dsp.addBell(out, sampleRate, index * 0.06, 0.25, hz, 0.3, 0.09);
        }
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration * 0.6, 0.14, duration * 0.2, 900.0, 6500.0);
        return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.16));
    }

    private static PcmBuffer golem(int sampleRate, Dsp.SplitMix64 rng, String family, double subjectPitch) {
        double duration = family.equals("death") ? 0.9 : 0.5;
        float[] out = Dsp.alloc(sampleRate, duration);
        Dsp.addModalBank(out, sampleRate, 0.0, new double[] {180 * subjectPitch, 420 * subjectPitch,
                780 * subjectPitch, 1260 * subjectPitch}, new double[] {0.4, 0.3, 0.2, 0.12},
                0.16, rng, 0.02);
        Dsp.addThump(out, sampleRate, 0.0, 90.0, 46.0, 0.5, 0.1);
        EntityVoiceSynth.addVoice(out, sampleRate, rng, 0.02, duration * 0.75, 82.0 * subjectPitch,
                62.0 * subjectPitch, 300.0, 760.0, 0.55, 0.4, 4.0, 0.03, 0.4, 0.2, true, false);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.2, 0.24, 0.06, 150.0, 2600.0);
        return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-16.5).withWet(0.2));
    }
}
