package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.AudioSettings;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.api.sound.PositionalSound;
import dev.modvoxel.api.sound.SoundAttenuation;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.api.sound.SoundListener;
import dev.modvoxel.client.audio.synth.MaterialKind;
import dev.modvoxel.client.audio.synth.ProceduralSoundLibrary;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 无头桌面 {@code --audio-test}
 * 和测试使用的合成/混合器/性能验证。独立检查确定性、可听性、RMS/峰值目标、无点击边缘、立体声宽度、材质清晰度、映射覆盖范围、衰减、削波、对数推子、声部限制、实体附件、异步排队成本和混音器实时余量，无需接触任何音频设备。
 */
public final class AudioSelfTest {

    public record Result(boolean passed, List<String> lines) {
        public String summary() {
            return String.join(System.lineSeparator(), lines);
        }
    }

    private AudioSelfTest() {
    }

    public static Result run() {
        List<String> lines = new ArrayList<>();
        boolean passed = true;
        int rate = 22_050;
        List<ResourceLocation> ids = ProceduralSoundLibrary.builtinIds();
        Set<String> signatures = new HashSet<>();
        int distinct = 0;
        boolean audible = true;
        boolean deterministic = true;
        int index = 0;
        long synthStart = System.nanoTime();
        for (ResourceLocation id : ids) {
            PcmBuffer buffer = ProceduralSoundLibrary.generateOrGeneric(id, rate, 0L);
            float peak = buffer.peakAbs();
            float rms = buffer.rms();
            if (buffer.length() == 0 || peak < 0.05f || rms < 0.004f || peak > 1.0f || !Float.isFinite(rms)) {
                audible = false;
            }
            signatures.add(buffer.length() + ":" + buffer.channels() + ":"
                    + Float.floatToIntBits(peak) + ":" + Float.floatToIntBits(rms));
            if ((index++ % 4) == 0) {
                PcmBuffer again = ProceduralSoundLibrary.generateOrGeneric(id, rate, 0L);
                if (!buffer.contentEquals(again)) {
                    deterministic = false;
                }
            }
        }
        long synthNanos = System.nanoTime() - synthStart;
        distinct = signatures.size();
        boolean allDistinct = distinct >= ids.size() * 4 / 5;
        lines.add("AUDIO-TEST synthesis sounds=" + ids.size()
                + " deterministic=" + deterministic
                + " audible=" + audible
                + " distinctSignatures=" + distinct
                + " coldSynthMs=" + String.format(Locale.ROOT, "%.1f", synthNanos / 1_000_000.0));
        passed &= deterministic && audible && allDistinct;

        // 对代表性声音的 44.1 kHz 和 48 kHz 进行质量分析。
        boolean quality = true;
        for (int sampleRate : new int[] {44_100, 48_000}) {
            double worstPeak = 0.0;
            double minRms = 1.0;
            boolean clickFree = true;
            boolean stereo = true;
            for (ResourceLocation id : List.of(
                    MaterialKind.STONE.soundId("break"),
                    MaterialKind.WOOD.soundId("place"),
                    MaterialKind.GLASS.soundId("break"),
                    MaterialKind.METAL.soundId("hit"),
                    MaterialKind.GRASS.soundId("step"),
                    SoundIds.PLAYER_PICKUP,
                    SoundIds.COMBAT_EXPLOSION,
                    SoundIds.UI_CLICK,
                    SoundIds.AMBIENT_WIND,
                    SoundIds.MUSIC_OVERWORLD_DAY)) {
                PcmBuffer buffer = ProceduralSoundLibrary.generateOrGeneric(id, sampleRate, 0L);
                float peak = buffer.peakAbs();
                float rms = buffer.rms();
                worstPeak = Math.max(worstPeak, peak);
                minRms = Math.min(minRms, rms);
                if (peak > 0.94f || rms < 0.005f) {
                    quality = false;
                }
                if (Math.abs(buffer.sample(0)) > 0.01f
                        || Math.abs(buffer.sample(buffer.length() - 1)) > 0.01f
                        || Math.abs(buffer.rightSample(0)) > 0.01f
                        || Math.abs(buffer.rightSample(buffer.length() - 1)) > 0.01f) {
                    clickFree = false;
                }
                if (id.equals(SoundIds.AMBIENT_WIND) || id.equals(SoundIds.MUSIC_OVERWORLD_DAY)
                        || id.equals(SoundIds.COMBAT_EXPLOSION)) {
                    if (!buffer.isStereo() || AudioMetrics.stereoCorrelation(buffer) > 0.999) {
                        stereo = false;
                    }
                }
            }
            lines.add("AUDIO-TEST quality rate=" + sampleRate
                    + " peak=" + String.format(Locale.ROOT, "%.3f", worstPeak)
                    + " minRms=" + String.format(Locale.ROOT, "%.4f", minRms)
                    + " clickFree=" + clickFree
                    + " stereoWidth=" + stereo);
            passed &= clickFree && stereo;
        }
        passed &= quality;

        // 内置 ID 的映射覆盖范围。
        boolean mappedAll = true;
        for (ResourceLocation id : ids) {
            SoundMapping mapping = SoundMapper.map(id);
            if (mapping == null || mapping.sound() == null || mapping.category() == null) {
                mappedAll = false;
            }
        }
        lines.add("AUDIO-TEST mapping builtinMapped=" + mappedAll);
        passed &= mappedAll;

        // 混合器的正确性。
        AudioSettings unity = new AudioSettings(1.0f, 1.0f, 1.0f, 1.0f, false, 40, "");
        AudioMixer mixer = new AudioMixer(48_000);
        mixer.setSettings(unity);
        mixer.setListener(SoundListener.at(Vec3.ZERO));
        float[] left = new float[512];
        float[] right = new float[512];
        PcmBuffer tone = ProceduralSoundLibrary.generateOrGeneric(SoundIds.UI_CLICK, 48_000, 0L);
        mixer.play(PositionalSound.builder(SoundIds.UI_CLICK).category(SoundCategory.BLOCK)
                .position(new Vec3(1.0, 0.0, 0.0)).volume(1.0f).pitch(1.0f).range(16.0f)
                .attenuation(SoundAttenuation.LINEAR).build(), tone);
        mixer.renderBlock(left, right, 512);
        float nearPeak = mixer.stats().lastPeak();
        boolean heard = nearPeak > 0.01f;
        mixer.stopAll();
        mixer.renderBlock(left, right, 64);
        mixer.play(PositionalSound.builder(SoundIds.UI_CLICK).category(SoundCategory.BLOCK)
                .position(new Vec3(100.0, 0.0, 0.0)).volume(1.0f).pitch(1.0f).range(16.0f)
                .attenuation(SoundAttenuation.LINEAR).build(), tone);
        mixer.renderBlock(left, right, 64);
        boolean silentFar = mixer.stats().lastPeak() < 1.0e-5f;
        // 削波安全，增益极高。
        mixer.stopAll();
        mixer.renderBlock(left, right, 32);
        PcmBuffer loud = makeSine(48_000, 440.0, 0.9f, 2048);
        for (int i = 0; i < 4; i++) {
            mixer.play(PositionalSound.builder(SoundIds.UI_CLICK).category(SoundCategory.MASTER)
                    .volume(4.0f).looping(true).maxConcurrent(8).build(), loud);
        }
        mixer.renderBlock(left, right, 512);
        boolean clamped = mixer.stats().lastPeak() <= 1.0f + 1.0e-6f;
        boolean finite = true;
        for (int i = 0; i < 512; i++) {
            if (!Float.isFinite(left[i]) || !Float.isFinite(right[i])) {
                finite = false;
                break;
            }
        }
        boolean logFader = AudioSettings.faderGain(0.5f) < 0.5f && AudioSettings.faderGain(1.0f) == 1.0f
                && AudioSettings.faderGain(0.0f) == 0.0f
                && new AudioSettings(0.5f, 1.0f, 1.0f, 1.0f, false, 40, "")
                        .categoryGain(SoundCategory.BLOCK) < 0.5f;
        lines.add("AUDIO-TEST mixer audible=" + heard
                + " outOfRangeSilent=" + silentFar
                + " clipped=" + clamped
                + " finite=" + finite
                + " logFader=" + logFader
                + " peak=" + String.format(Locale.ROOT, "%.3f", nearPeak));
        passed &= heard && silentFar && clamped && finite && logFader;

        // 声部限制/优先级。
        AudioMixer limited = new AudioMixer(48_000);
        limited.setSettings(AudioSettings.DEFAULT.withMaxVoices(32));
        for (int i = 0; i < 48; i++) {
            limited.play(PositionalSound.builder(SoundIds.UI_CLICK).category(SoundCategory.UI)
                    .volume(0.1f).looping(true).priority(i % 4).maxConcurrent(64).build(), loud);
        }
        limited.renderBlock(new float[64], new float[64], 64);
        AudioMixer.MixStats limitedStats = limited.stats();
        boolean voiceCap = limitedStats.activeVoices() <= 32;
        lines.add("AUDIO-TEST voices active=" + limitedStats.activeVoices()
                + " cap=" + limitedStats.maxVoices()
                + " budget=" + limitedStats.voiceBudget()
                + " stolen=" + limitedStats.stolenVoices());
        passed &= voiceCap;

        // 实体附件。
        AudioMixer attachedMixer = new AudioMixer(48_000);
        attachedMixer.setEntityResolver(id -> id == 7 ? new Vec3(0.5, 0.0, 0.0) : null);
        attachedMixer.play(PositionalSound.builder(SoundIds.UI_CLICK)
                .category(SoundCategory.ENTITY).entityId(7).volume(1.0f).looping(true).build(), loud);
        attachedMixer.renderBlock(left, right, 64);
        boolean entityActive = attachedMixer.stats().activeVoices() == 1;
        attachedMixer.setEntityResolver(id -> null);
        attachedMixer.renderBlock(left, right, 64);
        boolean entityStopped = attachedMixer.stats().activeVoices() == 0;
        lines.add("AUDIO-TEST entity attachedActive=" + entityActive + " stopsWhenGone=" + entityStopped);
        passed &= entityActive && entityStopped;

        // 模组覆盖。
        dev.modvoxel.api.sound.SoundRegistry registry = new dev.modvoxel.api.sound.SoundRegistry();
        PcmBuffer custom = new PcmBuffer(48_000, new float[] {0.25f, -0.25f, 0.25f, -0.25f});
        registry.overrideAsset(SoundIds.UI_CLICK, custom);
        SoundBank bank = new SoundBank(registry);
        boolean overridden = bank.resolve(SoundIds.UI_CLICK, 48_000, 0L) == custom;
        boolean builtinAvailable = bank.resolve(SoundIds.PLAYER_PICKUP, 48_000, 0L).length() > 0;
        lines.add("AUDIO-TEST modOverride=" + overridden + " builtinFallback=" + builtinAvailable);
        passed &= overridden && builtinAvailable;

        // 性能测量：混合器实时因子、监听器更新、异步排队成本。
        AudioMixer perfMixer = new AudioMixer(48_000);
        perfMixer.setSettings(unity.withMaxVoices(40));
        PcmBuffer loopBuffer = makeSine(48_000, 220.0, 0.3f, 48_000);
        for (int i = 0; i < 40; i++) {
            perfMixer.play(PositionalSound.builder(SoundIds.UI_CLICK).category(SoundCategory.BLOCK)
                    .position(new Vec3(i - 20, 0, 0)).volume(0.15f).looping(true).maxConcurrent(64).build(),
                    loopBuffer);
        }
        perfMixer.processCommands();
        float[] mixL = new float[512];
        float[] mixR = new float[512];
        for (int i = 0; i < 20; i++) {
            perfMixer.renderBlock(mixL, mixR, 512);
        }
        int blocks = 200;
        long mixStart = System.nanoTime();
        for (int i = 0; i < blocks; i++) {
            perfMixer.renderBlock(mixL, mixR, 512);
        }
        long mixNanos = System.nanoTime() - mixStart;
        double avgBlockUs = mixNanos / 1000.0 / blocks;
        double blockBudgetUs = 512.0 / 48_000.0 * 1_000_000.0;
        double rtf = avgBlockUs / blockBudgetUs;

        long listenerStart = System.nanoTime();
        for (int i = 0; i < 100_000; i++) {
            perfMixer.setListenerPrimitives(1.0, 2.0, 3.0, 1.0, 0.0, 0.0);
        }
        double listenerNs = (System.nanoTime() - listenerStart) / 100_000.0;

        CountDownLatch wrote = new CountDownLatch(1);
        AudioSink sink = new AudioSink() {
            @Override
            public int channels() {
                return 2;
            }

            @Override
            public void write(short[] interleavedStereo, int frames) {
                wrote.countDown();
                try {
                    Thread.sleep(2L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }

            @Override
            public void close() {
            }
        };
        AudioEngine asyncEngine = new AudioEngine(new SoundBank(), AudioSettings.DEFAULT, sink, 48_000, 512)
                .setPrewarmEnabled(false);
        asyncEngine.start();
        try {
            wrote.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        PositionalSound click = PositionalSound.ui(SoundIds.UI_CLICK);
        for (int i = 0; i < 200; i++) {
            asyncEngine.play(click);
        }
        int enqueues = 2000;
        long enqueueStart = System.nanoTime();
        for (int i = 0; i < enqueues; i++) {
            asyncEngine.play(click);
        }
        double enqueueAvgUs = (System.nanoTime() - enqueueStart) / 1000.0 / enqueues;
        double enqueueMaxUs = asyncEngine.maxEnqueueNanos() / 1000.0;
        asyncEngine.closeAndAwait(5000L);
        boolean perfOk = rtf < 0.25 && enqueueAvgUs < 100.0;
        lines.add("AUDIO-TEST perf mixerBlockUs=" + String.format(Locale.ROOT, "%.1f", avgBlockUs)
                + " blockBudgetUs=" + String.format(Locale.ROOT, "%.1f", blockBudgetUs)
                + " rtf=" + String.format(Locale.ROOT, "%.3f", rtf)
                + " listenerUpdateNs=" + String.format(Locale.ROOT, "%.1f", listenerNs)
                + " enqueueAvgUs=" + String.format(Locale.ROOT, "%.2f", enqueueAvgUs)
                + " enqueueMaxUs=" + String.format(Locale.ROOT, "%.2f", enqueueMaxUs));
        passed &= perfOk;

        lines.add("AUDIO-TEST " + (passed ? "OK" : "FAILED"));
        return new Result(passed, List.copyOf(lines));
    }

    private static PcmBuffer makeSine(int rate, double hz, float amplitude, int frames) {
        float[] samples = new float[frames];
        for (int index = 0; index < frames; index++) {
            samples[index] = (float) (Math.sin(2.0 * Math.PI * hz * index / rate) * amplitude);
        }
        return new PcmBuffer(rate, samples);
    }

    /**
     * 将代表性声音渲染为 16 位 WAV 文件以及 {@code directory} 下的分析报告（用于 `.work/audio-quality/` 证据）。
     */
    public static List<String> exportEvidence(Path directory) {
        return AudioEvidenceExporter.export(directory);
    }
}
