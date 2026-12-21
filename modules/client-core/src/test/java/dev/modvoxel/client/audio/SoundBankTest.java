package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.AudioSettings;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.api.sound.SoundRegistry;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundBankTest {

    private static final int RATE = 48_000;
    private static final long WAIT_TIMEOUT_MILLIS = 15_000L;

    private static PcmBuffer tone(int frames) {
        float[] samples = new float[frames];
        for (int index = 0; index < frames; index++) {
            samples[index] = (float) Math.sin(index * 0.01) * 0.3f;
        }
        return PcmBuffer.of(samples);
    }

    @Test
    void cacheEntryAndByteLimitsEvictLeastRecentlyUsedAndSkipLargeLoops() {
        cacheHonorsEntryLimitAndEvictsLeastRecentlyUsed();
        cacheHonorsByteBudgetAndSkipsLargeLoopAdmission();
    }

    @Test
    void prewarmAndLowMemoryProfilesRespectBudgets() throws InterruptedException {
        boundedPrewarmStopsAtBudgetAndNeverPrewarmsLongLoops();
        lowMemoryProfileCapsCacheAndVoicesAndRestoresFullProfile();
    }

    private void cacheHonorsEntryLimitAndEvictsLeastRecentlyUsed() {
        SoundRegistry registry = new SoundRegistry();
        List<ResourceLocation> ids = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            ResourceLocation id = ResourceLocation.of("test", "cache_" + index);
            ids.add(id);
            registry.override(id, context -> tone(1024));
        }
        SoundBank bank = new SoundBank(registry).setCacheLimits(4, 1024L * 1024L);
        for (int index = 0; index < 4; index++) {
            bank.resolve(ids.get(index), RATE, 0L);
        }
        // 触摸 id 0，因此 id 1 成为最近最少使用的条目；然后触发驱逐。
        bank.resolve(ids.get(0), RATE, 0L);
        bank.resolve(ids.get(4), RATE, 0L);
        assertEquals(4, bank.cacheSize());
        assertTrue(bank.isCached(ids.get(0), RATE, 0L));
        assertFalse(bank.isCached(ids.get(1), RATE, 0L));
        assertTrue(bank.cacheEvictions() >= 1);
        assertTrue(bank.cacheBytes() <= bank.maxCacheBytes());
    }

    private void cacheHonorsByteBudgetAndSkipsLargeLoopAdmission() {
        SoundRegistry registry = new SoundRegistry();
        ResourceLocation shortId = ResourceLocation.of("test", "short");
        registry.override(shortId, context -> tone(20_000)); // ~80 KiB 单声道
        SoundBank bank = new SoundBank(registry).setCacheLimits(64, 400L * 1024L);
        for (int index = 0; index < 12; index++) {
            bank.resolve(ResourceLocation.of("test", "missing_" + index), RATE, 0L);
        }
        assertTrue(bank.cacheBytes() <= bank.maxCacheBytes());
        assertTrue(bank.cacheEvictions() >= 1);

        // 超过 60% 缓存预算的单个条目会临时解析并返回，不常驻缓存。
        ResourceLocation longId = ResourceLocation.of("test", "long");
        registry.override(longId, context -> tone(120_000)); // ~480 KiB > 400 KiB 的 60%
        PcmBuffer resolved = bank.resolve(longId, RATE, 0L);
        assertEquals(120_000, resolved.length());
        assertFalse(bank.isCached(longId, RATE, 0L));
    }

    private void boundedPrewarmStopsAtBudgetAndNeverPrewarmsLongLoops() throws InterruptedException {
        AudioSink sink = new AudioSink() {
            @Override
            public int channels() {
                return 2;
            }

            @Override
            public void write(short[] interleavedStereo, int frames) {
                try {
                    Thread.sleep(1L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }

            @Override
            public void close() {
            }
        };
        SoundBank bank = new SoundBank();
        // 模拟预热开始前已驻留在缓存中的活动环境循环。
        bank.resolve(SoundIds.AMBIENT_WIND, RATE, 0L);
        long residentBefore = bank.cacheBytes();
        AudioEngine engine = new AudioEngine(bank, AudioSettings.DEFAULT, sink, RATE, 512)
                .setLowMemoryProfile(true)
                .setThreadPriority(Thread.NORM_PRIORITY)
                .setPrewarmLimits(0L, 8, 1024L * 1024L)
                .setLogger(line -> {
                });
        engine.start();
        assertTrue(engine.awaitOutputReady(WAIT_TIMEOUT_MILLIS),
                "audio thread did not become ready: " + state(engine));
        assertTrue(engine.awaitFirstBlock(WAIT_TIMEOUT_MILLIS),
                "audio thread did not start: " + state(engine));
        engine.awaitPrewarmedAtLeast(8, WAIT_TIMEOUT_MILLIS);
        // 给任何过于急切的工人一点时间，让其超过预算（如果损坏）。
        Thread.sleep(60L);
        long prewarmed = engine.prewarmedCount();
        assertTrue(prewarmed >= 1, "expected some hot cues to be prewarmed even with resident loops");
        assertTrue(prewarmed <= 8, "prewarm exceeded entry budget: " + prewarmed);
        assertTrue(engine.bank().cacheSize() <= 9, "cache exceeded prewarm entry budget plus resident loop");
        assertTrue(engine.bank().cacheSize() <= SoundBank.LOW_MEMORY_MAX_CACHE_ENTRIES,
                "cache exceeded low-memory entry limit");
        assertTrue(engine.bank().cacheBytes() <= SoundBank.LOW_MEMORY_MAX_CACHE_BYTES,
                "cache exceeded low-memory byte budget");
        assertTrue(engine.bank().cacheBytes() <= residentBefore + 1024L * 1024L + 200_000L,
                "prewarm additions exceeded its own byte budget");
        assertFalse(engine.bank().isCached(SoundIds.MUSIC_OVERWORLD_DAY, RATE, 0L),
                "long music loops must not be prewarmed");
        assertFalse(engine.bank().isCached(SoundIds.AMBIENT_CAVE, RATE, 0L),
                "long ambient loops must not be prewarmed");
        assertTrue(engine.closeAndAwait(WAIT_TIMEOUT_MILLIS));
    }

    private static String state(AudioEngine engine) {
        return "running=" + engine.isRunning() + " failed=" + engine.isFailed()
                + " reason='" + engine.failureReason() + "'";
    }

    private void lowMemoryProfileCapsCacheAndVoicesAndRestoresFullProfile() {
        SoundBank bank = new SoundBank();
        AudioEngine engine = new AudioEngine(bank, AudioSettings.DEFAULT.withMaxVoices(64), (AudioSink) null);
        engine.setLowMemoryProfile(true);
        assertTrue(engine.lowMemoryProfile());
        assertEquals(SoundBank.LOW_MEMORY_MAX_CACHE_ENTRIES, bank.maxCacheEntries());
        assertEquals(SoundBank.LOW_MEMORY_MAX_CACHE_BYTES, bank.maxCacheBytes());
        assertEquals(AudioEngine.LOW_MEMORY_MAX_VOICES, engine.settings().maxVoices());
        assertEquals(24, engine.prewarmMaxEntries());
        assertEquals(1536L * 1024L, engine.prewarmMaxBytes());

        // 实时设置更新仍然限制在配置文件上限。
        engine.applySettings(AudioSettings.DEFAULT.withMaxVoices(64));
        assertEquals(AudioEngine.LOW_MEMORY_MAX_VOICES, engine.settings().maxVoices());

        engine.setLowMemoryProfile(false);
        assertFalse(engine.lowMemoryProfile());
        assertEquals(SoundBank.DEFAULT_MAX_CACHE_ENTRIES, bank.maxCacheEntries());
        assertEquals(SoundBank.DEFAULT_MAX_CACHE_BYTES, bank.maxCacheBytes());
        assertEquals(64, engine.settings().maxVoices());
        engine.close();
    }
}
