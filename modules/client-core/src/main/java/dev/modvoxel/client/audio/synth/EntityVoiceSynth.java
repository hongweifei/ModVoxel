package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.audio.data.ArchetypeData;

/**
 * 针对实体原型的共振峰过滤声门声部合成：颤音、咆哮/粗糙度、呼吸噪音、突发变体和 RMS/峰值安全整理。由通用声部生物和特殊生物样式共享。
 * 声部参数与家族缩放来自核心音频资源。
 */
final class EntityVoiceSynth {

    private EntityVoiceSynth() {
    }

    static ArchetypeData.Voice params(SoundArchetype archetype) {
        return ArchetypeData.get().voice(archetype);
    }

    static PcmBuffer voiceCreature(SoundArchetype archetype, String family, int sampleRate,
            Dsp.SplitMix64 rng, double subjectPitch, double subjectFormant) {
        ArchetypeData data = ArchetypeData.get();
        ArchetypeData.Voice voice = data.voice(archetype);
        ArchetypeData.VoiceFamily familyData = data.voiceFamily(family);
        ArchetypeData.VoiceDefaults defaults = data.voiceDefaults();
        double baseHz = voice.pitch() * subjectPitch;
        double f1 = voice.formant1() * subjectFormant;
        double f2 = voice.formant2() * subjectFormant;
        double duration = familyData.duration() * voice.durationScale();
        double gain = voice.gain() * familyData.gain();
        double endRatio = familyData.endRatio();
        double decay = familyData.decay();
        boolean sustained = familyData.sustained();
        float[] out = Dsp.alloc(sampleRate, duration * defaults.allocationMultiplier());
        int bursts = voice.bursty() ? defaults.burstMin() + rng.nextInt(defaults.burstVariety()) : 1;
        double burstSpan = duration * defaults.burstSpan() / bursts;
        for (int burst = 0; burst < bursts; burst++) {
            double start = burst * burstSpan;
            double localDuration = voice.bursty() ? burstSpan * defaults.burstDuration() : duration;
            addVoice(out, sampleRate, rng, start, localDuration, baseHz, baseHz * endRatio,
                    f1, f2, voice.roughness(), voice.breath(), voice.vibratoHz(),
                    voice.vibratoDepth(), gain / Math.sqrt(bursts), decay, sustained, false);
        }
        ArchetypeData.AttackNoise attackNoise = familyData.attackNoise();
        if (attackNoise != null) {
            Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, attackNoise.duration(), attackNoise.gain(),
                    attackNoise.decay(), attackNoise.lowCut(), attackNoise.highCut());
        }
        Dsp.Finish finish = new Dsp.Finish(voice.rmsDb(), defaults.peakCeiling(), defaults.fadeInMs(),
                defaults.fadeOutMs(), defaults.stereoWidth(), defaults.roomMs(), voice.wet(),
                defaults.drive(), defaults.rightDelayMs());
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
