package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.data.SoundRoutingData;

/**
 * 实体和玩家奇偶 ID 的映射规则，包括动作系列标准化和专用玩家动作提示。实体听起来决心 {@code modvoxel:entity/<subject>/<family>}。
 * 关键词、类别与增益表来自核心音频资源；匹配与路径生成算法保持不变。
 */
final class EntitySoundMapper {

    private EntitySoundMapper() {
    }

    static SoundMapping mapEntity(String[] parts, long hash) {
        SoundRoutingData.EntityMapperData data = SoundRoutingData.get().entityMapper();
        String subject = parts.length > 1 ? parts[1] : data.defaultSubject();
        String actionTokens = parts.length > 2 ? SoundMapperTokens.join(parts, 2) : data.defaultAction();
        if (subject.equals(data.playerSubject())) {
            return mapPlayerAction(actionTokens, data.player());
        }
        if (subject.equals(data.lightningSubject())) {
            return actionTokens.contains(data.lightning().thunderKeyword())
                    ? data.lightning().thunder() : data.lightning().defaultMapping();
        }
        for (SoundRoutingData.ProjectileRule projectile : data.projectiles()) {
            if (subject.contains(projectile.subjectKeyword())
                    && actionTokens.contains(projectile.actionKeyword())) {
                return projectile.mapping();
            }
        }
        String family = entityFamily(actionTokens, data);
        float volume = data.familyVolumes().getOrDefault(family, data.defaultFamilyVolume());
        float range = family.equals(data.explodeFamily()) ? data.explodeRange() : data.defaultRange();
        ResourceLocation sound = SoundIds.entity(SoundMapperTokens.sanitize(subject), family);
        return new SoundMapping(sound, data.category(), volume, data.pitch(), range, data.looping());
    }

    static SoundMapping mapPlayerAction(String rawAction) {
        SoundRoutingData.EntityPlayerData data = SoundRoutingData.get().entityMapper().player();
        return mapPlayerAction(rawAction, data);
    }

    private static SoundMapping mapPlayerAction(String rawAction, SoundRoutingData.EntityPlayerData data) {
        String tokens = rawAction.replace('/', '.');
        ResourceLocation sound = data.defaultSound();
        float volume = data.defaultVolume();
        for (SoundRoutingData.EntityPlayerRule rule : data.rules()) {
            if (containsAny(tokens, rule.matchAny())) {
                sound = rule.sound();
                volume = rule.volume();
                break;
            }
        }
        return new SoundMapping(sound, data.category(), volume, data.pitch(), data.range(), data.looping());
    }

    private static String entityFamily(String tokens, SoundRoutingData.EntityMapperData data) {
        for (SoundRoutingData.FamilyRule rule : data.familyRules()) {
            if (containsAny(tokens, rule.matchAny())) {
                return rule.family();
            }
        }
        return data.defaultFamily();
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
