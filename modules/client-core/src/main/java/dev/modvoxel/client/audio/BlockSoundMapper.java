package dev.modvoxel.client.audio;

import dev.modvoxel.client.audio.data.SoundRoutingData;
import dev.modvoxel.client.audio.synth.MaterialKind;

import java.util.List;

/**
 * 奇偶校验方块事件 ids （{@code block.<subject>.<action>}）的映射规则：将主题分类为 {@link MaterialKind}，标准化动作系列并导出音量/音高。规则表来自核心音频资源。
 */
final class BlockSoundMapper {

    private BlockSoundMapper() {
    }

    static SoundMapping mapBlock(String[] parts, long hash) {
        SoundRoutingData.BlockMapperData data = SoundRoutingData.get().blockMapper();
        String subject = parts.length > 1 ? parts[1] : data.defaultSubject();
        String actionTokens = parts.length > 2 ? SoundMapperTokens.join(parts, 2) : data.defaultAction();
        MaterialKind material = MaterialKind.classify(subject, subject.contains("water") || subject.contains("lava"));
        String action = normalizeAction(actionTokens, data);
        float volume = data.actionVolumes().getOrDefault(action, data.defaultVolume());
        float pitch = data.pitchBase()
                + (((hash >>> 32) & 0xFF) / 255.0f - 0.5f) * data.pitchSpread();
        return new SoundMapping(material.soundId(action), data.category(), volume, pitch,
                data.range(), data.looping());
    }

    static String normalizeAction(String tokens, SoundRoutingData.ActionRules data) {
        for (SoundRoutingData.ActionRule rule : data.rules()) {
            for (String keyword : rule.matchAny()) {
                if (tokens.contains(keyword)) {
                    return rule.action();
                }
            }
        }
        return data.defaultNormalizedAction();
    }

    private static String normalizeAction(String tokens, SoundRoutingData.BlockMapperData data) {
        for (SoundRoutingData.ActionRule rule : data.rules()) {
            for (String keyword : rule.matchAny()) {
                if (tokens.contains(keyword)) {
                    return rule.action();
                }
            }
        }
        return data.defaultNormalizedAction();
    }
}
