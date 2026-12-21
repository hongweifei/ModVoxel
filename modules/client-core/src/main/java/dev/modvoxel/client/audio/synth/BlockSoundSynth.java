package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

import java.util.Locale;

/**
 * 音频块-族调度：将音频块路径/动作标记标准化到 43 种材质调色板上，并将物理建模合成委托给 {@link MaterialSynth}/{@link MaterialProfiles}。
 */
final class BlockSoundSynth {

    private BlockSoundSynth() {
    }

    static PcmBuffer synthesize(String[] parts, int sampleRate, long seed) {
        if (parts.length == 2) {
            // 例如 modvoxel.base:block.break -> 方块/中断
            return MaterialSynth.synthesize(MaterialKind.STONE, parts[1], sampleRate, seed);
        }
        String subject = SynthPaths.part(parts, 1, "stone");
        String action = parts.length > 2 ? SynthPaths.join(parts, 2) : "break";
        MaterialKind material = MaterialKind.parse(subject, null);
        if (material == null) {
            material = MaterialKind.classify(subject, subject.contains("water") || subject.contains("lava"));
        }
        String mappedAction = mapBlockAction(action, material);
        return MaterialSynth.synthesize(material, mappedAction, sampleRate, seed);
    }

    private static String mapBlockAction(String action, MaterialKind material) {
        String lower = action.toLowerCase(Locale.ROOT);
        if (lower.contains("break") || lower.contains("destroy")) {
            return "break";
        }
        if (lower.contains("place") || lower.contains("spawn")) {
            return "place";
        }
        if (lower.contains("fall")) {
            return "fall";
        }
        if (lower.contains("land")) {
            return "land";
        }
        if (lower.contains("step")) {
            return "step";
        }
        if (lower.contains("hit") || lower.contains("crack")) {
            return "hit";
        }
        if (lower.contains("chime") || lower.contains("resonate")) {
            return "chime";
        }
        if (lower.contains("open")) {
            return "open";
        }
        if (lower.contains("close")) {
            return "close";
        }
        if (lower.contains("click") || lower.contains("press") || lower.contains("toggle")
                || lower.contains("lock") || lower.contains("power") || lower.contains("tilt")
                || lower.contains("attach") || lower.contains("detach") || lower.contains("flick")
                || lower.contains("switch") || lower.contains("trip")) {
            return "click";
        }
        if (lower.contains("fill")) {
            return "fill";
        }
        if (lower.contains("empty") || lower.contains("drain")) {
            return "empty";
        }
        return "use";
    }
}
