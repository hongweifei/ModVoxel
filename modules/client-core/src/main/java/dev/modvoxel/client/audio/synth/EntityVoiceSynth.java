package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

/**
 * 针对实体原型的共振峰过滤声门声部合成：颤音、咆哮/粗糙度、呼吸噪音、突发变体和 RMS/峰值安全整理。由通用声部生物和特殊生物样式共享。
 */
final class EntityVoiceSynth {

    record Voice(
            double pitch,
            double formant1,
            double formant2,
            double roughness,
            double breath,
            double vibratoHz,
            double vibratoDepth,
            double durationScale,
            double gain,
            boolean bursty,
            double wet,
            double rmsDb) {
    }

    private EntityVoiceSynth() {
    }

    static Voice params(SoundArchetype archetype) {
        return switch (archetype) {
            case HUMANOID_ZOMBIE -> new Voice(96, 420, 980, 0.45, 0.32, 4.0, 0.02, 1.0, 0.62, false, 0.18, -17.0);
            case PIGLIN -> new Voice(150, 360, 880, 0.5, 0.35, 5.0, 0.02, 0.85, 0.62, false, 0.18, -17.2);
            case VILLAGER -> new Voice(176, 320, 1120, 0.25, 0.12, 5.5, 0.025, 1.0, 0.58, false, 0.16, -18.0);
            case ENDERMAN -> new Voice(210, 520, 1650, 0.6, 0.4, 3.0, 0.05, 1.1, 0.6, false, 0.25, -17.0);
            case COW, MOOSHROOM -> new Voice(108, 300, 720, 0.22, 0.16, 4.5, 0.03, 1.25, 0.62, false, 0.2, -17.2);
            case PIG -> new Voice(196, 520, 1240, 0.35, 0.22, 6.0, 0.02, 0.65, 0.6, true, 0.15, -17.5);
            case SHEEP -> new Voice(214, 640, 1780, 0.28, 0.18, 8.5, 0.09, 0.85, 0.58, false, 0.16, -17.6);
            case CHICKEN -> new Voice(520, 1300, 2900, 0.3, 0.2, 9.0, 0.05, 0.4, 0.55, true, 0.12, -18.2);
            case CAT -> new Voice(460, 780, 2250, 0.18, 0.12, 6.0, 0.04, 0.75, 0.56, false, 0.16, -18.0);
            case WOLF -> new Voice(230, 480, 1250, 0.5, 0.32, 5.0, 0.03, 0.9, 0.62, false, 0.18, -17.2);
            case FOX -> new Voice(420, 900, 2600, 0.3, 0.22, 8.0, 0.05, 0.5, 0.55, true, 0.15, -18.0);
            case RABBIT -> new Voice(620, 1400, 3200, 0.22, 0.2, 10.0, 0.05, 0.35, 0.5, true, 0.12, -18.5);
            case HORSE -> new Voice(190, 560, 1480, 0.42, 0.35, 7.0, 0.08, 0.95, 0.64, false, 0.2, -17.0);
            case LLAMA -> new Voice(260, 620, 1550, 0.38, 0.25, 6.0, 0.06, 0.8, 0.58, false, 0.18, -17.4);
            case CAMEL -> new Voice(140, 380, 920, 0.45, 0.3, 4.5, 0.05, 0.95, 0.62, false, 0.18, -17.2);
            case TURTLE -> new Voice(120, 300, 760, 0.4, 0.5, 3.0, 0.03, 1.0, 0.56, false, 0.18, -17.8);
            case FROG -> new Voice(132, 380, 1040, 0.3, 0.15, 14.0, 0.14, 0.55, 0.58, true, 0.16, -17.6);
            case SNIFFER -> new Voice(82, 250, 620, 0.45, 0.42, 3.0, 0.04, 1.2, 0.64, false, 0.22, -16.8);
            case ARMADILLO -> new Voice(210, 520, 1300, 0.38, 0.25, 7.0, 0.04, 0.6, 0.56, true, 0.15, -17.8);
            case PANDA -> new Voice(170, 420, 1100, 0.32, 0.22, 6.5, 0.05, 0.9, 0.58, true, 0.16, -17.5);
            case POLAR_BEAR -> new Voice(94, 320, 780, 0.55, 0.35, 4.0, 0.03, 1.1, 0.66, false, 0.2, -16.8);
            case STRIDER -> new Voice(118, 340, 840, 0.5, 0.3, 5.0, 0.04, 1.0, 0.58, false, 0.18, -17.4);
            case HOGLIN -> new Voice(128, 360, 900, 0.5, 0.32, 5.0, 0.04, 0.9, 0.64, false, 0.18, -17.0);
            default -> new Voice(160, 500, 1300, 0.38, 0.3, 5.5, 0.03, 0.9, 0.6, false, 0.16, -17.5);
        };
    }

    static PcmBuffer voiceCreature(SoundArchetype archetype, String family, int sampleRate,
            Dsp.SplitMix64 rng, double subjectPitch, double subjectFormant) {
        Voice voice = params(archetype);
        double baseHz = voice.pitch() * subjectPitch;
        double f1 = voice.formant1() * subjectFormant;
        double f2 = voice.formant2() * subjectFormant;
        double duration;
        double gain;
        double endRatio;
        double decay;
        boolean sustained;
        switch (family) {
            case "hurt" -> {
                duration = 0.34 * voice.durationScale();
                gain = voice.gain() * 1.15;
                endRatio = 0.72;
                decay = 0.11;
                sustained = false;
            }
            case "death" -> {
                duration = 0.85 * voice.durationScale();
                gain = voice.gain() * 1.3;
                endRatio = 0.42;
                decay = 0.28;
                sustained = false;
            }
            case "attack" -> {
                duration = 0.4 * voice.durationScale();
                gain = voice.gain() * 1.25;
                endRatio = 1.18;
                decay = 0.14;
                sustained = false;
            }
            default -> {
                duration = 0.6 * voice.durationScale();
                gain = voice.gain() * 0.85;
                endRatio = 0.94;
                decay = 0.32;
                sustained = true;
            }
        }
        float[] out = Dsp.alloc(sampleRate, duration * 1.15);
        int bursts = voice.bursty() ? 2 + rng.nextInt(2) : 1;
        double burstSpan = duration * 0.65 / bursts;
        for (int burst = 0; burst < bursts; burst++) {
            double start = burst * burstSpan;
            double localDuration = voice.bursty() ? burstSpan * 0.78 : duration;
            addVoice(out, sampleRate, rng, start, localDuration, baseHz, baseHz * endRatio,
                    f1, f2, voice.roughness(), voice.breath(), voice.vibratoHz(),
                    voice.vibratoDepth(), gain / Math.sqrt(bursts), decay, sustained, false);
        }
        if (family.equals("attack")) {
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.12, 0.25, 0.04, 250.0, 3600.0);
        }
        Dsp.Finish finish = new Dsp.Finish(voice.rmsDb(), 0.89, 1.5, 8.0, 0.45, 110.0,
                voice.wet(), 1.1, 5.0);
        return Dsp.finish(out, sampleRate, finish);
    }

    /** 添加带有颤音、咆哮和呼吸的共振峰过滤声门声部。 */
    static void addVoice(float[] out, int sampleRate, Dsp.SplitMix64 rng, double startSeconds,
            double durationSeconds, double startHz, double endHz, double f1, double f2,
            double roughness, double breath, double vibratoHz, double vibratoDepth, double gain,
            double decaySeconds, boolean sustained, boolean harsh) {
        int start = (int) Math.round(startSeconds * sampleRate);
        int frames = Math.max(1, (int) Math.round(durationSeconds * sampleRate));
        Dsp.Svf band1 = new Dsp.Svf();
        Dsp.Svf band2 = new Dsp.Svf();
        double phase = 0.0;
        double vibratoPhase = 0.0;
        double growlPhase = 0.0;
        double attack = Math.min(0.04, durationSeconds * 0.18);
        for (int index = 0; index < frames; index++) {
            int target = start + index;
            if (target < 0 || target >= out.length) {
                continue;
            }
            double t = index / (double) sampleRate;
            double progress = index / (double) frames;
            vibratoPhase += 2.0 * Math.PI * vibratoHz / sampleRate;
            double vibrato = 1.0 + Math.sin(vibratoPhase) * vibratoDepth;
            double hz = (startHz + (endHz - startHz) * progress) * vibrato;
            phase += 2.0 * Math.PI * hz / sampleRate;
            // 带谐波的带限声门脉冲。
            double source = Math.sin(phase) * 0.62 + Math.sin(phase * 2.0) * 0.24
                    + Math.sin(phase * 3.0) * 0.12 + Math.sin(phase * 4.0) * 0.05;
            growlPhase += 2.0 * Math.PI * 31.0 / sampleRate;
            double growl = 1.0 - roughness * 0.45 * (0.5 + 0.5 * Math.sin(growlPhase));
            double noise = rng.nextSigned() * (breath + roughness * 0.12);
            double excitation = (source * growl + noise) * (harsh ? 1.35 : 1.0);
            double filtered = band1.process(excitation, f1, 4.5, sampleRate, 1) * 1.4
                    + band2.process(excitation, f2, 6.0, sampleRate, 1) * 0.9
                    + excitation * 0.18;
            double envelope;
            if (sustained) {
                double sustain = 0.72 + 0.28 * Math.exp(-t / Math.max(0.05, decaySeconds));
                double release = progress > 0.78 ? Math.max(0.0, (1.0 - progress) / 0.22) : 1.0;
                envelope = sustain * release;
            } else {
                envelope = Math.exp(-t / Math.max(0.02, decaySeconds));
            }
            if (t < attack) {
                envelope *= 0.5 - 0.5 * Math.cos(Math.PI * t / attack);
            }
            double tail = Math.min(1.0, (frames - index) / (sampleRate * 0.008));
            out[target] += (float) (filtered * envelope * tail * gain);
        }
    }
}
