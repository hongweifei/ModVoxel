package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.data.TrackData;

/**
 * 从环境状态中确定性的环境床和音乐曲目选择。轨道表加载自 {@code modvoxel:audio/tracks.json}；
 * 此类型只保留选择算法，{@link AmbientController} 管理活动句柄/生命周期。
 */
final class AmbientTrackSpec {

    record Track(String id, String type, ResourceLocation sound, SoundCategory category, float volume,
                 int priority) {
    }

    private AmbientTrackSpec() {
    }

    static Track ambientFor(boolean underwater, boolean inLava) {
        TrackData data = TrackData.get();
        String key = inLava ? "lava" : (underwater ? "water" : "wind");
        return toTrack(data.ambientBed(key));
    }

    static Track musicFor(float daylight) {
        TrackData data = TrackData.get();
        String key = daylight < data.musicNightDaylightThreshold() ? "night" : "day";
        return toTrack(data.musicBed(key));
    }

    private static Track toTrack(TrackData.SelectionTrack source) {
        return new Track(source.id(), source.type(), source.sound(), source.category(), source.volume(),
                source.priority());
    }
}
