package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.audio.data.SoundRoutingData;

/**
 * 基于关键字的后备分类器，用于标准族语法之外的自定义事件 id。始终返回有意义的合成提示（绝不静音或随机提示）。
 * 规则顺序和结果映射来自核心音频资源。
 */
final class KeywordSoundMapper {

    private KeywordSoundMapper() {
    }

    static SoundMapping mapByKeywords(String normalized, ResourceLocation eventId, long hash) {
        SoundRoutingData.KeywordMapperData data = SoundRoutingData.get().keywordMapper();
        for (SoundRoutingData.KeywordRule rule : data.rules()) {
            if (!containsAny(normalized, rule.matchAny())) {
                continue;
            }
            if (rule.handler().equals("player")) {
                return EntitySoundMapper.mapPlayerAction(normalized);
            }
            return rule.mapping();
        }
        return data.defaultMapping();
    }

    private static boolean containsAny(String value, java.util.List<String> keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
