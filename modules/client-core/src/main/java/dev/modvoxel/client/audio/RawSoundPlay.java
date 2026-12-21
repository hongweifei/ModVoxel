package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundAttenuation;
import dev.modvoxel.api.sound.SoundCategory;

/**
 * 可变池化的即发即弃播放负载从游戏线程排队到音频线程。在每次入队之前完全覆盖，因此热路径不执行堆分配。
 */
final class RawSoundPlay {

    ResourceLocation sound;
    SoundCategory category;
    double x;
    double y;
    double z;
    boolean hasPosition;
    int entityId;
    float volume;
    float pitch;
    float pan;
    float range;
    SoundAttenuation attenuation;
    boolean looping;
    int priority;
    int maxConcurrent;
    long seed;
}
