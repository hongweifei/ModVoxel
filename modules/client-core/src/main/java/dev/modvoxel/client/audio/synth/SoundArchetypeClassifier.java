package dev.modvoxel.client.audio.synth;

import dev.modvoxel.client.audio.data.ArchetypeData;

import java.util.List;
import java.util.Locale;

/**
 * 关键字分类器将主题 ID 映射到 {@link SoundArchetype}。规则顺序、婴儿前缀与结果来自
 * {@code modvoxel:audio/synth/archetypes.json}；此处保留规范化与匹配算法。
 */
final class SoundArchetypeClassifier {

    private SoundArchetypeClassifier() {
    }

    static SoundArchetype classify(String subject) {
        ArchetypeData data = ArchetypeData.get();
        if (subject == null || subject.isBlank()) {
            return data.emptyResult();
        }
        String key = subject.toLowerCase(Locale.ROOT);
        String babyPrefix = data.babyPrefix();
        if (key.contains(babyPrefix)) {
            key = key.substring(key.indexOf(babyPrefix) + babyPrefix.length());
        }
        for (ArchetypeData.ClassifierRule rule : data.classifierRules()) {
            if (containsAny(key, rule.matchAny()) || rule.exactAny().contains(key)) {
                return rule.result();
            }
        }
        return data.emptyResult();
    }

    private static boolean containsAny(String value, List<String> keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
