package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/**
 * 物品/交互声音合成：盔甲装备、工具、骨粉、瓶子、刷子、水桶、捆绑、种植、染料、点火、角、蜡、剪刀、望远镜、图腾和翻页。
 */
final class ItemSynth {

    private ItemSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        String lower = kind.toLowerCase(Locale.ROOT);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        if (lower.contains("armor/equip_generic") || lower.equals("equip_generic")) {
            lower = "equip_generic";
        } else if (lower.contains("equip_iron") || lower.contains("equip_gold") || lower.contains("equip_diamond")
                || lower.contains("equip_copper") || lower.contains("equip_chain") || lower.contains("equip_netherite")
                || lower.contains("armor/equip_chain") || lower.contains("armor/equip_copper")) {
            lower = "equip_metal";
        } else if (lower.contains("armor/equip") || lower.contains("armor.equip")) {
            lower = "equip_leather";
        } else if (lower.contains("unequip")) {
            lower = "unequip";
        } else if (lower.contains("bucket.fill_lava") || lower.contains("bucket.empty_lava")) {
            lower = "bucket_lava";
        } else if (lower.contains("bucket.fill")) {
            lower = "bucket_fill";
        } else if (lower.contains("bucket.empty")) {
            lower = "bucket_empty";
        } else if (lower.contains("page_turn")) {
            lower = "page_turn";
        }
        switch (lower) {
            case "equip_metal" -> {
                float[] out = Dsp.alloc(sampleRate, 0.32);
                Dsp.addModalBank(out, sampleRate, 0.0, new double[] {900, 1840, 2760, 3900},
                        new double[] {0.36, 0.26, 0.18, 0.12}, 0.09, rng, 0.015);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.12, 0.28, 0.04, 500.0, 4500.0);
                Dsp.addThump(out, sampleRate, 0.0, 140.0, 78.0, 0.28, 0.04);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.16));
            }
            case "equip_leather", "equip_generic", "equip", "unequip" -> {
                float[] out = Dsp.alloc(sampleRate, 0.28);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.2, 0.42, 0.06, 300.0, 2600.0);
                Dsp.addThump(out, sampleRate, 0.0, 130.0, 76.0, 0.3, 0.045);
                Dsp.addModal(out, sampleRate, 0.02, 620.0, 0.03, 0.18, 0.0, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.5).withWet(0.1));
            }
            case "axe", "tool_dig" -> {
                float[] out = Dsp.alloc(sampleRate, 0.3);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.24, 0.48, 0.08, 700.0, 4800.0);
                Dsp.sweepFilter(out, sampleRate, 1, 800.0, 2200.0, 2.0, 0.0, 0.22);
                Dsp.addThump(out, sampleRate, 0.02, 140.0, 76.0, 0.28, 0.05);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.12));
            }
            case "bone_meal" -> {
                float[] out = Dsp.alloc(sampleRate, 0.38);
                Dsp.addGranularImpacts(out, rng, sampleRate, 0.0, 0.28, 12, 0.2, 800.0, 7000.0, 0.02);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.0).withWet(0.1));
            }
            case "bottle" -> {
                float[] out = Dsp.alloc(sampleRate, 0.3);
                Dsp.addBell(out, sampleRate, 0.0, 0.14, 1480.0, 0.32, 0.08);
                Dsp.addBell(out, sampleRate, 0.03, 0.12, 2210.0, 0.2, 0.06);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.04, 0.2, 0.012, 1800.0, 8000.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.5).withWet(0.14));
            }
            case "brush" -> {
                float[] out = Dsp.alloc(sampleRate, 0.3);
                for (int index = 0; index < 4; index++) {
                    Dsp.addNoiseBurst(out, rng, sampleRate, index * 0.055, 0.06, 0.24, 0.025, 800.0, 4200.0);
                }
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.0).withWet(0.1));
            }
            case "bucket_fill", "bucket_empty" -> {
                boolean fill = lower.equals("bucket_fill");
                float[] out = Dsp.alloc(sampleRate, 0.42);
                Dsp.addModal(out, sampleRate, fill ? 0.0 : 0.18, 780.0, 0.05, 0.3, 0.0, 0.0, 0.01);
                Dsp.addModal(out, sampleRate, fill ? 0.0 : 0.18, 1280.0, 0.04, 0.2, 0.3, 0.0, 0.01);
                Dsp.addNoiseBurst(out, rng, sampleRate, fill ? 0.08 : 0.0, 0.3, 0.4, 0.09, 280.0, 3600.0);
                SynthFx.addBubbles(out, sampleRate, rng, 0.26, 4, 0.18);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.16));
            }
            case "bucket_lava" -> {
                float[] out = SynthFx.moltenLavaSound(sampleRate, rng);
                return Dsp.finish(out, sampleRate, Dsp.Finish.impact(-17.0).withWet(0.18));
            }
            case "bundle" -> {
                float[] out = Dsp.alloc(sampleRate, 0.22);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.18, 0.4, 0.055, 280.0, 2400.0);
                Dsp.addThump(out, sampleRate, 0.02, 120.0, 72.0, 0.24, 0.04);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.0).withWet(0.08));
            }
            case "plant" -> {
                float[] out = Dsp.alloc(sampleRate, 0.22);
                Dsp.addThump(out, sampleRate, 0.0, 150.0, 84.0, 0.3, 0.04);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.14, 0.32, 0.04, 600.0, 3600.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.0).withWet(0.1));
            }
            case "dye" -> {
                float[] out = Dsp.alloc(sampleRate, 0.26);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.18, 0.38, 0.055, 800.0, 5200.0);
                Dsp.addGranularImpacts(out, rng, sampleRate, 0.02, 0.14, 5, 0.1, 1200.0, 6000.0, 0.016);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.0).withWet(0.1));
            }
            case "ignite" -> {
                float[] out = Dsp.alloc(sampleRate, 0.42);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.04, 0.42, 0.012, 1800.0, 9000.0);
                Dsp.addModal(out, sampleRate, 0.0, 2100.0, 0.022, 0.28, 0.0, 0.0, 0.01);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.03, 0.34, 0.34, 0.11, 180.0, 2400.0);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-18.5).withWet(0.14));
            }
            case "horn" -> {
                float[] out = Dsp.alloc(sampleRate, 0.85);
                SynthFx.addBrass(out, sampleRate, rng, 0.0, 0.78, 196.0, 0.45);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-17.5, 0.88, 10.0, 60.0, 0.45, 260.0, 0.22, 1.0, 7.0));
            }
            case "wax" -> {
                float[] out = Dsp.alloc(sampleRate, 0.32);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.24, 0.3, 0.09, 220.0, 1800.0);
                Dsp.sweepFilter(out, sampleRate, 0, 500.0, 1400.0, 1.4, 0.0, 0.24);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.5).withWet(0.08));
            }
            case "shears" -> {
                float[] out = Dsp.alloc(sampleRate, 0.2);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.03, 0.4, 0.01, 2000.0, 9000.0);
                Dsp.addModal(out, sampleRate, 0.0, 1680.0, 0.03, 0.32, 0.0, 0.0, 0.01);
                Dsp.addModal(out, sampleRate, 0.05, 2260.0, 0.028, 0.24, 0.3, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.0).withWet(0.12));
            }
            case "spyglass" -> {
                float[] out = Dsp.alloc(sampleRate, 0.24);
                Dsp.addModal(out, sampleRate, 0.0, 560.0, 0.03, 0.32, 0.0, 0.0, 0.01);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.06, 0.22, 0.02, 500.0, 4200.0);
                Dsp.addChirp(out, sampleRate, 0.05, 0.14, 320.0, 480.0, 0.18, 0.06, 0.01, 0.0, true);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-20.5).withWet(0.1));
            }
            case "totem" -> {
                float[] out = Dsp.alloc(sampleRate, 0.9);
                double[] notes = {392.0, 587.33, 783.99, 1174.7};
                for (int index = 0; index < notes.length; index++) {
                    Dsp.addBell(out, sampleRate, index * 0.07, 0.5, notes[index], 0.34, 0.18);
                }
                Dsp.addPad(out, sampleRate, 0.0, 0.85, 196.0, 0.16, 0.1, 0.3);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-18.0, 0.86, 3.0, 25.0, 0.5, 240.0, 0.22, 0.5, 6.0));
            }
            case "page_turn" -> {
                return UiSynth.synthesize("page_turn", sampleRate, seed);
            }
            default -> {
                float[] out = Dsp.alloc(sampleRate, 0.26);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.18, 0.36, 0.055, 400.0, 3600.0);
                Dsp.addModal(out, sampleRate, 0.0, 620.0, 0.03, 0.22, 0.0, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, Dsp.Finish.small(-19.5).withWet(0.1));
            }
        }
    }
}
