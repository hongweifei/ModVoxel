package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.audio.data.PresetData;

/**
 * 按 {@code modvoxel:audio/synth/<family>.json} 中的配方驱动 DSP 操作执行。
 *
 * <p>配方解析与模型位于 {@link PresetData}；本类只负责以确定性随机流按顺序调用既有
 * {@link Dsp}/{@link SynthFx} 原语，并保持无每次样本分配的合成实现。</p>
 */
final class RecipeSynth {

    private RecipeSynth() {
    }

    static PcmBuffer synthesize(String family, String kind, int sampleRate, long seed) {
        PresetData data = PresetData.get(family);
        PresetData.Recipe recipe = data.select(kind);
        int depth = 0;
        while (recipe instanceof PresetData.DelegateRecipe delegate) {
            if (++depth > 8) {
                throw new IllegalStateException("Preset delegate nesting exceeds 8 for " + family + ":" + kind);
            }
            data = PresetData.get(delegate.family());
            recipe = data.recipe(delegate.recipe());
        }
        if (!(recipe instanceof PresetData.OpsRecipe operations)) {
            throw new IllegalStateException("Unsupported recipe type for " + family + ":" + kind);
        }
        return render(operations, sampleRate, seed);
    }

    private static PcmBuffer render(PresetData.OpsRecipe recipe, int sampleRate, long seed) {
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        float[] out;
        if (recipe.init() instanceof PresetData.AllocInit alloc) {
            out = Dsp.alloc(sampleRate, alloc.durationSeconds());
        } else if (recipe.init() instanceof PresetData.FireCrackleInit crackle) {
            out = SynthFx.fireCrackle(sampleRate, rng, crackle.durationSeconds(), crackle.gain());
        } else if (recipe.init() instanceof PresetData.MoltenLavaInit) {
            out = SynthFx.moltenLavaSound(sampleRate, rng);
        } else if (recipe.init() instanceof PresetData.BurpInit burp) {
            out = synthesizeBurp(sampleRate, burp);
        } else {
            throw new IllegalStateException("Unknown init: " + recipe.init());
        }
        for (PresetData.Operation operation : recipe.ops()) {
            if (operation instanceof PresetData.ModalOp modal) {
                Dsp.addModal(out, sampleRate, modal.startSeconds(), modal.frequency(), modal.decaySeconds(),
                        modal.gain(), modal.phaseOffset(), modal.pitchDropRatio(), modal.pitchEnvDecay());
            } else if (operation instanceof PresetData.ModalBankOp bank) {
                Dsp.addModalBank(out, sampleRate, bank.startSeconds(), bank.frequencies(), bank.gains(),
                        bank.decaySeconds(), rng, bank.detune());
            } else if (operation instanceof PresetData.NoiseOp noise) {
                Dsp.addNoiseBurst(out, rng, sampleRate, noise.startSeconds(), noise.durationSeconds(),
                        noise.gain(), noise.decaySeconds(), noise.lowCutHz(), noise.highCutHz());
            } else if (operation instanceof PresetData.ThumpOp thump) {
                Dsp.addThump(out, sampleRate, thump.startSeconds(), thump.startHz(), thump.endHz(),
                        thump.gain(), thump.decaySeconds());
            } else if (operation instanceof PresetData.BellOp bell) {
                Dsp.addBell(out, sampleRate, bell.startSeconds(), bell.durationSeconds(), bell.hz(),
                        bell.gain(), bell.decaySeconds());
            } else if (operation instanceof PresetData.ChirpOp chirp) {
                Dsp.addChirp(out, sampleRate, chirp.startSeconds(), chirp.durationSeconds(), chirp.startHz(),
                        chirp.endHz(), chirp.gain(), chirp.decaySeconds(), chirp.attackSeconds(),
                        chirp.phaseOffset(), chirp.exponential());
            } else if (operation instanceof PresetData.PadOp pad) {
                Dsp.addPad(out, sampleRate, pad.startSeconds(), pad.durationSeconds(), pad.hz(),
                        pad.gain(), pad.attackSeconds(), pad.releaseSeconds());
            } else if (operation instanceof PresetData.ToneOp tone) {
                Dsp.addTone(out, sampleRate, tone.startSeconds(), tone.durationSeconds(), tone.startHz(),
                        tone.endHz(), tone.gain(), tone.decaySeconds(), tone.phaseOffset());
            } else if (operation instanceof PresetData.GranularOp granular) {
                Dsp.addGranularImpacts(out, rng, sampleRate, granular.startSeconds(), granular.spreadSeconds(),
                        granular.grains(), granular.gain(), granular.lowCutHz(), granular.highCutHz(),
                        granular.grainSeconds());
            } else if (operation instanceof PresetData.SweepOp sweep) {
                Dsp.sweepFilter(out, sampleRate, sweep.mode(), sweep.startCutoff(), sweep.endCutoff(),
                        sweep.q(), sweep.startSeconds(), sweep.durationSeconds());
            } else if (operation instanceof PresetData.FilterOp filter) {
                if (filter.lowPass()) {
                    Dsp.biquadLowPass(out, sampleRate, filter.cutoffHz(), filter.q());
                } else {
                    Dsp.biquadHighPass(out, sampleRate, filter.cutoffHz(), filter.q());
                }
            } else if (operation instanceof PresetData.BubblesOp bubbles) {
                SynthFx.addBubbles(out, sampleRate, rng, bubbles.spreadSeconds(), bubbles.count(),
                        bubbles.gain());
            } else if (operation instanceof PresetData.BrassOp brass) {
                SynthFx.addBrass(out, sampleRate, rng, brass.startSeconds(), brass.durationSeconds(),
                        brass.hz(), brass.gain());
            } else {
                throw new IllegalStateException("Unknown preset operation: " + operation);
            }
        }
        PresetData.FinishSpec finish = recipe.finish();
        return Dsp.finish(out, sampleRate, new Dsp.Finish(finish.rmsDb(), finish.peakCeiling(),
                finish.fadeInMs(), finish.fadeOutMs(), finish.stereoWidth(), finish.roomMs(),
                finish.wet(), finish.drive(), finish.rightDelayMs()));
    }

    private static float[] synthesizeBurp(int sampleRate, PresetData.BurpInit burp) {
        float[] out = Dsp.alloc(sampleRate, burp.durationSeconds());
        double phase = 0.0;
        for (int index = 0; index < out.length; index++) {
            double t = index / (double) sampleRate;
            double hz = burp.baseHz() - burp.dropHzPerSecond() * t
                    + burp.vibratoDepthHz() * Math.sin(2.0 * Math.PI * burp.vibratoHz() * t);
            phase += 2.0 * Math.PI * hz / sampleRate;
            double env = Math.min(1.0, t / burp.attackSeconds()) * Math.exp(-t / burp.decaySeconds());
            double wave = Math.sin(phase) + burp.harmonic2() * Math.sin(phase * 2.0)
                    + burp.harmonic3() * Math.sin(phase * 3.0);
            out[index] += (float) (wave * env * burp.gain()
                    * (burp.amplitudeModulationBase() + burp.amplitudeModulationDepth()
                    * Math.sin(2.0 * Math.PI * burp.amplitudeModulationHz() * t)));
        }
        return out;
    }
}
