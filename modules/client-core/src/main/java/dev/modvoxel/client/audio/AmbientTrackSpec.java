package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;

/**
 * 从环境状态中确定性的环境床和音乐曲目选择。纯粹的助手，所以 {@link AmbientController} 只管理活动句柄/生命周期。
 */
final class AmbientTrackSpec {

    record Track(ResourceLocation sound, SoundCategory category, float volume, int priority) {
    }

    private static final Track WIND = new Track(SoundIds.AMBIENT_WIND, SoundCategory.WEATHER, 0.22f, -1);
    private static final Track WATER = new Track(SoundIds.AMBIENT_WATER, SoundCategory.AMBIENT, 0.30f, -1);
    private static final Track LAVA = new Track(SoundIds.AMBIENT_LAVA, SoundCategory.AMBIENT, 0.36f, -1);
    private static final Track OVERWORLD_DAY = new Track(SoundIds.MUSIC_OVERWORLD_DAY, SoundCategory.MUSIC, 0.32f, 10);
    private static final Track OVERWORLD_NIGHT = new Track(SoundIds.MUSIC_OVERWORLD_NIGHT, SoundCategory.MUSIC, 0.32f, 10);

    private AmbientTrackSpec() {
    }

    static Track ambientFor(boolean underwater, boolean inLava) {
        if (inLava) {
            return LAVA;
        }
        return underwater ? WATER : WIND;
    }

    static Track musicFor(float daylight) {
        return daylight < 0.3f ? OVERWORLD_NIGHT : OVERWORLD_DAY;
    }
}
