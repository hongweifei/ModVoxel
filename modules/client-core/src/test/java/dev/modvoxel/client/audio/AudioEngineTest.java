package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.AudioSettings;
import dev.modvoxel.api.sound.PositionalSound;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.api.sound.SoundRegistry;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AudioEngineTest {

    @Test
    void outputThreadWritesPacesAndSurfacesFailures() throws InterruptedException {
        backgroundThreadWritesBlocksToSinkAndStopsOnClose();
        idleEnginePacesSilenceInsteadOfSpinningCpu();
        failingSinkFastFailsWithoutThrowingOnMixThread();
    }

    @Test
    void headlessEngineSupportsTransportAmbientAndSinkRouting() {
        headlessEngineDoesNotStartThreadAndSupportsPauseAndStop();
        ambientControllerSwitchesBedsAndMusicDeterministically();
        gameplaySinkRoutesMaterialAndPlayerEventsThroughRegistry();
    }

    private void backgroundThreadWritesBlocksToSinkAndStopsOnClose() throws InterruptedException {
        CountDownLatch written = new CountDownLatch(2);
        AtomicInteger frames = new AtomicInteger();
        AudioSink sink = new AudioSink() {
            @Override
            public int channels() {
                return 2;
            }

            @Override
            public void write(short[] interleavedStereo, int blockFrames) {
                assertEquals(blockFrames * 2, interleavedStereo.length);
                frames.addAndGet(blockFrames);
                written.countDown();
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
        AudioEngine engine = new AudioEngine(new SoundBank(), AudioSettings.DEFAULT, sink, 22_050, 128);
        engine.start();
        assertTrue(engine.isRunning());
        assertTrue(written.await(10, TimeUnit.SECONDS), "audio thread did not write blocks");
        engine.playAt(SoundIds.UI_CLICK, SoundCategory.UI, Vec3.ZERO, 1.0f, 1.0f);
        engine.close();
        assertFalse(engine.isRunning());
        assertTrue(frames.get() >= 256);
    }

    private void headlessEngineDoesNotStartThreadAndSupportsPauseAndStop() {
        AudioEngine engine = AudioEngine.headless(new SoundBank(), AudioSettings.DEFAULT);
        engine.start();
        assertFalse(engine.hasOutput());
        assertFalse(engine.isRunning());
        engine.play(PositionalSound.ui(SoundIds.UI_CLICK));
        engine.pause();
        assertTrue(engine.isPaused());
        engine.resume();
        assertFalse(engine.isPaused());
        engine.stopAll();
        engine.close();
        assertFalse(engine.isRunning());
        long generatedAfterClose = engine.bank().generatedCount();
        engine.playSpatial(SoundIds.UI_CONFIRM, SoundCategory.UI, 0.0, 0.0, 0.0,
                1.0f, 1.0f, 16.0f, 0, 1, 0L);
        assertEquals(generatedAfterClose, engine.bank().generatedCount(),
                "closed engine raw play must not synthesize on the game thread");
    }

    private void idleEnginePacesSilenceInsteadOfSpinningCpu() throws InterruptedException {
        AtomicInteger writes = new AtomicInteger();
        CountDownLatch first = new CountDownLatch(1);
        AudioSink sink = new AudioSink() {
            @Override
            public int channels() {
                return 2;
            }

            @Override
            public void write(short[] interleavedStereo, int frames) {
                writes.incrementAndGet();
                first.countDown();
            }

            @Override
            public void close() {
            }
        };
        AudioEngine engine = new AudioEngine(new SoundBank(), AudioSettings.DEFAULT, sink, 48_000, 512)
                .setPrewarmEnabled(false);
        engine.start();
        assertTrue(first.await(10, TimeUnit.SECONDS), "audio thread did not start");
        // 在加载的共享跑步者上，第一个配速方块可以通过调度来延迟。等待
        // 循环在采样之前建立稳定的节奏，然后断言它既不忙旋转
        // 在对暖间隔进行采样时也不会停止。
        long warmupDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (writes.get() < 5 && System.nanoTime() < warmupDeadline) {
            Thread.sleep(2L);
        }
        assertTrue(writes.get() >= 5, "idle audio loop did not keep writing blocks: " + writes.get());
        int beforeWindow = writes.get();
        long windowStart = System.nanoTime();
        Thread.sleep(500L);
        long windowNanos = Math.max(1L, System.nanoTime() - windowStart);
        int idleWrites = writes.get() - beforeWindow;
        long nextDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        int nextTarget = writes.get() + 1;
        while (writes.get() < nextTarget && System.nanoTime() < nextDeadline) {
            Thread.sleep(2L);
        }
        assertTrue(writes.get() >= nextTarget, "idle audio loop stopped writing blocks");
        assertTrue(engine.closeAndAwait(5000L), "audio thread did not stop promptly");
        // 512 帧 @ 48 kHz 在 500 毫秒内每方块 => ~47 方块约为 10.67 毫秒。一个旋转的循环
        // 会写数千个；按实际睡眠窗口缩放最大值，以便睡过头
        // CI 调度程序不能超出上限，同时仍然捕获忙等待。
        double expectedBlocks = windowNanos / 1_000_000_000.0 / (512.0 / 48_000.0);
        int maxAllowed = (int) Math.ceil(expectedBlocks * 3.0) + 5;
        assertTrue(idleWrites >= 1 && idleWrites <= maxAllowed,
                "idle audio loop should be paced, wrote " + idleWrites + " blocks in "
                        + (windowNanos / 1_000_000.0) + " ms (max " + maxAllowed + ")");
    }

    private void failingSinkFastFailsWithoutThrowingOnMixThread() throws InterruptedException {
        CountDownLatch failedLatch = new CountDownLatch(1);
        AudioSink sink = new AudioSink() {
            @Override
            public int channels() {
                return 2;
            }

            @Override
            public void write(short[] interleavedStereo, int frames) {
                failedLatch.countDown();
                throw new AudioException("device disconnected");
            }

            @Override
            public void close() {
            }
        };
        AudioEngine engine = new AudioEngine(new SoundBank(), AudioSettings.DEFAULT, sink, 22_050, 64);
        engine.start();
        assertTrue(failedLatch.await(10, TimeUnit.SECONDS));
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (engine.isRunning() && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        assertFalse(engine.isRunning());
        assertTrue(engine.isFailed());
        assertTrue(engine.failureReason().contains("disconnected"));
        engine.close();
    }

    private void ambientControllerSwitchesBedsAndMusicDeterministically() {
        AudioEngine engine = AudioEngine.headless(new SoundBank(), AudioSettings.DEFAULT);
        AmbientController ambient = new AmbientController(engine);
        ambient.update(0.016f, false, false, 0.8f, false);
        assertEquals(SoundIds.AMBIENT_WIND, ambient.ambientId());
        assertEquals(SoundIds.MUSIC_OVERWORLD_DAY, ambient.musicId());
        engine.mixer().processCommands();
        assertEquals(2, engine.mixer().stats().activeVoices());

        ambient.update(0.016f, true, false, 0.8f, false);
        assertEquals(SoundIds.AMBIENT_WATER, ambient.ambientId());
        ambient.update(0.016f, false, true, 0.8f, false);
        assertEquals(SoundIds.AMBIENT_LAVA, ambient.ambientId());

        // 暂停的更新使活动循环保持不变。
        ambient.update(0.016f, true, false, 0.8f, true);
        assertEquals(SoundIds.AMBIENT_LAVA, ambient.ambientId());

        ambient.update(0.016f, false, false, 0.1f, false);
        assertEquals(SoundIds.AMBIENT_WIND, ambient.ambientId());
        assertEquals(SoundIds.MUSIC_OVERWORLD_NIGHT, ambient.musicId());
        engine.mixer().processCommands();
        assertEquals(2, engine.mixer().stats().activeVoices());
        ambient.stopAll();
        engine.mixer().processCommands();
        assertEquals(0, engine.mixer().stats().activeVoices());
        engine.close();
    }

    private void gameplaySinkRoutesMaterialAndPlayerEventsThroughRegistry() {
        SoundRegistry registry = new SoundRegistry();
        java.util.List<ResourceLocation> requested = new java.util.ArrayList<>();
        for (ResourceLocation id : java.util.List.of(
                ResourceLocation.of("modvoxel", "block/stone/break"),
                ResourceLocation.of("modvoxel", "block/sand/place"),
                ResourceLocation.of("modvoxel", "player/pickup"),
                ResourceLocation.of("modvoxel", "player/hurt"),
                ResourceLocation.of("modvoxel", "combat/explosion"),
                ResourceLocation.of("modvoxel", "player/splash"))) {
            registry.override(id, context -> {
                requested.add(context.id());
                return dev.modvoxel.api.sound.PcmBuffer.of(new float[] {0.1f, 0.1f});
            });
        }
        AudioEngine engine = AudioEngine.headless(new SoundBank(registry), AudioSettings.DEFAULT);
        dev.modvoxel.client.TestWorld world = dev.modvoxel.client.TestWorld.create();
        GameplaySoundSink sink = new GameplaySoundSink(engine, world.newWorld());
        sink.blockBreak(Vec3.ZERO, world.stone.defaultState());
        sink.blockPlace(Vec3.ZERO, world.dirt.defaultState());
        sink.itemPickup(Vec3.ZERO);
        sink.hurt(Vec3.ZERO, 4.0);
        sink.explosion(Vec3.ZERO, 2.0f);
        dev.modvoxel.engine.world.World runtimeWorld = world.newWorld();
        dev.modvoxel.api.content.Fluid water = runtimeWorld.registries()
                .registry(dev.modvoxel.api.registry.Registries.FLUID)
                .values().stream().filter(fluid -> fluid.block().path().contains("water")).findFirst().orElseThrow();
        sink.fluidEnter(Vec3.ZERO, new dev.modvoxel.engine.fluid.FluidState(
                water, world.water.defaultState(), 8, false, 0.875));
        engine.mixer().processCommands();
        assertTrue(requested.contains(ResourceLocation.of("modvoxel", "block/stone/break")));
        assertTrue(requested.contains(ResourceLocation.of("modvoxel", "block/sand/place")));
        assertTrue(requested.contains(ResourceLocation.of("modvoxel", "player/pickup")));
        assertTrue(requested.contains(ResourceLocation.of("modvoxel", "player/hurt")));
        assertTrue(requested.contains(ResourceLocation.of("modvoxel", "combat/explosion")));
        assertTrue(requested.contains(ResourceLocation.of("modvoxel", "player/splash")));
        assertEquals(6, engine.mixer().stats().activeVoices());
        engine.close();
    }
}
