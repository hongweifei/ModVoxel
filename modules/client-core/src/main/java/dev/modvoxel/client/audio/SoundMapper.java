package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.audio.data.SoundRoutingData;

import java.util.Locale;

/**
 * 每个注册声音事件 id 的确定性映射/分类。路径对齐格式的 id
 * （{@code entity.*}，{@code block.*}，{@code item.*}，{@code music.*}，{@code ambient.*}，{@code weather.*}，{@code ui.*}，{@code event.*}）按关键字分类为专用合成声音 id 和混音参数；没有注册的事件映射到静音或随机信号。模组可以通过 {@link GameplaySoundSink#registerMapping} 覆盖任何映射。
 *
 * <p>该外观标准化/哈希 id 并分派到内聚规则类：{@link BuiltinSoundMapper}、{@link BlockSoundMapper}、{@link EntitySoundMapper}、{@link ItemSoundMapper}、{@link WorldSoundMapper} 和 {@link KeywordSoundMapper}。规则表来自 {@code modvoxel:audio/sound-mappings.json}。</p>
 */
public final class SoundMapper {

    private SoundMapper() {
    }

    /** 将任何事件 id 映射到确定性的合成声音映射。 */
    public static SoundMapping map(ResourceLocation eventId) {
        SoundRoutingData data = SoundRoutingData.get();
        if (eventId == null) {
            return data.defaultMapping();
        }
        String normalized = SoundMapperTokens.normalize(eventId.path());
        String[] parts = normalized.isEmpty() ? new String[] {""} : normalized.split("/");
        long hash = SoundMapperTokens.hash(normalized);
        // 内置专用 ID 使用带有斜杠分隔路径的 modvoxel 命名空间；平价
        // 事件 ids 使用点分隔路径（命名空间 modvoxel.base/minecraft）。
        if (ResourceLocation.DEFAULT_NAMESPACE.equals(eventId.namespace()) && !eventId.path().contains(".")) {
            SoundMapping dedicated = BuiltinSoundMapper.map(parts, eventId, hash);
            if (dedicated != null) {
                return dedicated;
            }
        }
        SoundMapping fixed = data.dispatch().fixed().get(parts[0]);
        if (fixed != null) {
            return fixed;
        }
        SoundRoutingData.Handler handler = data.dispatch().handlers().get(parts[0]);
        if (handler == null) {
            handler = data.dispatch().defaultHandler();
        }
        return switch (handler) {
            case UI -> WorldSoundMapper.mapUi(parts, eventId, hash);
            case BLOCK -> BlockSoundMapper.mapBlock(parts, hash);
            case ENTITY -> EntitySoundMapper.mapEntity(parts, hash);
            case ITEM -> ItemSoundMapper.mapItem(parts, hash);
            case DISC -> WorldSoundMapper.mapDisc(hash);
            case MUSIC -> WorldSoundMapper.mapMusic(parts, hash);
            case AMBIENT -> WorldSoundMapper.mapAmbient(parts, hash);
            case WEATHER -> WorldSoundMapper.mapWeather(parts, hash);
            case EVENT -> WorldSoundMapper.mapEvent(parts, hash);
            case KEYWORDS -> KeywordSoundMapper.mapByKeywords(normalized, eventId, hash);
        };
    }

    public static SoundMapping map(String path) {
        return map(ResourceLocation.of(ResourceLocation.DEFAULT_NAMESPACE, path.toLowerCase(Locale.ROOT)));
    }
}
