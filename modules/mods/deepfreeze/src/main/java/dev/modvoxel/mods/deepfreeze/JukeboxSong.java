package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 在 {@code modvoxel.deepfreeze:jukebox_song} 下注册的点唱机歌曲元数据。
 *
 * @param id 歌曲标识符
 * @param lengthTicks 游戏中赛道长度刻，至少 1
 * @param comparatorOutput 播放时的比较器信号强度，以 {@code [0, 15]} 为单位
 */
public record JukeboxSong(ResourceLocation id, int lengthTicks, int comparatorOutput) {

    public JukeboxSong {
        Objects.requireNonNull(id, "id");
        if (lengthTicks < 1 || lengthTicks > 24_000) {
            throw new IllegalArgumentException("Jukebox song lengthTicks must be in [1, 24000]");
        }
        if (comparatorOutput < 0 || comparatorOutput > 15) {
            throw new IllegalArgumentException("Jukebox comparatorOutput must be in [0, 15]");
        }
    }
}
