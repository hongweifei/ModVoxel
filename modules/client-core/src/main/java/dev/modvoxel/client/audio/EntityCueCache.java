package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 已解析的实体提示描述符的线程安全缓存由实体类型 id 和操作键入。避免对实体环境/伤害/攻击/步骤调用进行每事件 {@code ResourceLocation}/mapping 构建。
 */
final class EntityCueCache {

    private static final ResourceLocation GENERIC_ENTITY =
            ResourceLocation.of(ResourceLocation.DEFAULT_NAMESPACE, "generic");

    record EntityCue(ResourceLocation sound, SoundMapping mapping, long seed) {
    }

    private final Map<ResourceLocation, Map<String, EntityCue>> cache = new ConcurrentHashMap<>();

    EntityCue cue(ResourceLocation entityTypeId, String action, SoundMappingBook mappings) {
        ResourceLocation entityKey = entityTypeId == null ? GENERIC_ENTITY : entityTypeId;
        String actionKey = action == null ? "ambient" : action;
        Map<String, EntityCue> cues = cache.get(entityKey);
        if (cues == null) {
            Map<String, EntityCue> created = new ConcurrentHashMap<>();
            Map<String, EntityCue> raced = cache.putIfAbsent(entityKey, created);
            cues = raced == null ? created : raced;
        }
        EntityCue cue = cues.get(actionKey);
        if (cue == null) {
            String subject = entityKey.path().toLowerCase(Locale.ROOT);
            ResourceLocation synth = SoundIds.entity(subject, actionKey);
            SoundMapping mapping = mappings.mappingFor(synth);
            EntityCue created = new EntityCue(mapping.sound(), mapping, subject.hashCode());
            EntityCue raced = cues.putIfAbsent(actionKey, created);
            cue = raced == null ? created : raced;
        }
        return cue;
    }

    void clear() {
        cache.clear();
    }
}
