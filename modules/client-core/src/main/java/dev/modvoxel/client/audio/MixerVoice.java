package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.api.sound.SoundAttenuation;
import dev.modvoxel.api.sound.SoundCategory;

/**
 * 每声部混合状态可变。所有字段和突变均归音频线程所有；只有 {@link MixerVoiceHandle} 和 volatile 计数器对其他线程可见。
 */
final class MixerVoice {

    long id;
    PcmBuffer buffer;
    float[] leftRaw;
    float[] rightRaw;
    boolean stereo;
    ResourceLocation sound;
    SoundCategory category;
    float volume;
    float pitch;
    float pan;
    double posX;
    double posY;
    double posZ;
    double fallbackX;
    double fallbackY;
    double fallbackZ;
    boolean hasPosition;
    boolean fallbackHasPosition;
    int entityId;
    float range;
    SoundAttenuation attenuation;
    boolean looping;
    boolean positional;
    int priority;
    long sequence;
    double cursor;
    boolean active;
    boolean paused;
    MixerVoiceHandle handle;

    /** 停用此槽位并将任何暴露的手柄标记为停止。 */
    void deactivate() {
        active = false;
        buffer = null;
        leftRaw = null;
        rightRaw = null;
        if (handle != null) {
            handle.markStopped();
        }
        handle = null;
    }
}
