package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.PcmBuffer;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 用于已解析 PCM 缓冲区的线程安全有界 LRU 缓存。条目数量和估计的 PCM 字节数均有上限；超过 60% 字节预算的大型循环缓冲区不会进入缓存，因此一个较长的音乐/环境音轨无法驱逐热提示工作集。所有方法都在缓存映射表上同步；解析本身在音频线程或预热线程上运行，不在游戏线程上运行。
 */
final class SoundCache {

    private static final class CacheKey {
        ResourceLocation id;
        int sampleRate;
        long seed;

        CacheKey() {
        }

        CacheKey(ResourceLocation id, int sampleRate, long seed) {
            this.id = id;
            this.sampleRate = sampleRate;
            this.seed = seed;
        }

        @Override
        public int hashCode() {
            int result = id == null ? 0 : id.hashCode();
            result = 31 * result + sampleRate;
            result = 31 * result + Long.hashCode(seed);
            return result;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof CacheKey key
                    && sampleRate == key.sampleRate
                    && seed == key.seed
                    && Objects.equals(id, key.id);
        }
    }

    private final Map<CacheKey, PcmBuffer> entries = new LinkedHashMap<>(64, 0.75f, true);
    /** 重复使用查找键；由 {@link #entries} 监视器保护并且从未插入。 */
    private final CacheKey lookupKey = new CacheKey();
    private long cachedBytes;
    private volatile int maxEntries;
    private volatile long maxBytes;
    private final AtomicLong evictions = new AtomicLong();

    SoundCache(int defaultEntries, long defaultBytes) {
        this.maxEntries = clampEntries(defaultEntries);
        this.maxBytes = clampBytes(defaultBytes);
    }

    void setLimits(int entryLimit, long byteLimit) {
        maxEntries = clampEntries(entryLimit);
        maxBytes = clampBytes(byteLimit);
        synchronized (entries) {
            trim();
        }
    }

    int maxEntries() {
        return maxEntries;
    }

    long maxBytes() {
        return maxBytes;
    }

    long evictions() {
        return evictions.get();
    }

    int size() {
        synchronized (entries) {
            return entries.size();
        }
    }

    long bytes() {
        synchronized (entries) {
            return cachedBytes;
        }
    }

    boolean isCached(ResourceLocation id, int sampleRate, long seed) {
        if (id == null) {
            return false;
        }
        synchronized (entries) {
            return entries.containsKey(prepareLookup(id, sampleRate, seed));
        }
    }

    /** 返回常驻缓冲区，触及其 LRU 位置，或未命中 {@code null}。 */
    PcmBuffer get(ResourceLocation id, int sampleRate, long seed) {
        synchronized (entries) {
            return entries.get(prepareLookup(id, sampleRate, seed));
        }
    }

    /** 呼叫者必须握住 {@link #entries} 监视器。 */
    private CacheKey prepareLookup(ResourceLocation id, int sampleRate, long seed) {
        lookupKey.id = id;
        lookupKey.sampleRate = sampleRate;
        lookupKey.seed = seed;
        return lookupKey;
    }

    /**
     * 插入 {@code buffer} 除非另一个线程已经缓存了相同的键。如果存在则返回赛车缓冲区，否则返回 {@code null}。过大或超过预算的条目将被跳过。
     */
    PcmBuffer putIfAbsent(ResourceLocation id, int sampleRate, long seed, PcmBuffer buffer) {
        long bytes = estimateBytes(buffer);
        synchronized (entries) {
            CacheKey key = prepareLookup(id, sampleRate, seed);
            PcmBuffer raced = entries.get(key);
            if (raced != null) {
                return raced;
            }
            long limitBytes = maxBytes;
            long singleEntryLimit = Math.max(256L * 1024L, (limitBytes * 3L) / 5L);
            if (bytes <= limitBytes && bytes <= singleEntryLimit) {
                entries.put(new CacheKey(id, sampleRate, seed), buffer);
                cachedBytes += bytes;
                trim();
            }
            return null;
        }
    }

    /** 呼叫者必须握住缓存监视器。 */
    private void trim() {
        int entryLimit = maxEntries;
        long byteLimit = maxBytes;
        while ((entries.size() > entryLimit || cachedBytes > byteLimit) && entries.size() > 1) {
            var iterator = entries.entrySet().iterator();
            if (!iterator.hasNext()) {
                break;
            }
            var eldest = iterator.next();
            cachedBytes -= estimateBytes(eldest.getValue());
            iterator.remove();
            evictions.incrementAndGet();
        }
    }

    private static long estimateBytes(PcmBuffer buffer) {
        long channels = buffer.isStereo() ? 2L : 1L;
        return buffer.length() * channels * 4L + 128L;
    }

    private static int clampEntries(int value) {
        return Math.max(4, Math.min(1024, value));
    }

    private static long clampBytes(long value) {
        return Math.max(256L * 1024L, value);
    }
}
