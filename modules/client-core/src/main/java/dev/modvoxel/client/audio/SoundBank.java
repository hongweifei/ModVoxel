package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.api.sound.PositionalSound;
import dev.modvoxel.api.sound.SoundGenerationContext;
import dev.modvoxel.api.sound.SoundRegistry;
import dev.modvoxel.api.sound.SoundSource;
import dev.modvoxel.client.audio.synth.ProceduralSoundLibrary;

import java.util.Collection;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

/**
 * 将声音 ID 解析为 PCM 缓冲区，并有界 LRU 缓存。查找顺序是：模组提供的 {@link SoundRegistry} 条目（也覆盖内置），然后是原始程序合成器，然后是未知模组 ID 的确定性通用提示。
 *
 * <p>解析设计为在专用音频或预热线程上运行，不在游戏或渲染线程上运行。缓存命中是简单的映射表查找；缓存受条目数量和字节预算限制，因此预热集合不会耗尽内存。</p>
 */
public final class SoundBank {

    /** 平衡桌面默认设置：小型热提示缓存（远低于 16 MiB）。 */
    public static final int DEFAULT_MAX_CACHE_ENTRIES = 128;
    public static final long DEFAULT_MAX_CACHE_BYTES = 16L * 1024L * 1024L;
    /** 低内存移动配置文件：只有少数最近使用的提示会保留。 */
    public static final int LOW_MEMORY_MAX_CACHE_ENTRIES = 40;
    public static final long LOW_MEMORY_MAX_CACHE_BYTES = 6L * 1024L * 1024L;

    private final SoundRegistry registry;
    private final SoundCache cache = new SoundCache(DEFAULT_MAX_CACHE_ENTRIES, DEFAULT_MAX_CACHE_BYTES);
    private final AtomicLong cacheHits = new AtomicLong();
    private final AtomicLong cacheMisses = new AtomicLong();
    private final AtomicLong generated = new AtomicLong();

    public SoundBank(SoundRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    /**
     * 调整 LRU 缓存边界并立即驱逐不再适合的条目。在发动机启动前（或运行时）调用；缓存锁保证并发解析调用的安全。
     */
    public SoundBank setCacheLimits(int maxEntries, long maxBytes) {
        cache.setLimits(maxEntries, maxBytes);
        return this;
    }

    public int maxCacheEntries() {
        return cache.maxEntries();
    }

    public long maxCacheBytes() {
        return cache.maxBytes();
    }

    public long cacheEvictions() {
        return cache.evictions();
    }

    /** 当确切的 id/rate/seed 分辨率当前驻留在缓存中时为 true。 */
    public boolean isCached(ResourceLocation id, int sampleRate, long seed) {
        return cache.isCached(id, sampleRate, seed);
    }

    public SoundBank() {
        this(new SoundRegistry());
    }

    public SoundRegistry registry() {
        return registry;
    }

    public PcmBuffer resolve(PositionalSound request) {
        Objects.requireNonNull(request, "request");
        return resolve(request.sound(), PcmBuffer.DEFAULT_SAMPLE_RATE, request.seed());
    }

    public PcmBuffer resolve(ResourceLocation id, int sampleRate, long seed) {
        Objects.requireNonNull(id, "id");
        if (sampleRate <= 0) {
            throw new IllegalArgumentException("Sample rate must be positive, got " + sampleRate);
        }
        PcmBuffer cached = cache.get(id, sampleRate, seed);
        if (cached != null) {
            cacheHits.incrementAndGet();
            return cached;
        }
        cacheMisses.incrementAndGet();
        generated.incrementAndGet();
        PcmBuffer buffer = generate(id, sampleRate, seed);
        PcmBuffer raced = cache.putIfAbsent(id, sampleRate, seed, buffer);
        return raced != null ? raced : buffer;
    }

    private PcmBuffer generate(ResourceLocation id, int sampleRate, long seed) {
        SoundSource source = registry.source(id).orElse(null);
        if (source != null) {
            PcmBuffer buffer = source.generate(new SoundGenerationContext(id, sampleRate, seed));
            if (buffer == null) {
                return PcmBuffer.silence(sampleRate, 0);
            }
            return buffer;
        }
        return ProceduralSoundLibrary.generateOrGeneric(id, sampleRate, seed);
    }

    /**
     * 在调用（后台/预热）线程上合成并缓存提供的 id。返回新生成的缓冲区的个数；当 {@code cancelled} 变为 true 时提前停止。
     */
    public int prewarm(Collection<ResourceLocation> ids, int sampleRate, BooleanSupplier cancelled) {
        return prewarm(ids, sampleRate, cancelled, maxCacheEntries(), maxCacheBytes());
    }

    /**
     * 有界预热：在超过 {@code maxEntries} 常驻条目或缓存 PCM 的 {@code maxBytes}（加上调用者的取消检查）之前停止。由后台预热线程使用，因此预热永远不会填充堆或在移动设备上触发 GC 风暴​​。
     */
    public int prewarm(Collection<ResourceLocation> ids, int sampleRate, BooleanSupplier cancelled,
            int maxEntries, long maxBytes) {
        int count = 0;
        int entryLimit = Math.max(1, Math.min(maxEntries, maxCacheEntries()));
        long byteLimit = Math.max(0L, Math.min(maxBytes, maxCacheBytes()));
        for (ResourceLocation id : ids) {
            if (cancelled != null && cancelled.getAsBoolean()) {
                break;
            }
            if (id == null) {
                continue;
            }
            if (cacheSize() >= entryLimit || cacheBytes() >= byteLimit) {
                break;
            }
            long before = generated.get();
            resolve(id, sampleRate, 0L);
            if (generated.get() != before) {
                count++;
            }
        }
        return count;
    }

    public int cacheSize() {
        return cache.size();
    }

    public long cacheBytes() {
        return cache.bytes();
    }

    public long cacheHits() {
        return cacheHits.get();
    }

    public long cacheMisses() {
        return cacheMisses.get();
    }

    public long generatedCount() {
        return generated.get();
    }
}
