package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.audio.data.SoundRoutingData;

/**
 * 将物品/交互奇偶 ID （{@code item.*}）的规则映射到专用的物品/战斗/玩家提示，包括确定性的山羊角音高变化。
 * 关键词顺序与提示参数来自核心音频资源。
 */
final class ItemSoundMapper {

    private ItemSoundMapper() {
    }

    static SoundMapping mapItem(String[] parts, long hash) {
        SoundRoutingData.ItemMapperData data = SoundRoutingData.get().itemMapper();
        String joined = SoundMapperTokens.join(parts, 1).replace('/', '.');
        ResourceLocation sound = data.defaultSound();
        for (SoundRoutingData.ItemRule rule : data.rules()) {
            if (!containsAny(joined, rule.matchAny())) {
                continue;
            }
            sound = rule.sound();
            for (SoundRoutingData.ItemOverride override : rule.ifContains()) {
                if (joined.contains(override.contains())) {
                    sound = override.sound();
                    break;
                }
            }
            break;
        }
        float volume = sound.equals(data.pageTurnSound()) ? data.pageTurnVolume() : data.volume();
        float pitch = data.pitch();
        if (sound.equals(data.hornSound())) {
            long variant = Math.floorMod(hash, data.hornVariants());
            pitch = data.hornPitchBase() + variant * data.hornPitchStep();
        }
        return new SoundMapping(sound, data.category(), volume, pitch, data.range(), data.looping());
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
