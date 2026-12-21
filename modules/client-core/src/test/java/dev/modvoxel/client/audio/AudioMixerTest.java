package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.AudioSettings;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.api.sound.PositionalSound;
import dev.modvoxel.api.sound.SoundAttenuation;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.api.sound.SoundHandle;
import dev.modvoxel.api.sound.SoundListener;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AudioMixerTest {

    private static final AudioSettings UNITY = new AudioSettings(1.0f, 1.0f, 1.0f, 1.0f, false, 40, "");
    private static final ResourceLocation TEST_SOUND = ResourceLocation.of("test", "tone");

    private static PcmBuffer constantBuffer(int sampleRate, float value, int frames) {
        float[] samples = new float[frames];
        java.util.Arrays.fill(samples, value);
        return new PcmBuffer(sampleRate, samples);
    }

    private static PcmBuffer rampBuffer(int sampleRate) {
        return new PcmBuffer(sampleRate, new float[] {0.1f, 0.2f, 0.3f, 0.4f});
    }

    private static PositionalSound global(ResourceLocation sound, float volume, float pitch, boolean looping) {
        return PositionalSound.builder(sound).category(SoundCategory.BLOCK).volume(volume).pitch(pitch)
                .looping(looping).maxConcurrent(64).build();
    }

    @Test
    void mixesVolumesMuteAndPitchDeterministically() {
        mixesNonPositionalToneWithCategoryAndMasterVolumes();
        mutedMixerSkipsVoiceWorkButKeepsVoicesForResume();
        resamplesPitchAndLoopsDeterministically();
    }

    @Test
    void positionsPansAndFollowsEntitiesAndLifetimes() {
        positionalAttenuationRangeAndStereoPanning();
        nonPositionalPanUsesExplicitPanControl();
        entityAttachedVoicesFollowResolverAndStopWhenEntityDisappears();
        nonLoopingVoiceFinishesAndNonPositionalIgnoresListenerDistance();
    }

    @Test
    void enforcesBudgetLimitsClippingAndTransportControls() {
        overloadTrimsVoiceBudgetAndUnderloadRecoversIt();
        clipsSafelyWhenManyLoudVoicesOverlap();
        enforcesVoiceLimitPriorityAndMaxConcurrent();
        handlesControlVolumePitchPositionPauseStopAndCategoryStops();
        pauseStopsRenderingWithoutLosingVoices();
    }

    private void mixesNonPositionalToneWithCategoryAndMasterVolumes() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY);
        mixer.play(global(TEST_SOUND, 0.5f, 1.0f, false), constantBuffer(1000, 0.5f, 100));
        float[] left = new float[8];
        float[] right = new float[8];
        mixer.renderBlock(left, right, 8);
        for (int index = 0; index < 8; index++) {
            assertEquals(0.25f, left[index], 1.0e-5f);
            assertEquals(0.25f, right[index], 1.0e-5f);
        }
        assertEquals(1, mixer.stats().activeVoices());
        assertEquals(8L, mixer.stats().renderedFrames());

        // 类别+主音量缩放输出并静音使其静音。
        mixer.stopAll();
        mixer.renderBlock(left, right, 4);
        AudioSettings half = new AudioSettings(0.5f, 1.0f, 0.5f, 1.0f, false, 40, "");
        mixer.setSettings(half);
        mixer.play(global(TEST_SOUND, 0.5f, 1.0f, false), constantBuffer(1000, 0.5f, 100));
        mixer.renderBlock(left, right, 4);
        assertEquals(half.categoryGain(SoundCategory.BLOCK) * 0.25f, left[0], 1.0e-5f);
        assertTrue(AudioSettings.faderGain(0.5f) < 0.5f);
        assertTrue(AudioSettings.faderGain(0.8f) > AudioSettings.faderGain(0.5f));
        mixer.stopAll();
        mixer.renderBlock(left, right, 4);
        mixer.setSettings(new AudioSettings(1.0f, 1.0f, 1.0f, 1.0f, true, 40, ""));
        mixer.play(global(TEST_SOUND, 1.0f, 1.0f, false), constantBuffer(1000, 0.5f, 100));
        mixer.renderBlock(left, right, 4);
        assertEquals(0.0f, left[0], 1.0e-6f);
        assertEquals(0.0f, right[0], 1.0e-6f);
    }

    private void mutedMixerSkipsVoiceWorkButKeepsVoicesForResume() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY.withMuted(true));
        mixer.play(global(TEST_SOUND, 1.0f, 1.0f, true), constantBuffer(1000, 0.5f, 100));
        float[] left = new float[16];
        float[] right = new float[16];
        mixer.renderBlock(left, right, 16);
        for (int index = 0; index < 16; index++) {
            assertEquals(0.0f, left[index], 1.0e-6f);
            assertEquals(0.0f, right[index], 1.0e-6f);
        }
        assertTrue(mixer.hasActiveVoices());
        mixer.setSettings(UNITY);
        mixer.renderBlock(left, right, 16);
        assertTrue(Math.abs(left[0]) > 0.1f, "voice should resume from its cursor after unmute");
        assertEquals(1, mixer.stats().activeVoices());
    }

    private void resamplesPitchAndLoopsDeterministically() {
        AudioMixer mixer = new AudioMixer(8);
        mixer.setSettings(UNITY);
        PositionalSound loop = PositionalSound.builder(TEST_SOUND).category(SoundCategory.BLOCK)
                .volume(1.0f).pitch(1.0f).looping(true).maxConcurrent(8).build();
        mixer.play(loop, rampBuffer(4));
        float[] left = new float[8];
        float[] right = new float[8];
        mixer.renderBlock(left, right, 8);
        float[] expected = {0.1f, 0.15f, 0.2f, 0.25f, 0.3f, 0.35f, 0.4f, 0.25f};
        for (int index = 0; index < expected.length; index++) {
            assertEquals(expected[index], left[index], 1.0e-5f, "frame " + index);
        }
        // 间距 2 使重采样步骤加倍。
        AudioMixer pitched = new AudioMixer(8);
        pitched.setSettings(UNITY);
        pitched.play(PositionalSound.builder(TEST_SOUND).category(SoundCategory.BLOCK)
                .volume(1.0f).pitch(2.0f).looping(true).maxConcurrent(8).build(), rampBuffer(4));
        pitched.renderBlock(left, right, 4);
        assertEquals(0.1f, left[0], 1.0e-5f);
        assertEquals(0.2f, left[1], 1.0e-5f);
        assertEquals(0.3f, left[2], 1.0e-5f);
        assertEquals(0.4f, left[3], 1.0e-5f);
    }

    private void positionalAttenuationRangeAndStereoPanning() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY);
        mixer.setListener(new SoundListener(Vec3.ZERO, new Vec3(0, 0, -1), new Vec3(0, 1, 0)));

        PositionalSound rightSource = PositionalSound.builder(TEST_SOUND)
                .category(SoundCategory.BLOCK).position(new Vec3(5.0, 0.0, 0.0))
                .volume(1.0f).range(10.0f).attenuation(SoundAttenuation.LINEAR)
                .maxConcurrent(8).build();
        mixer.play(rightSource, constantBuffer(1000, 0.5f, 100));
        float[] left = new float[4];
        float[] right = new float[4];
        mixer.renderBlock(left, right, 4);
        // d=5 时的线性衰减，范围=10 => 0.5；全右平底锅。
        assertEquals(0.0f, left[0], 1.0e-5f);
        assertEquals(0.25f, right[0], 1.0e-5f);

        mixer.stopAll();
        mixer.renderBlock(left, right, 4);
        PositionalSound leftSource = PositionalSound.builder(TEST_SOUND)
                .category(SoundCategory.BLOCK).position(new Vec3(-5.0, 0.0, 0.0))
                .volume(1.0f).range(10.0f).attenuation(SoundAttenuation.NONE)
                .maxConcurrent(8).build();
        mixer.play(leftSource, constantBuffer(1000, 0.5f, 100));
        mixer.renderBlock(left, right, 4);
        assertEquals(0.5f, left[0], 1.0e-5f);
        assertEquals(0.0f, right[0], 1.0e-5f);

        // 范围之外一片寂静。
        mixer.stopAll();
        mixer.renderBlock(left, right, 4);
        PositionalSound far = PositionalSound.builder(TEST_SOUND)
                .category(SoundCategory.BLOCK).position(new Vec3(20.0, 0.0, 0.0))
                .volume(1.0f).range(10.0f).attenuation(SoundAttenuation.LINEAR)
                .maxConcurrent(8).build();
        mixer.play(far, constantBuffer(1000, 0.5f, 100));
        mixer.renderBlock(left, right, 4);
        assertEquals(0.0f, left[0], 1.0e-6f);
        assertEquals(0.0f, right[0], 1.0e-6f);

        // 衰减曲线在端点处一致。
        assertEquals(1.0, SoundAttenuation.LINEAR.factor(0.0, 16.0), 1.0e-9);
        assertEquals(0.0, SoundAttenuation.LINEAR.factor(16.0, 16.0), 1.0e-9);
        assertEquals(1.0, SoundAttenuation.INVERSE.factor(0.0, 16.0), 1.0e-9);
        assertEquals(0.0, SoundAttenuation.INVERSE.factor(16.0, 16.0), 1.0e-9);
        assertTrue(SoundAttenuation.INVERSE.factor(4.0, 16.0) > 0.0);
        assertEquals(1.0, SoundAttenuation.NONE.factor(15.0, 16.0), 1.0e-9);
        assertEquals(0.0, SoundAttenuation.NONE.factor(16.0, 16.0), 1.0e-9);
    }

    private void nonPositionalPanUsesExplicitPanControl() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY);
        PositionalSound panned = PositionalSound.builder(TEST_SOUND).category(SoundCategory.UI)
                .volume(1.0f).pan(-0.5f).maxConcurrent(8).build();
        mixer.play(panned, constantBuffer(1000, 0.5f, 32));
        float[] left = new float[4];
        float[] right = new float[4];
        mixer.renderBlock(left, right, 4);
        // pan=-0.5 => 左全，右衰减至 0.5。
        assertEquals(0.5f, left[0], 1.0e-5f);
        assertEquals(0.25f, right[0], 1.0e-5f);
    }

    private void overloadTrimsVoiceBudgetAndUnderloadRecoversIt() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY.withMaxVoices(40));
        for (int index = 0; index < 40; index++) {
            ResourceLocation id = ResourceLocation.of("test", "budget" + index);
            mixer.play(PositionalSound.builder(id).category(SoundCategory.BLOCK)
                    .volume(0.1f).looping(true).priority(1).maxConcurrent(1).build(),
                    constantBuffer(1000, 0.1f, 16));
        }
        mixer.processCommands();
        assertEquals(40, mixer.stats().activeVoices());
        long budget = 10_000_000L;
        // 持续 >50% 方块利用率会在 3 方块后削减预算（40 -> 32 -> 25）。
        for (int round = 0; round < 2; round++) {
            for (int block = 0; block < 3; block++) {
                mixer.observeLoad(budget * 9 / 10, budget);
            }
        }
        assertTrue(mixer.stats().voiceBudget() < 40, "overload should trim voice budget");
        assertTrue(mixer.stats().activeVoices() <= mixer.stats().voiceBudget(),
                "active voices should be trimmed to the reduced budget");
        int trimmed = mixer.stats().voiceBudget();
        // 持续的低利用率逐渐恢复预算。
        for (int block = 0; block < 60; block++) {
            mixer.observeLoad(budget / 20, budget);
        }
        assertTrue(mixer.stats().voiceBudget() > trimmed, "headroom should restore voice budget");
        assertTrue(mixer.stats().voiceBudget() <= 40);
    }

    private void clipsSafelyWhenManyLoudVoicesOverlap() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY);
        for (int index = 0; index < 6; index++) {
            mixer.play(global(TEST_SOUND, 2.0f, 1.0f, true), constantBuffer(1000, 0.9f, 16));
        }
        float[] left = new float[16];
        float[] right = new float[16];
        mixer.renderBlock(left, right, 16);
        for (int index = 0; index < 16; index++) {
            assertTrue(Float.isFinite(left[index]));
            assertTrue(Float.isFinite(right[index]));
            assertTrue(left[index] >= -1.0f && left[index] <= 1.0f);
            assertTrue(right[index] >= -1.0f && right[index] <= 1.0f);
        }
        assertEquals(1.0f, mixer.stats().lastPeak(), 1.0e-6f);

        short[] pcm = new short[16 * 2];
        mixer.renderBlock(pcm, 16);
        for (short sample : pcm) {
            assertTrue(sample >= Short.MIN_VALUE && sample <= Short.MAX_VALUE);
        }
    }

    private void enforcesVoiceLimitPriorityAndMaxConcurrent() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY.withMaxVoices(32));
        for (int index = 0; index < 32; index++) {
            ResourceLocation id = ResourceLocation.of("test", "voice" + index);
            SoundHandle handle = mixer.play(PositionalSound.builder(id).category(SoundCategory.UI)
                    .volume(0.1f).looping(true).priority(1).maxConcurrent(64).build(),
                    constantBuffer(1000, 0.1f, 16));
            assertTrue(handle.isPlaying());
        }
        mixer.processCommands();
        assertEquals(32, mixer.stats().activeVoices());

        // 当每个槽位都拥有较高优先级声部时，低优先级请求将被丢弃。
        SoundHandle dropped = mixer.play(PositionalSound.builder(ResourceLocation.of("test", "low"))
                .category(SoundCategory.UI).volume(0.1f).looping(true).priority(0).maxConcurrent(64).build(),
                constantBuffer(1000, 0.1f, 16));
        mixer.processCommands();
        assertTrue(dropped.isStopped());
        assertEquals(1, mixer.stats().droppedVoices());

        // 较高的优先级会窃取最老/最低的受害者。
        SoundHandle urgent = mixer.play(PositionalSound.builder(ResourceLocation.of("test", "urgent"))
                .category(SoundCategory.UI).volume(0.1f).looping(true).priority(9).maxConcurrent(64).build(),
                constantBuffer(1000, 0.1f, 16));
        mixer.processCommands();
        assertTrue(urgent.isPlaying());
        assertEquals(1, mixer.stats().stolenVoices());
        assertEquals(32, mixer.stats().activeVoices());

        // 每个声音 maxConcurrent 替换相同声音的最旧实例。
        AudioMixer concurrent = new AudioMixer(1000);
        concurrent.setSettings(UNITY);
        ResourceLocation repeated = ResourceLocation.of("test", "repeated");
        SoundHandle first = concurrent.play(PositionalSound.builder(repeated).category(SoundCategory.BLOCK)
                .looping(true).maxConcurrent(2).build(), constantBuffer(1000, 0.1f, 16));
        SoundHandle second = concurrent.play(PositionalSound.builder(repeated).category(SoundCategory.BLOCK)
                .looping(true).maxConcurrent(2).build(), constantBuffer(1000, 0.1f, 16));
        concurrent.processCommands();
        SoundHandle third = concurrent.play(PositionalSound.builder(repeated).category(SoundCategory.BLOCK)
                .looping(true).maxConcurrent(2).build(), constantBuffer(1000, 0.1f, 16));
        concurrent.processCommands();
        assertTrue(first.isStopped());
        assertTrue(second.isPlaying());
        assertTrue(third.isPlaying());
        assertEquals(2, concurrent.stats().activeVoices());
    }

    private void handlesControlVolumePitchPositionPauseStopAndCategoryStops() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY);
        mixer.setListener(SoundListener.DEFAULT);
        SoundHandle handle = mixer.play(PositionalSound.builder(TEST_SOUND)
                .category(SoundCategory.UI).position(Vec3.ZERO).volume(0.5f).looping(true)
                .attenuation(SoundAttenuation.NONE)
                .maxConcurrent(4).build(), constantBuffer(1000, 0.5f, 64));
        float[] left = new float[4];
        float[] right = new float[4];
        mixer.renderBlock(left, right, 4);
        assertEquals(0.25f, left[0], 1.0e-5f);

        handle.setVolume(1.0f);
        handle.setPitch(1.0f);
        handle.setPosition(new Vec3(2.0, 0.0, 0.0));
        mixer.renderBlock(left, right, 4);
        assertTrue(right[0] > 0.0f);
        assertEquals(0.5f, Math.max(left[0], right[0]), 1.0e-5f);

        handle.pause();
        mixer.renderBlock(left, right, 4);
        assertEquals(0.0f, left[0], 1.0e-6f);
        assertEquals(1, mixer.stats().activeVoices());
        handle.resume();
        mixer.renderBlock(left, right, 4);
        assertTrue(left[0] != 0.0f || right[0] != 0.0f);

        SoundHandle other = mixer.play(PositionalSound.builder(ResourceLocation.of("test", "block"))
                .category(SoundCategory.BLOCK).volume(0.5f).looping(true).maxConcurrent(4).build(),
                constantBuffer(1000, 0.5f, 64));
        mixer.renderBlock(left, right, 4);
        assertEquals(2, mixer.stats().activeVoices());
        mixer.stopCategory(SoundCategory.UI);
        mixer.renderBlock(left, right, 4);
        assertEquals(1, mixer.stats().activeVoices());
        assertTrue(handle.isStopped());
        assertTrue(other.isPlaying());

        handle.stop();
        mixer.stopAll();
        mixer.renderBlock(left, right, 4);
        assertEquals(0, mixer.stats().activeVoices());
        assertTrue(other.isStopped());
    }

    private void pauseStopsRenderingWithoutLosingVoices() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY);
        mixer.play(global(TEST_SOUND, 1.0f, 1.0f, true), constantBuffer(1000, 0.5f, 64));
        float[] left = new float[4];
        float[] right = new float[4];
        mixer.renderBlock(left, right, 4);
        assertEquals(0.5f, left[0], 1.0e-5f);
        mixer.setPaused(true);
        mixer.renderBlock(left, right, 4);
        assertEquals(0.0f, left[0], 1.0e-6f);
        assertEquals(1, mixer.stats().activeVoices());
        assertTrue(mixer.stats().paused());
        mixer.setPaused(false);
        mixer.renderBlock(left, right, 4);
        assertEquals(0.5f, left[0], 1.0e-5f);
    }

    private void entityAttachedVoicesFollowResolverAndStopWhenEntityDisappears() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY);
        mixer.setListener(new SoundListener(Vec3.ZERO, new Vec3(0, 0, -1), new Vec3(0, 1, 0)));
        mixer.setEntityResolver(id -> id == 7 ? new Vec3(4.0, 0.0, 0.0) : null);
        PositionalSound attached = PositionalSound.builder(TEST_SOUND)
                .category(SoundCategory.ENTITY).entityId(7).volume(1.0f).range(16.0f)
                .looping(true).maxConcurrent(4).build();
        SoundHandle handle = mixer.play(attached, constantBuffer(1000, 0.5f, 64));
        float[] left = new float[4];
        float[] right = new float[4];
        mixer.renderBlock(left, right, 4);
        assertEquals(1, mixer.stats().activeVoices());
        assertTrue(right[0] > left[0], "entity on the right should pan right");
        mixer.setEntityResolver(id -> null);
        mixer.renderBlock(left, right, 4);
        assertEquals(0, mixer.stats().activeVoices());
        assertTrue(handle.isStopped());
    }

    private void nonLoopingVoiceFinishesAndNonPositionalIgnoresListenerDistance() {
        AudioMixer mixer = new AudioMixer(1000);
        mixer.setSettings(UNITY);
        mixer.setListener(new SoundListener(new Vec3(500.0, 0.0, 0.0), new Vec3(0, 0, -1), new Vec3(0, 1, 0)));
        SoundHandle handle = mixer.play(global(TEST_SOUND, 1.0f, 1.0f, false), constantBuffer(1000, 0.25f, 10));
        float[] left = new float[8];
        float[] right = new float[8];
        mixer.renderBlock(left, right, 4);
        assertEquals(0.25f, left[0], 1.0e-5f);
        mixer.renderBlock(left, right, 8);
        assertTrue(handle.isStopped());
        assertEquals(0, mixer.stats().activeVoices());
    }
}
