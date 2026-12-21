package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/**
 * 玩家反馈合成：拾取铃声、受伤/死亡发声、攻击呼啸声、跌倒、着陆/重击声、吃/喝、溅水/游泳、升级/传送/装备/翅膀提示。
 */
final class PlayerSynth {

    private PlayerSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        String lower = kind.toLowerCase(Locale.ROOT);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        if (lower.contains("attack.crit")) {
            lower = "attack_crit";
        } else if (lower.contains("attack.sweep")) {
            lower = "attack_sweep";
        } else if (lower.contains("attack.strong")) {
            lower = "attack_strong";
        } else if (lower.contains("attack.knockback")) {
            lower = "attack_knockback";
        } else if (lower.contains("attack")) {
            lower = "attack_weak";
        } else if (lower.contains("big_fall")) {
            lower = "fall_big";
        } else if (lower.contains("small_fall")) {
            lower = "fall_small";
        } else if (lower.contains("splash.high")) {
            lower = "splash_high";
        } else if (lower.contains("splash")) {
            lower = "splash";
        } else if (lower.contains("hurt_drown") || lower.contains("drown")) {
            lower = "hurt_drown";
        } else if (lower.contains("hurt_freeze") || lower.contains("freeze")) {
            lower = "hurt_freeze";
        } else if (lower.contains("hurt_fire") || lower.contains("on_fire")) {
            lower = "hurt_fire";
        } else if (lower.contains("berry")) {
            lower = "hurt_berry";
        } else if (lower.contains("hurt")) {
            lower = "hurt";
        }
        switch (lower) {
            case "pickup" -> {
                float[] out = Dsp.alloc(sampleRate, 0.27);
                Dsp.addBell(out, sampleRate, 0.0, 0.08, 784.0, 0.4, 0.05);
                Dsp.addBell(out, sampleRate, 0.05, 0.12, 1174.7, 0.42, 0.06);
                Dsp.addBell(out, sampleRate, 0.1, 0.16, 1568.0, 0.3, 0.07);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.02, 0.08, 0.08, 0.03, 3000.0, 9000.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.0).withWet(0.1));
            }
            case "hurt" -> {
                return playerHurt(sampleRate, rng, 1.0, 0.0);
            }
            case "hurt_drown" -> {
                float[] out = Dsp.alloc(sampleRate, 0.36);
                SynthFx.addBubbles(out, sampleRate, rng, 0.25, 5, 0.25);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.22, 0.35, 0.06, 180.0, 1400.0);
                Dsp.addThump(out, sampleRate, 0.02, 150.0, 78.0, 0.42, 0.06);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.16));
            }
            case "hurt_freeze" -> {
                float[] out = Dsp.alloc(sampleRate, 0.32);
                Dsp.addModalBank(out, sampleRate, 0.0, new double[] {1800, 2900, 4100, 5600},
                        new double[] {0.35, 0.26, 0.18, 0.12}, 0.09, rng, 0.02);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.12, 0.3, 0.03, 2000.0, 9000.0);
                Dsp.addThump(out, sampleRate, 0.0, 170.0, 90.0, 0.35, 0.05);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.16));
            }
            case "hurt_fire" -> {
                float[] out = SynthFx.fireCrackle(sampleRate, rng, 0.3, 0.5);
                Dsp.addThump(out, sampleRate, 0.0, 165.0, 84.0, 0.45, 0.06);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.18, 0.3, 0.05, 180.0, 1600.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.0).withWet(0.14));
            }
            case "hurt_berry" -> {
                float[] out = Dsp.alloc(sampleRate, 0.22);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.05, 0.4, 0.014, 2200.0, 9000.0);
                Dsp.addModal(out, sampleRate, 0.0, 920.0, 0.02, 0.25, 0.0, 0.0, 0.01);
                Dsp.addThump(out, sampleRate, 0.0, 160.0, 90.0, 0.34, 0.04);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.12));
            }
            case "death" -> {
                float[] out = Dsp.alloc(sampleRate, 0.9);
                Dsp.addChirp(out, sampleRate, 0.0, 0.8, 250.0, 64.0, 0.5, 0.3, 0.015, 0.0, true);
                Dsp.addChirp(out, sampleRate, 0.05, 0.7, 380.0, 92.0, 0.22, 0.24, 0.02, 0.4, true);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.45, 0.32, 0.14, 90.0, 1100.0);
                Dsp.addThump(out, sampleRate, 0.55, 100.0, 42.0, 0.45, 0.1);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-16.5, 0.89, 2.0, 18.0, 0.45, 180.0, 0.2, 1.3, 6.0));
            }
            case "burp" -> {
                float[] out = Dsp.alloc(sampleRate, 0.5);
                double phase = 0.0;
                for (int index = 0; index < out.length; index++) {
                    double t = index / (double) sampleRate;
                    double hz = 112.0 - 40.0 * t + 12.0 * Math.sin(2.0 * Math.PI * 18.0 * t);
                    phase += 2.0 * Math.PI * hz / sampleRate;
                    double env = Math.min(1.0, t / 0.03) * Math.exp(-t / 0.18);
                    double wave = Math.sin(phase) + 0.45 * Math.sin(phase * 2.0) + 0.2 * Math.sin(phase * 3.0);
                    out[index] += (float) (wave * env * 0.4 * (0.7 + 0.3 * Math.sin(2.0 * Math.PI * 14.0 * t)));
                }
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.4, 0.2, 0.14, 150.0, 1400.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.12));
            }
            case "breath" -> {
                float[] out = Dsp.alloc(sampleRate, 0.55);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.5, 0.3, 0.28, 400.0, 3200.0);
                Dsp.sweepFilter(out, sampleRate, 1, 900.0, 1700.0, 1.8, 0.0, 0.5);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-23.0, 0.6, 10.0, 20.0, 0.0, 0.0, 0.0, 0.3, 0.0));
            }
            case "hit" -> {
                float[] out = Dsp.alloc(sampleRate, 0.16);
                Dsp.addThump(out, sampleRate, 0.0, 190.0, 84.0, 0.55, 0.05);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.09, 0.4, 0.025, 220.0, 2600.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.5).withWet(0.12));
            }
            case "attack_weak", "attack_strong", "attack_crit", "attack_sweep", "attack_knockback" -> {
                return playerAttack(lower, sampleRate, rng);
            }
            case "fall_small" -> {
                float[] out = Dsp.alloc(sampleRate, 0.22);
                Dsp.addThump(out, sampleRate, 0.0, 130.0, 62.0, 0.55, 0.055);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.14, 0.3, 0.04, 140.0, 1800.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.0).withWet(0.12));
            }
            case "fall_big" -> {
                float[] out = Dsp.alloc(sampleRate, 0.42);
                Dsp.addThump(out, sampleRate, 0.0, 120.0, 42.0, 0.72, 0.09);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.24, 0.42, 0.07, 90.0, 1500.0);
                Dsp.addGranularImpacts(out, rng, sampleRate, 0.02, 0.18, 4, 0.15, 300.0, 3600.0, 0.02);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-15.5).withWet(0.16));
            }
            case "land" -> {
                float[] out = Dsp.alloc(sampleRate, 0.2);
                Dsp.addThump(out, sampleRate, 0.0, 124.0, 56.0, 0.55, 0.055);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.12, 0.3, 0.035, 130.0, 1700.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.5).withWet(0.12));
            }
            case "step" -> {
                float[] out = Dsp.alloc(sampleRate, 0.14);
                Dsp.addThump(out, sampleRate, 0.0, 104.0, 58.0, 0.36, 0.035);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.09, 0.3, 0.028, 180.0, 2600.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-21.0).withWet(0.1));
            }
            case "eat" -> {
                float[] out = Dsp.alloc(sampleRate, 0.36);
                for (int index = 0; index < 3; index++) {
                    double start = index * 0.1;
                    Dsp.addNoiseBurst(out, rng, sampleRate, start, 0.07, 0.52, 0.024, 700.0, 3800.0);
                    Dsp.addModal(out, sampleRate, start, 180.0 + index * 30.0, 0.03, 0.2, index, 0.0, 0.01);
                }
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.1));
            }
            case "drink" -> {
                float[] out = Dsp.alloc(sampleRate, 0.42);
                for (int index = 0; index < 3; index++) {
                    double start = index * 0.11;
                    Dsp.addChirp(out, sampleRate, start, 0.09, 520.0 - index * 60.0, 210.0, 0.44,
                            0.045, 0.008, index * 0.5, true);
                    Dsp.addNoiseBurst(out, rng, sampleRate, start, 0.06, 0.2, 0.03, 300.0, 1800.0);
                }
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.1));
            }
            case "bowl" -> {
                float[] out = Dsp.alloc(sampleRate, 0.34);
                Dsp.addModalBank(out, sampleRate, 0.0, new double[] {720, 1320, 2140, 3080},
                        new double[] {0.35, 0.24, 0.16, 0.1}, 0.11, rng, 0.015);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.04, 0.2, 0.012, 1600.0, 7500.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.5).withWet(0.16));
            }
            case "splash", "splash_high" -> {
                boolean high = lower.equals("splash_high");
                float[] out = Dsp.alloc(sampleRate, high ? 0.55 : 0.38);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, high ? 0.45 : 0.31, high ? 0.72 : 0.6,
                        high ? 0.13 : 0.09, 300.0, high ? 6500.0 : 5200.0);
                Dsp.sweepFilter(out, sampleRate, 1, high ? 3200.0 : 2200.0, 800.0, 1.6, 0.0, high ? 0.45 : 0.3);
                SynthFx.addBubbles(out, sampleRate, rng, high ? 0.35 : 0.22, high ? 7 : 4, 0.22);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.0).withWet(0.16));
            }
            case "swim" -> {
                float[] out = Dsp.alloc(sampleRate, 0.28);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.25, 0.45, 0.11, 220.0, 2200.0);
                Dsp.sweepFilter(out, sampleRate, 1, 900.0, 500.0, 1.5, 0.0, 0.24);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.0).withWet(0.12));
            }
            case "levelup" -> {
                float[] out = Dsp.alloc(sampleRate, 1.0);
                double[] notes = {523.25, 659.25, 783.99, 1046.5, 1318.5};
                for (int index = 0; index < notes.length; index++) {
                    Dsp.addBell(out, sampleRate, index * 0.085, 0.5, notes[index], 0.32, 0.2);
                }
                Dsp.addPad(out, sampleRate, 0.0, 0.95, 261.63, 0.14, 0.12, 0.35);
                Dsp.addPad(out, sampleRate, 0.0, 0.95, 392.0, 0.1, 0.12, 0.35);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-18.0, 0.85, 2.0, 30.0, 0.55, 260.0, 0.24, 0.5, 7.0));
            }
            case "teleport" -> {
                float[] out = Dsp.alloc(sampleRate, 0.6);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.5, 0.3, 0.22, 400.0, 6500.0);
                Dsp.sweepFilter(out, sampleRate, 1, 600.0, 3200.0, 3.5, 0.0, 0.5);
                Dsp.addChirp(out, sampleRate, 0.05, 0.45, 280.0, 1120.0, 0.28, 0.2, 0.05, 0.0, true);
                Dsp.addBell(out, sampleRate, 0.35, 0.22, 1568.0, 0.2, 0.1);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-18.0, 0.86, 3.0, 18.0, 0.5, 180.0, 0.24, 0.6, 6.0));
            }
            case "equip" -> {
                float[] out = Dsp.alloc(sampleRate, 0.28);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.2, 0.36, 0.06, 500.0, 4200.0);
                Dsp.addModal(out, sampleRate, 0.02, 640.0, 0.035, 0.28, 0.0, 0.0, 0.01);
                Dsp.addModal(out, sampleRate, 0.06, 980.0, 0.028, 0.18, 0.3, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.5).withWet(0.1));
            }
            case "unequip" -> {
                float[] out = Dsp.alloc(sampleRate, 0.24);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.18, 0.32, 0.055, 400.0, 3600.0);
                Dsp.addModal(out, sampleRate, 0.0, 520.0, 0.03, 0.22, 0.0, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.0).withWet(0.1));
            }
            case "wings" -> {
                float[] out = Dsp.alloc(sampleRate, 0.5);
                for (int index = 0; index < 2; index++) {
                    Dsp.addNoiseBurst(out, rng, sampleRate, index * 0.2, 0.18, 0.36, 0.07, 200.0, 2800.0);
                }
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-20.5, 0.75, 3.0, 14.0, 0.4, 120.0, 0.16, 0.4, 5.0));
            }
            default -> {
                float[] out = Dsp.alloc(sampleRate, 0.2);
                Dsp.addThump(out, sampleRate, 0.0, 120.0, 60.0, 0.4, 0.05);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.12, 0.25, 0.04, 200.0, 2400.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.0).withWet(0.1));
            }
        }
    }

    private static PcmBuffer playerHurt(int sampleRate, Dsp.SplitMix64 rng, double pitch, double offset) {
        float[] out = Dsp.alloc(sampleRate, 0.3);
        Dsp.addThump(out, sampleRate, 0.0, 175.0 * pitch, 82.0 * pitch, 0.55, 0.07);
        Dsp.addChirp(out, sampleRate, 0.0, 0.24, 330.0 * pitch, 165.0 * pitch, 0.24, 0.055, 0.006, offset, true);
        Dsp.addChirp(out, sampleRate, 0.0, 0.2, 660.0 * pitch, 330.0 * pitch, 0.12, 0.045, 0.008, 0.4, true);
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.14, 0.35, 0.045, 220.0, 2600.0);
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-16.5, 0.89, 1.0, 10.0, 0.3, 90.0, 0.14, 1.35, 4.0));
    }

    private static PcmBuffer playerAttack(String kind, int sampleRate, Dsp.SplitMix64 rng) {
        double duration = kind.equals("attack_sweep") ? 0.34 : kind.equals("attack_strong") ? 0.28 : 0.22;
        float[] out = Dsp.alloc(sampleRate, duration);
        double gain = kind.equals("attack_knockback") ? 1.1 : 1.0;
        Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, duration * 0.8, 0.38 * gain, duration * 0.32, 420.0, 4600.0);
        Dsp.sweepFilter(out, sampleRate, 1, kind.equals("attack_sweep") ? 2400.0 : 1500.0, 420.0, 1.9, 0.0, duration * 0.8);
        if (kind.equals("attack_strong") || kind.equals("attack_knockback")) {
            Dsp.addThump(out, sampleRate, 0.02, 130.0, 62.0, 0.45 * gain, 0.055);
        }
        if (kind.equals("attack_crit")) {
            Dsp.addBell(out, sampleRate, 0.02, 0.16, 1568.0, 0.24, 0.07);
        }
        return Dsp.finish(out, sampleRate, new Dsp.Finish(-17.5, 0.86, 1.0, 8.0, 0.4, 100.0, 0.14, 0.9, 5.0));
    }
}
