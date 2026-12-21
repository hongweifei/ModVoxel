package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.audio.synth.MaterialKind;

import java.util.ArrayList;
import java.util.List;

/**
 * 用于有界背景预热的确定性短提示目录。长天气/环境/音乐循环被故意排除并在第一次播放时延迟合成。
 */
final class PrewarmCatalog {

    private static final List<ResourceLocation> SHORT_CUES = build();

    private PrewarmCatalog() {
    }

    private static List<ResourceLocation> build() {
        List<ResourceLocation> ids = new ArrayList<>(256);
        ids.addAll(List.of(
                SoundIds.UI_HOVER, SoundIds.UI_CLICK, SoundIds.UI_CONFIRM, SoundIds.UI_ERROR,
                SoundIds.UI_OPEN, SoundIds.UI_CLOSE, SoundIds.UI_NAVIGATE, SoundIds.UI_TAB,
                SoundIds.UI_SCROLL, SoundIds.UI_POP, SoundIds.UI_PAGE_TURN,
                SoundIds.PLAYER_PICKUP, SoundIds.PLAYER_HURT, SoundIds.PLAYER_DEATH,
                SoundIds.PLAYER_EAT, SoundIds.PLAYER_DRINK, SoundIds.PLAYER_STEP, SoundIds.PLAYER_LAND,
                SoundIds.PLAYER_ATTACK_WEAK, SoundIds.PLAYER_ATTACK_STRONG, SoundIds.PLAYER_ATTACK_CRIT,
                SoundIds.PLAYER_SPLASH, SoundIds.PLAYER_SWIM, SoundIds.COMBAT_HIT,
                SoundIds.COMBAT_EXPLOSION, SoundIds.COMBAT_SWING));
        MaterialKind[] coreMaterials = {
                MaterialKind.STONE, MaterialKind.DEEPSLATE, MaterialKind.TUFF, MaterialKind.CALCITE,
                MaterialKind.WOOD, MaterialKind.OAK, MaterialKind.BIRCH, MaterialKind.SPRUCE,
                MaterialKind.GRASS, MaterialKind.SAND, MaterialKind.GRAVEL, MaterialKind.SNOW,
                MaterialKind.ICE, MaterialKind.GLASS, MaterialKind.METAL, MaterialKind.COPPER,
                MaterialKind.WOOL, MaterialKind.TERRACOTTA, MaterialKind.CONCRETE, MaterialKind.WATER,
                MaterialKind.LAVA, MaterialKind.LEAVES, MaterialKind.PLANT, MaterialKind.CROP,
                MaterialKind.DOOR, MaterialKind.TRAPDOOR, MaterialKind.CHEST, MaterialKind.BARREL,
                MaterialKind.FURNACE, MaterialKind.ANVIL, MaterialKind.BREWING, MaterialKind.ENCHANTING,
                MaterialKind.PORTAL, MaterialKind.COPPER_CHEST};
        String[] actions = {"step", "break", "place", "hit", "fall", "land"};
        for (String action : actions) {
            for (MaterialKind material : coreMaterials) {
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
        for (MaterialKind material : MaterialKind.values()) {
            for (String action : MATERIAL_ACTIONS) {
                material.soundId(action);
            }
        }
        MaterialKind.classify("stone", false);
    }

    private static final String[] MATERIAL_ACTIONS = {
            "break", "place", "step", "hit", "fall", "land",
            "open", "close", "use", "chime", "click", "fill", "empty"
    };
}
