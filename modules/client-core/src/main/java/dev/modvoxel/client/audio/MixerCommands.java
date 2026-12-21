package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.api.sound.PositionalSound;
import dev.modvoxel.api.sound.SoundAttenuation;
import dev.modvoxel.api.sound.SoundCategory;

/**
 * Mixer 命令层次结构通过有界无锁命令队列进行交换。命令是不可变的记录，除了 {@link Raw} 之外，它在每次入队之前都会被池化并完全覆盖，因此游戏线程的即发即弃路径不执行任何分配。
 */
final class MixerCommands {

    private MixerCommands() {
    }

    sealed interface Command permits Raw, Play, Stop, StopAll, StopCategory, StopSound,
            PauseVoice, Volume, Pitch, Position {
    }

    /** 可变的池化即发即弃播放命令；同一时间仅由一个队列持有。 */
    static final class Raw implements Command {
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
        PcmBuffer buffer;

        void clear() {
            sound = null;
            buffer = null;
        }
    }

    record Play(MixerVoiceHandle handle, PositionalSound request, PcmBuffer buffer) implements Command {
    }

    record Stop(long voiceId) implements Command {
    }

    record StopAll() implements Command {
    }

    record StopCategory(SoundCategory category) implements Command {
    }

    record StopSound(ResourceLocation sound) implements Command {
    }

    record PauseVoice(long voiceId, boolean paused) implements Command {
    }

    record Volume(long voiceId, float volume) implements Command {
    }

    record Pitch(long voiceId, float pitch) implements Command {
    }

    record Position(long voiceId, Vec3 position) implements Command {
    }
}
