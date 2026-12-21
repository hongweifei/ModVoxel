package dev.modvoxel.api.sound;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;

/**
 * 用于播放一种或预定声音的句柄声部。方法是线程安全的，并且是音频线程的排队控制命令；在 {@link #stop()} 或自然完成 {@link #isPlaying()} 之后返回 {@code false}。
 */
public interface SoundHandle {

    long id();

    ResourceLocation sound();

    SoundCategory category();

    void stop();

    void pause();

    void resume();

    void setVolume(float volume);

    void setPitch(float pitch);

    /** 更新位置声部的位置；对于非位置声部被忽略。 */
    void setPosition(Vec3 position);

    boolean isPlaying();

    boolean isStopped();
}
