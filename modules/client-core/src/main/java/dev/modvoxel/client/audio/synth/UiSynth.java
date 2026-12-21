package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/**
 * UI 提示合成：轻量级模态点击、响铃确认、翻页、切换、悬停/滚动刻和错误蜂鸣声。单声道、简短且标准化，用于即时菜单反馈。
 */
final class UiSynth {

    private UiSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        String lower = kind.toLowerCase(Locale.ROOT);
        Dsp.SplitMix64 rng = new Dsp.SplitMix64(seed);
        if (lower.contains("toast.in")) {
            lower = "open";
        } else if (lower.contains("toast.out")) {
            lower = "close";
        } else if (lower.contains("toast.challenge")) {
            lower = "confirm";
        } else if (lower.contains("bubble")) {
            lower = "pop";
        } else if (lower.contains("page")) {
            lower = "page_turn";
        } else if (lower.contains("select") || lower.contains("tab") || lower.contains("loom")) {
            lower = "tab";
        } else if (lower.contains("click") || lower.contains("take_result")) {
            lower = "click";
        }
        float[] out;
        switch (lower) {
            case "hover" -> {
                out = Dsp.alloc(sampleRate, 0.055);
                Dsp.addModal(out, sampleRate, 0.0, 1220.0, 0.014, 0.35, 0.0, 0.0, 0.01);
                Dsp.addModal(out, sampleRate, 0.0, 1840.0, 0.009, 0.14, 0.3, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-24.0, 0.6, 0.3, 4.0, 0.0, 0.0, 0.0, 0.4, 0.0));
            }
            case "confirm" -> {
                out = Dsp.alloc(sampleRate, 0.34);
                Dsp.addBell(out, sampleRate, 0.0, 0.12, 659.25, 0.4, 0.07);
                Dsp.addBell(out, sampleRate, 0.08, 0.14, 987.77, 0.42, 0.08);
                Dsp.addBell(out, sampleRate, 0.16, 0.17, 1318.5, 0.36, 0.09);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-20.0, 0.8, 0.4, 8.0, 0.0, 0.0, 0.0, 0.5, 0.0));
            }
            case "error" -> {
                out = Dsp.alloc(sampleRate, 0.32);
                Dsp.addModal(out, sampleRate, 0.0, 330.0, 0.06, 0.42, 0.0, 0.0, 0.01);
                Dsp.addModal(out, sampleRate, 0.0, 495.0, 0.045, 0.18, 0.2, 0.0, 0.01);
                Dsp.addModal(out, sampleRate, 0.12, 247.0, 0.08, 0.44, 0.0, 0.0, 0.01);
                Dsp.addModal(out, sampleRate, 0.12, 370.5, 0.06, 0.15, 0.4, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-20.0, 0.8, 0.4, 8.0, 0.0, 0.0, 0.0, 0.7, 0.0));
            }
            case "open" -> {
                out = Dsp.alloc(sampleRate, 0.22);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.16, 0.25, 0.06, 900.0, 6500.0);
                Dsp.addChirp(out, sampleRate, 0.0, 0.17, 420.0, 820.0, 0.36, 0.08, 0.006, 0.0, true);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-21.0, 0.78, 0.5, 8.0, 0.0, 0.0, 0.0, 0.5, 0.0));
            }
            case "close" -> {
                out = Dsp.alloc(sampleRate, 0.22);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.16, 0.25, 0.06, 700.0, 5200.0);
                Dsp.addChirp(out, sampleRate, 0.0, 0.17, 780.0, 400.0, 0.36, 0.08, 0.006, 0.0, true);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-21.0, 0.78, 0.5, 8.0, 0.0, 0.0, 0.0, 0.5, 0.0));
            }
            case "navigate" -> {
                out = Dsp.alloc(sampleRate, 0.06);
                Dsp.addModal(out, sampleRate, 0.0, 1040.0, 0.014, 0.38, 0.0, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-23.0, 0.65, 0.3, 4.0, 0.0, 0.0, 0.0, 0.4, 0.0));
            }
            case "tab" -> {
                out = Dsp.alloc(sampleRate, 0.11);
                Dsp.addModal(out, sampleRate, 0.0, 880.0, 0.016, 0.34, 0.0, 0.0, 0.01);
                Dsp.addModal(out, sampleRate, 0.045, 1175.0, 0.016, 0.28, 0.2, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-22.0, 0.7, 0.3, 5.0, 0.0, 0.0, 0.0, 0.4, 0.0));
            }
            case "scroll" -> {
                out = Dsp.alloc(sampleRate, 0.045);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.035, 0.3, 0.012, 1800.0, 7000.0);
                Dsp.addModal(out, sampleRate, 0.0, 1500.0, 0.01, 0.18, 0.0, 0.0, 0.01);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-25.0, 0.55, 0.2, 4.0, 0.0, 0.0, 0.0, 0.3, 0.0));
            }
            case "pop" -> {
                out = Dsp.alloc(sampleRate, 0.09);
                Dsp.addChirp(out, sampleRate, 0.0, 0.08, 560.0, 980.0, 0.4, 0.03, 0.004, 0.0, true);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-21.0, 0.75, 0.3, 5.0, 0.0, 0.0, 0.0, 0.4, 0.0));
            }
            case "page_turn" -> {
                out = Dsp.alloc(sampleRate, 0.2);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.18, 0.4, 0.07, 1200.0, 7500.0);
                Dsp.sweepFilter(out, sampleRate, 1, 1800.0, 700.0, 1.8, 0.0, 0.18);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-22.0, 0.7, 1.0, 8.0, 0.0, 0.0, 0.0, 0.4, 0.0));
            }
            case "toggle_on", "toggle_off" -> {
                boolean on = lower.endsWith("on");
                out = Dsp.alloc(sampleRate, 0.12);
                Dsp.addChirp(out, sampleRate, 0.0, 0.11, on ? 620.0 : 880.0, on ? 880.0 : 620.0, 0.38,
                        0.05, 0.004, 0.0, true);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-21.5, 0.74, 0.3, 5.0, 0.0, 0.0, 0.0, 0.4, 0.0));
            }
            default -> { // 点击
                out = Dsp.alloc(sampleRate, 0.085);
                Dsp.addModal(out, sampleRate, 0.0, 880.0, 0.02, 0.4, 0.0, 0.0, 0.01);
                Dsp.addModal(out, sampleRate, 0.0, 1760.0, 0.012, 0.14, 0.3, 0.0, 0.01);
                Dsp.addNoiseBurst(out, rng, sampleRate, 0.0, 0.02, 0.16, 0.007, 1500.0, 7500.0);
                return Dsp.finish(out, sampleRate, new Dsp.Finish(-21.0, 0.76, 0.3, 5.0, 0.0, 0.0, 0.0, 0.45, 0.0));
            }
        }
    }
}
