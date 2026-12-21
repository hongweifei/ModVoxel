package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.AudioSettings;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.api.sound.PositionalSound;
import dev.modvoxel.api.sound.SoundAttenuation;
import dev.modvoxel.api.sound.SoundCategory;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * {@link MixerVoice} 槽位和声部生命周期策略的固定容量池：启动、每个声音并发上限、优先级窃取、削减和命令应用程序帮助程序。所有突变都发生在音频线程上；计数器是原子的/volatile，用于无锁统计快照。
 */
final class MixerVoicePool {

    private final MixerVoice[] voices = new MixerVoice[AudioSettings.MAX_VOICES];
    private final AtomicLong totalPlayed = new AtomicLong();
    private final AtomicInteger stolenVoices = new AtomicInteger();
    private final AtomicInteger droppedVoices = new AtomicInteger();
    private long nextSequence;
    private volatile int activeVoices;

    MixerVoicePool() {
        for (int index = 0; index < voices.length; index++) {
            voices[index] = new MixerVoice();
        }
    }

    MixerVoice[] voices() {
        return voices;
    }

    long totalPlayed() {
        return totalPlayed.get();
    }

    int stolenVoices() {
        return stolenVoices.get();
    }

    int droppedVoices() {
        return droppedVoices.get();
    }

    int activeVoices() {
        return activeVoices;
    }

    boolean hasActiveVoices() {
        return activeVoices > 0;
    }

    void incrementDropped() {
        droppedVoices.incrementAndGet();
    }

    void startVoice(MixerVoiceHandle handle, PositionalSound request, PcmBuffer buffer, int limit) {
        Vec3 position = request.position();
        startVoice(handle, request.sound(), request.category(),
                position == null ? 0.0 : position.x(),
                position == null ? 0.0 : position.y(),
                position == null ? 0.0 : position.z(),
                position != null, request.entityId(), request.volume(), request.pitch(), request.pan(),
                request.range(), request.attenuation(), request.looping(), request.priority(),
                request.maxConcurrent(), buffer, limit);
    }

    void startVoice(MixerVoiceHandle handle, ResourceLocation sound, SoundCategory category,
            double x, double y, double z, boolean hasPosition, int entityId, float volume, float pitch,
            float pan, float range, SoundAttenuation attenuation, boolean looping, int priority,
            int maxConcurrent, PcmBuffer buffer, int limit) {
        if (buffer == null || buffer.length() == 0) {
            if (handle != null) {
                handle.markStopped();
            }
            return;
        }
        int maxConcurrentClamped = Math.max(1, maxConcurrent);
        int sameSound = 0;
        MixerVoice oldestSame = null;
        for (MixerVoice voice : voices) {
            if (voice.active && voice.sound.equals(sound)) {
                sameSound++;
                if (oldestSame == null || voice.sequence < oldestSame.sequence) {
                    oldestSame = voice;
                }
            }
        }
        if (sameSound >= maxConcurrentClamped && oldestSame != null) {
            oldestSame.deactivate();
            stolenVoices.incrementAndGet();
        }
        int active = countActive();
        if (active >= limit) {
            MixerVoice victim = null;
            for (MixerVoice voice : voices) {
                if (!voice.active) {
                    continue;
                }
                if (victim == null
                        || voice.priority < victim.priority
                        || (voice.priority == victim.priority && voice.sequence < victim.sequence)) {
                    victim = voice;
                }
            }
            if (victim == null) {
                if (handle != null) {
                    handle.markStopped();
                }
                droppedVoices.incrementAndGet();
                return;
            }
            if (priority < victim.priority) {
                if (handle != null) {
                    handle.markStopped();
                }
                droppedVoices.incrementAndGet();
                return;
            }
            victim.deactivate();
            stolenVoices.incrementAndGet();
        }
        MixerVoice slot = null;
        for (MixerVoice voice : voices) {
            if (!voice.active) {
                slot = voice;
                break;
            }
        }
        if (slot == null) {
            if (handle != null) {
                handle.markStopped();
            }
            droppedVoices.incrementAndGet();
            return;
        }
        slot.id = handle == null ? 0L : handle.id();
        slot.buffer = buffer;
        slot.leftRaw = buffer.rawSamples();
        slot.rightRaw = buffer.rawRightSamples();
        slot.stereo = buffer.isStereo();
        slot.sound = sound;
        slot.category = category;
        slot.volume = volume;
        slot.pitch = pitch;
        slot.pan = pan;
        slot.posX = x;
        slot.posY = y;
        slot.posZ = z;
        slot.fallbackX = x;
        slot.fallbackY = y;
        slot.fallbackZ = z;
        slot.hasPosition = hasPosition;
        slot.fallbackHasPosition = hasPosition;
        slot.entityId = entityId;
        slot.range = range;
        slot.attenuation = attenuation;
        slot.looping = looping;
        slot.positional = hasPosition || entityId >= 0;
        slot.priority = priority;
        slot.sequence = nextSequence++;
        slot.cursor = 0.0;
        slot.active = true;
        slot.paused = false;
        slot.handle = handle;
        totalPlayed.incrementAndGet();
        refreshActiveCount();
    }

    void stopVoice(long voiceId) {
        MixerVoice voice = findVoice(voiceId);
        if (voice != null) {
            voice.deactivate();
        }
    }

    void stopAll() {
        for (MixerVoice voice : voices) {
            if (voice.active) {
                voice.deactivate();
            }
        }
    }

    void stopCategory(SoundCategory category) {
        for (MixerVoice voice : voices) {
            if (voice.active && voice.category == category) {
                voice.deactivate();
            }
        }
    }

    void stopSound(ResourceLocation sound) {
        for (MixerVoice voice : voices) {
            if (voice.active && voice.sound.equals(sound)) {
                voice.deactivate();
            }
        }
    }

    void pauseVoice(long voiceId, boolean paused) {
        MixerVoice voice = findVoice(voiceId);
        if (voice != null && voice.active) {
            voice.paused = paused;
        }
    }

    void setVoiceVolume(long voiceId, float volume) {
        MixerVoice voice = findVoice(voiceId);
        if (voice != null && voice.active && Float.isFinite(volume) && volume >= 0.0f) {
            voice.volume = volume;
        }
    }

    void setVoicePitch(long voiceId, float pitch) {
        MixerVoice voice = findVoice(voiceId);
        if (voice != null && voice.active && Float.isFinite(pitch) && pitch >= 0.01f && pitch <= 8.0f) {
            voice.pitch = pitch;
        }
    }

    void setVoicePosition(long voiceId, Vec3 position) {
        MixerVoice voice = findVoice(voiceId);
        if (voice != null && voice.active && voice.positional && voice.entityId < 0) {
            voice.posX = position.x();
            voice.posY = position.y();
            voice.posZ = position.z();
            voice.hasPosition = true;
        }
    }

    private MixerVoice findVoice(long id) {
        for (MixerVoice voice : voices) {
            if (voice.active && voice.id == id) {
                return voice;
            }
        }
        return null;
    }

    private int countActive() {
        int count = 0;
        for (MixerVoice voice : voices) {
            if (voice.active) {
                count++;
            }
        }
        return count;
    }

    void refreshActiveCount() {
        activeVoices = countActive();
    }

    void trimToBudget(int limit) {
        int active = countActive();
        while (active > limit) {
            MixerVoice victim = null;
            for (MixerVoice voice : voices) {
                if (!voice.active) {
                    continue;
                }
                if (victim == null || voice.priority < victim.priority
                        || (voice.priority == victim.priority && voice.sequence < victim.sequence)) {
                    victim = voice;
                }
            }
            if (victim == null) {
                return;
            }
            victim.deactivate();
            active--;
        }
        refreshActiveCount();
    }
}
