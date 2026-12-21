package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.audio.data.CatalogData;
import dev.modvoxel.client.audio.synth.MaterialKind;

import java.util.ArrayList;
import java.util.List;

/**
 * 用于有界背景预热的确定性短提示目录。长天气/环境/音乐循环被故意排除并在第一次播放时延迟合成。
 * 目录条目与材料动作来自 {@code modvoxel:audio/synth/catalog.json}。
 */
final class PrewarmCatalog {

    private static final List<ResourceLocation> SHORT_CUES = build();

    private PrewarmCatalog() {
    }

    private static List<ResourceLocation> build() {
        CatalogData.PrewarmCatalog data = CatalogData.get().prewarm();
        List<ResourceLocation> ids = new ArrayList<>(256);
        ids.addAll(data.cues());
        for (String action : data.actions()) {
            for (MaterialKind material : data.materials()) {
                ids.add(material.soundId(action));
            }
        }
        return List.copyOf(ids);
    }

    static List<ResourceLocation> shortHotCues() {
        return SHORT_CUES;
    }

    /**
     * 在后台线程上预触摸内置声音 ID 元数据，因此第一个游戏线程触发器无需支付枚举/类初始化、{@link ResourceLocation} 验证或 {@code ConcurrentHashMap} 插入。不合成 PCM 且不添加缓存条目。
     */
    static void pretouch() {
        shortHotCues();
        CatalogData.PrewarmCatalog data = CatalogData.get().prewarm();
        for (MaterialKind material : MaterialKind.values()) {
            for (String action : data.pretouchActions()) {
                material.soundId(action);
            }
        }
        MaterialKind.classify("stone", false);
    }
}
