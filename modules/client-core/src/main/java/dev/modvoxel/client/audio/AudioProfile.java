package dev.modvoxel.client.audio;

import dev.modvoxel.api.sound.AudioSettings;

/**
 * {@link AudioEngine#setLowMemoryProfile(boolean)} 应用的内存/声部预热预设。桌面使用 {@link #BALANCED}；手机默认为 {@link #LOW_MEMORY}。
 */
enum AudioProfile {

    BALANCED(SoundBank.DEFAULT_MAX_CACHE_ENTRIES, SoundBank.DEFAULT_MAX_CACHE_BYTES,
            AudioSettings.MAX_VOICES, 64, 4L * 1024L * 1024L),
    LOW_MEMORY(SoundBank.LOW_MEMORY_MAX_CACHE_ENTRIES, SoundBank.LOW_MEMORY_MAX_CACHE_BYTES,
            AudioEngine.LOW_MEMORY_MAX_VOICES, 24, 1536L * 1024L);

    private final int cacheEntries;
    private final long cacheBytes;
    private final int maxVoices;
    private final int prewarmEntries;
    private final long prewarmBytes;

    AudioProfile(int cacheEntries, long cacheBytes, int maxVoices, int prewarmEntries, long prewarmBytes) {
        this.cacheEntries = cacheEntries;
        this.cacheBytes = cacheBytes;
        this.maxVoices = maxVoices;
        this.prewarmEntries = prewarmEntries;
        this.prewarmBytes = prewarmBytes;
    }

    static AudioProfile of(boolean lowMemory) {
        return lowMemory ? LOW_MEMORY : BALANCED;
    }

    int cacheEntries() {
        return cacheEntries;
    }

    long cacheBytes() {
        return cacheBytes;
    }

    int maxVoices() {
        return maxVoices;
    }

    int prewarmEntries() {
        return prewarmEntries;
    }

    long prewarmBytes() {
        return prewarmBytes;
    }
}
