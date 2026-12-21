package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/**
 * 战斗合成：材料/肉体打击、摆动、爆炸、弓/弩/三叉戟动作、盾牌音频块/破坏、狼牙棒粉碎、荆棘、烟花、风弹和药水投掷/破坏。
 */
final class CombatSynth {

    private CombatSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        String lower = kind.toLowerCase(Locale.ROOT);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        switch (lower) {
            case "hit", "hit_metal", "hit_wood", "hit_flesh" -> {
                boolean metal = lower.contains("metal");
                boolean wood = lower.contains("wood");
                float[] out = Dsp.alloc(sampleRate, metal ? 0.42 : 0.24);
                double base = metal ? 1150.0 : wood ? 280.0 : 180.0;
                Dsp.addModalBank(out, sampleRate, 0.0, new double[] {base, base * 2.1, base * 3.4, base * 4.9},
                        new double[] {0.4, 0.28, 0.18, 0.1}, metal ? 0.14 : wood ? 0.06 : 0.05, rng, 0.02);
                Dsp.addThump(out, sampleRate, 0.0, 150.0, 72.0, 0.5, 0.055);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.1, 0.4, 0.028, 220.0, 3200.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.0).withWet(0.14));
            }
            case "swing", "sword_swing" -> {
                float[] out = Dsp.alloc(sampleRate, 0.26);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.2, 0.42, 0.07, 500.0, 5200.0);
                Dsp.sweepFilter(out, sampleRate, 1, 1900.0, 460.0, 2.2, 0.0, 0.2);
                Dsp.addChirp(out, sampleRate, 0.02, 0.16, 520.0, 280.0, 0.12, 0.08, 0.01, 0.0, true);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.12));
            }
            case "explosion", "explosion_small", "mace_smash" -> {
                boolean small = lower.equals("explosion_small");
                boolean mace = lower.equals("mace_smash");
                float[] out = Dsp.alloc(sampleRate, small ? 0.55 : mace ? 0.6 : 1.15);
                Dsp.addThump(out, sampleRate, 0.0, small ? 120.0 : mace ? 100.0 : 110.0, 26.0, 0.85, 0.3);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, out.length / (double) sampleRate * 0.92,
                        small ? 0.6 : 0.85, 0.28, 30.0, 2600.0);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.22, 0.5, 0.06, 350.0, 7500.0);
                Dsp.addGranularImpacts(out, rng, sampleRate, 0.05, 0.4, small ? 6 : 12, 0.2, 250.0, 5200.0, 0.03);
                if (mace) {
                    Dsp.addModalBank(out, sampleRate, 0.0, new double[] {420, 900, 1540, 2380},
                            new double[] {0.4, 0.3, 0.2, 0.12}, 0.26, rng, 0.015);
                }
                Dsp.biquadLowPass(out, sampleRate, small ? 800.0 : 660.0, 0.7);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(small ? -16.0 : -14.5, 0.92, 1.0, 18.0,
                        0.65, 380.0, 0.3, 1.5, 10.0));
            }
            case "arrow_shoot", "bow_shoot", "crossbow_shoot" -> {
                float[] out = Dsp.alloc(sampleRate, 0.32);
                double twang = lower.equals("crossbow_shoot") ? 280.0 : 220.0;
                Dsp.addModal(out, sampleRate, 0.0, twang, 0.06, 0.42, 0.0, 0.03, 0.03);
                Dsp.addModal(out, sampleRate, 0.0, twang * 2.01, 0.04, 0.24, 0.3, 0.03, 0.03);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.16, 0.34, 0.06, 700.0, 5200.0);
                Dsp.addChirp(out, sampleRate, 0.02, 0.2, 720.0, 300.0, 0.14, 0.09, 0.008, 0.0, true);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.14));
            }
            case "arrow_hit", "crossbow_hit" -> {
                float[] out = Dsp.alloc(sampleRate, 0.2);
                Dsp.addThump(out, sampleRate, 0.0, 200.0, 88.0, 0.5, 0.045);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.07, 0.4, 0.02, 500.0, 5200.0);
                Dsp.addModal(out, sampleRate, 0.0, 560.0, 0.025, 0.24, 0.0, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.12));
            }
            case "crossbow_load" -> {
                float[] out = Dsp.alloc(sampleRate, 0.36);
                for (int index = 0; index < 3; index++) {
                    Dsp.addNoiseBurst(out, rng, sampleRate, index * 0.09, 0.05, 0.28, 0.018, 600.0, 4500.0);
                    Dsp.addModal(out, sampleRate, index * 0.09, 420.0 + index * 90.0, 0.025, 0.24, index, 0.0, 0.01);
                }
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.5).withWet(0.12));
            }
            case "sword_hit" -> {
                float[] out = Dsp.alloc(sampleRate, 0.42);
                Dsp.addModalBank(out, sampleRate, 0.0, new double[] {1100, 1820, 2680, 3800},
                        new double[] {0.36, 0.28, 0.18, 0.1}, 0.15, rng, 0.015);
                Dsp.addThump(out, sampleRate, 0.0, 150.0, 74.0, 0.42, 0.055);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.08, 0.34, 0.022, 800.0, 6500.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.0).withWet(0.16));
            }
            case "shield_block" -> {
                float[] out = Dsp.alloc(sampleRate, 0.26);
                Dsp.addModalBank(out, sampleRate, 0.0, new double[] {260, 480, 820, 1320},
                        new double[] {0.42, 0.3, 0.2, 0.12}, 0.09, rng, 0.02);
                Dsp.addThump(out, sampleRate, 0.0, 140.0, 70.0, 0.46, 0.05);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.07, 0.3, 0.02, 500.0, 4200.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.0).withWet(0.14));
            }
            case "shield_break" -> {
                float[] out = Dsp.alloc(sampleRate, 0.5);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.08, 0.5, 0.02, 1400.0, 8500.0);
                Dsp.addModalBank(out, sampleRate, 0.0, new double[] {280, 520, 880, 1450},
                        new double[] {0.36, 0.28, 0.2, 0.12}, 0.14, rng, 0.03);
                Dsp.addGranularImpacts(out, rng, sampleRate, 0.02, 0.25, 8, 0.2, 500.0, 5200.0, 0.02);
                Dsp.addThump(out, sampleRate, 0.0, 130.0, 62.0, 0.42, 0.07);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-16.5).withWet(0.18));
            }
            case "trident_throw" -> {
                float[] out = Dsp.alloc(sampleRate, 0.3);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.24, 0.42, 0.08, 600.0, 5200.0);
                Dsp.sweepFilter(out, sampleRate, 1, 2100.0, 520.0, 2.1, 0.0, 0.24);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.14));
            }
            case "trident_hit" -> {
                float[] out = Dsp.alloc(sampleRate, 0.32);
                Dsp.addModalBank(out, sampleRate, 0.0, new double[] {920, 1580, 2360, 3300},
                        new double[] {0.36, 0.28, 0.18, 0.1}, 0.12, rng, 0.02);
                Dsp.addThump(out, sampleRate, 0.0, 190.0, 84.0, 0.48, 0.055);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.08, 0.32, 0.022, 700.0, 6500.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.0).withWet(0.16));
            }
            case "trident_riptide" -> {
                float[] out = Dsp.alloc(sampleRate, 0.6);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.52, 0.62, 0.16, 280.0, 5600.0);
                Dsp.sweepFilter(out, sampleRate, 1, 900.0, 2600.0, 1.7, 0.0, 0.5);
                SynthFx.addBubbles(out, sampleRate, rng, 0.36, 6, 0.2);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.0).withWet(0.18));
            }
            case "thorns" -> {
                float[] out = Dsp.alloc(sampleRate, 0.22);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.04, 0.45, 0.012, 1800.0, 9000.0);
                Dsp.addModal(out, sampleRate, 0.0, 1680.0, 0.035, 0.36, 0.0, 0.0, 0.01);
                Dsp.addModal(out, sampleRate, 0.0, 2420.0, 0.028, 0.22, 0.3, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.12));
            }
            case "armor_equip" -> {
                return ItemSynth.synthesize("equip_metal", sampleRate, seed);
            }
            case "firework" -> {
                float[] out = Dsp.alloc(sampleRate, 0.9);
                Dsp.addChirp(out, sampleRate, 0.0, 0.4, 420.0, 1650.0, 0.28, 0.25, 0.04, 0.0, true);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.34, 0.04, 0.5, 0.012, 1200.0, 9000.0);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.36, 0.4, 0.35, 0.12, 400.0, 5200.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-17.5).withWet(0.18));
            }
            case "wind_charge" -> {
                float[] out = Dsp.alloc(sampleRate, 0.5);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.42, 0.55, 0.15, 400.0, 6000.0);
                Dsp.sweepFilter(out, sampleRate, 1, 700.0, 2400.0, 2.2, 0.0, 0.4);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.18));
            }
            case "potion_throw" -> {
                float[] out = Dsp.alloc(sampleRate, 0.24);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.2, 0.4, 0.07, 600.0, 5200.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.12));
            }
            case "potion_break" -> {
                float[] out = Dsp.alloc(sampleRate, 0.45);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.07, 0.55, 0.018, 1600.0, 9500.0);
                for (int index = 0; index < 5; index++) {
                    Dsp.addModal(out, sampleRate, index * 0.01, 1800.0 + index * 420.0, 0.04, 0.25, index, 0.0, 0.01);
                }
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.02, 0.32, 0.35, 0.09, 250.0, 3600.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-17.5).withWet(0.16));
            }
            default -> {
                float[] out = Dsp.alloc(sampleRate, 0.18);
                Dsp.addThump(out, sampleRate, 0.0, 180.0, 84.0, 0.5, 0.05);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.09, 0.35, 0.025, 300.0, 3600.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.12));
            }
        }
    }
}
