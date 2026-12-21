package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.audio.data.SoundRoutingData;

import java.util.Locale;

/**
 * 音频块-族调度：将音频块路径/动作标记标准化到 43 种材质调色板上，并将物理建模合成委托给 {@link MaterialSynth} 与核心材质资源。
 * 动作标准化规则来自核心音频资源。
 */
final class BlockSoundSynth {

    private BlockSoundSynth() {
    }

    static PcmBuffer synthesize(String[] parts, int sampleRate, long seed) {
        SoundRoutingData.ActionRules rules = SoundRoutingData.get().builtin().blockSynth();
        if (parts.length == 2) {
            // 例如 modvoxel.base:block.break -> 方块/中断
            return MaterialSynth.synthesize(MaterialKind.STONE, parts[1], sampleRate, seed);
        }
        String subject = SynthPaths.part(parts, 1, rules.defaultSubject());
        String action = parts.length > 2 ? SynthPaths.join(parts, 2) : rules.defaultAction();
        MaterialKind material = MaterialKind.parse(subject, null);
        if (material == null) {
            material = MaterialKind.classify(subject, subject.contains("water") || subject.contains("lava"));
        }
        String mappedAction = normalizeAction(action, rules);
        return MaterialSynth.synthesize(material, mappedAction, sampleRate, seed);
    }

    private static String normalizeAction(String action, SoundRoutingData.ActionRules rules) {
        String lower = action.toLowerCase(Locale.ROOT);
        for (SoundRoutingData.ActionRule rule : rules.rules()) {
            for (String keyword : rule.matchAny()) {
                if (lower.contains(keyword)) {
                    return rule.action();
                }
            }
        }
        return rules.defaultNormalizedAction();
    }
}
