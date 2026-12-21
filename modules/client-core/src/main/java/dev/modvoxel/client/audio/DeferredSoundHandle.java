package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.PositionalSound;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.api.sound.SoundHandle;

/**
 * 对于线程输出，{@link AudioEngine#play(PositionalSound)} 立即返回线程安全句柄。该请求在音频线程上解析并稍后附加；连接之前进行的音量/音调/位置/暂停/停止更新将重播到混音器声部手柄上。
 */
final class DeferredSoundHandle implements SoundHandle {

    private final long id;
    private final PositionalSound baseRequest;
    private SoundHandle delegate;
    private volatile boolean stopped;
    private volatile boolean paused;
    private volatile float volume = Float.NaN;
    private volatile float pitch = Float.NaN;
    private volatile Vec3 position;

    DeferredSoundHandle(long id, PositionalSound baseRequest) {
        this.id = id;
        this.baseRequest = baseRequest;
    }

    PositionalSound adjustedRequest(PositionalSound request) {
        PositionalSound adjusted = request;
        float v = volume;
        if (!Float.isNaN(v)) {
            adjusted = adjusted.withVolume(v);
        }
        float p = pitch;
        if (!Float.isNaN(p)) {
            adjusted = adjusted.withPitch(p);
        }
        Vec3 pos = position;
        if (pos != null && adjusted.positional() && !adjusted.attachedToEntity()) {
            adjusted = adjusted.withPosition(pos);
        }
        return adjusted;
    }

    synchronized void attach(SoundHandle mixerHandle) {
        delegate = mixerHandle;
        if (stopped) {
            mixerHandle.stop();
            return;
        }
        float v = volume;
        if (!Float.isNaN(v)) {
            mixerHandle.setVolume(v);
        }
        float p = pitch;
        if (!Float.isNaN(p)) {
            mixerHandle.setPitch(p);
        }
        Vec3 pos = position;
        if (pos != null) {
            mixerHandle.setPosition(pos);
        }
        if (paused) {
            mixerHandle.pause();
        }
    }

    void markStopped() {
        stopped = true;
    }

    @Override
    public long id() {
        return id;
    }

    @Override
    public ResourceLocation sound() {
        return baseRequest.sound();
    }

    @Override
    public SoundCategory category() {
        return baseRequest.category();
    }

    @Override
    public synchronized void stop() {
        stopped = true;
        SoundHandle current = delegate;
        if (current != null) {
            current.stop();
        }
    }

    @Override
    public synchronized void pause() {
        paused = true;
        SoundHandle current = delegate;
        if (current != null && !stopped) {
            current.pause();
        }
    }

    @Override
    public synchronized void resume() {
        paused = false;
        SoundHandle current = delegate;
        if (current != null && !stopped) {
            current.resume();
        }
    }

    @Override
    public synchronized void setVolume(float newVolume) {
        if (Float.isFinite(newVolume) && newVolume >= 0.0f) {
            volume = newVolume;
            SoundHandle current = delegate;
            if (current != null && !stopped) {
                current.setVolume(newVolume);
            }
        }
    }

    @Override
    public synchronized void setPitch(float newPitch) {
        if (Float.isFinite(newPitch) && newPitch >= 0.01f && newPitch <= 8.0f) {
            pitch = newPitch;
            SoundHandle current = delegate;
            if (current != null && !stopped) {
                current.setPitch(newPitch);
            }
        }
    }

    @Override
    public synchronized void setPosition(Vec3 newPosition) {
        if (newPosition != null) {
            position = newPosition;
            SoundHandle current = delegate;
            if (current != null && !stopped) {
                current.setPosition(newPosition);
            }
        }
    }

    @Override
    public boolean isPlaying() {
        if (stopped) {
            return false;
        }
        SoundHandle current = delegate;
        return current == null || current.isPlaying();
    }

    @Override
    public boolean isStopped() {
        if (stopped) {
            return true;
        }
        SoundHandle current = delegate;
        return current != null && current.isStopped();
    }
}
