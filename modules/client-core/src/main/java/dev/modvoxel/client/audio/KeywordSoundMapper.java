package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.synth.MaterialKind;

/**
 * 基于关键字的后备分类器，用于标准族语法之外的自定义事件 id。始终返回有意义的合成提示（绝不静音或随机提示）。
 */
final class KeywordSoundMapper {

    private KeywordSoundMapper() {
    }

    static SoundMapping mapByKeywords(String normalized, ResourceLocation eventId, long hash) {
        if (normalized.contains("hurt") || normalized.contains("death")) {
            return EntitySoundMapper.mapPlayerAction(normalized);
        }
        if (normalized.contains("explosion") || normalized.contains("explode")) {
            return new SoundMapping(SoundIds.COMBAT_EXPLOSION, SoundCategory.ENTITY, 1.0f, 1.0f, 32.0f, false);
        }
        if (normalized.contains("thunder") || normalized.contains("lightning")) {
            return new SoundMapping(SoundIds.WEATHER_THUNDER, SoundCategory.WEATHER, 0.9f, 1.0f, 48.0f, false);
        }
        if (normalized.contains("rain")) {
            return new SoundMapping(SoundIds.WEATHER_RAIN, SoundCategory.WEATHER, 0.4f, 1.0f, 24.0f, true);
        }
        if (normalized.contains("music") || normalized.contains("song")) {
            return new SoundMapping(SoundIds.MUSIC_MENU, SoundCategory.MUSIC, 0.42f, 1.0f, 64.0f, true);
        }
        if (normalized.contains("step")) {
            return new SoundMapping(SoundIds.material(MaterialKind.STONE, "step"), SoundCategory.BLOCK, 0.45f, 1.0f, 16.0f, false);
        }
        if (normalized.contains("break")) {
            return new SoundMapping(SoundIds.material(MaterialKind.STONE, "break"), SoundCategory.BLOCK, 0.85f, 1.0f, 16.0f, false);
        }
        if (normalized.contains("place")) {
            return new SoundMapping(SoundIds.material(MaterialKind.STONE, "place"), SoundCategory.BLOCK, 0.8f, 1.0f, 16.0f, false);
        }
        if (normalized.contains("hit") || normalized.contains("attack")) {
            return new SoundMapping(SoundIds.COMBAT_HIT, SoundCategory.ENTITY, 0.75f, 1.0f, 16.0f, false);
        }
        if (normalized.contains("pickup") || normalized.contains("item")) {
            return new SoundMapping(SoundIds.PLAYER_PICKUP, SoundCategory.PLAYER, 0.65f, 1.0f, 16.0f, false);
        }
        if (normalized.contains("click") || normalized.contains("button")) {
            return new SoundMapping(SoundIds.UI_CLICK, SoundCategory.UI, 0.65f, 1.0f, 16.0f, false);
        }
        if (normalized.contains("water") || normalized.contains("splash")) {
            return new SoundMapping(SoundIds.PLAYER_SPLASH, SoundCategory.PLAYER, 0.65f, 1.0f, 16.0f, false);
        }
        if (normalized.contains("wind") || normalized.contains("ambient") || normalized.contains("loop")) {
            return new SoundMapping(SoundIds.AMBIENT_WIND, SoundCategory.AMBIENT, 0.3f, 1.0f, 24.0f, true);
        }
        // 为完全未知的自定义 ID 提供有意义的环境提示（绝不静音或随机闪烁）。
        return new SoundMapping(SoundIds.AMBIENT_CAVE, SoundCategory.AMBIENT, 0.3f, 1.0f, 24.0f, false);
    }
}
