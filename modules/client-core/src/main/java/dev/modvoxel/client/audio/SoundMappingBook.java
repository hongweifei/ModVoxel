package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.audio.data.SoundRoutingData;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 每个接收端映射覆盖和确定性回退分辨率。在缓存命中时读取是无锁和无分配的；覆盖优先于 {@link SoundMapper} 默认值。
 * 默认映射来自核心音频资源。
 */
final class SoundMappingBook {

    private final Map<ResourceLocation, SoundMapping> overrides = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, SoundMapping> mapped = new ConcurrentHashMap<>();

    SoundMapping mappingFor(ResourceLocation eventId) {
        if (eventId == null) {
            return SoundRoutingData.get().defaultMapping();
        }
        SoundMapping override = overrides.get(eventId);
        if (override != null) {
            return override;
        }
        SoundMapping existing = mapped.get(eventId);
        if (existing != null) {
            return existing;
        }
        SoundMapping computed = SoundMapper.map(eventId);
        SoundMapping raced = mapped.putIfAbsent(eventId, computed);
        return raced == null ? computed : raced;
    }

    void override(ResourceLocation eventId, SoundMapping mapping) {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(mapping, "mapping");
        overrides.put(eventId, mapping);
    }

    void clear() {
        overrides.clear();
        mapped.clear();
    }
}
