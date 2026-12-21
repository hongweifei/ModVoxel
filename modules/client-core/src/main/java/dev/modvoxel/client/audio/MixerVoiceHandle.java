package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.api.sound.SoundHandle;

/**
 * 适用于一台搅拌机声部的螺纹安全手柄。控制方法验证输入并将不可变命令排入混音器的无锁命令环上；他们从不直接接触音频线程状态。
 */
final class MixerVoiceHandle implements SoundHandle {

    private final long id;
    private final ResourceLocation sound;
    private final SoundCategory category;
    private final AudioMixer mixer;
    private volatile boolean stopped;

    MixerVoiceHandle(long id, ResourceLocation sound, SoundCategory category, AudioMixer mixer) {
        this.id = id;
        this.sound = sound;
        this.category = category;
        this.mixer = mixer;
    }

    @Override
    public long id() {
        return id;
    }

    @Override
    public ResourceLocation sound() {
        return sound;
    }

    @Override
    public SoundCategory category() {
        return category;
    }

    @Override
    public void stop() {
        stopped = true;
        mixer.enqueue(new MixerCommands.Stop(id));
    }

    @Override
    public void pause() {
        if (!stopped) {
            mixer.enqueue(new MixerCommands.PauseVoice(id, true));
        }
    }

    @Override
    public void resume() {
        if (!stopped) {
            mixer.enqueue(new MixerCommands.PauseVoice(id, false));
        }
    }

    @Override
    public void setVolume(float volume) {
        if (Float.isFinite(volume) && volume >= 0.0f) {
            mixer.enqueue(new MixerCommands.Volume(id, volume));
        }
    }

    @Override
    public void setPitch(float pitch) {
        if (Float.isFinite(pitch) && pitch >= 0.01f && pitch <= 8.0f) {
            mixer.enqueue(new MixerCommands.Pitch(id, pitch));
        }
    }

    @Override
    public void setPosition(Vec3 position) {
        if (position != null) {
            mixer.enqueue(new MixerCommands.Position(id, position));
        }
    }

    @Override
    public boolean isPlaying() {
        return !stopped;
    }

    @Override
    public boolean isStopped() {
        return stopped;
    }

    void markStopped() {
        stopped = true;
    }
}
