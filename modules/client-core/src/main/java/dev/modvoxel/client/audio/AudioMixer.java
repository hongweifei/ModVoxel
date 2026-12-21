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

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 确定性软件混音器外观，具有固定声部池、线性重采样、距离衰减、立体声平移、对数类别/主音量曲线、声部按优先级窃取、每声音并发限制和基于动态负载的声部预算。
 *
 * <p>该类拥有无锁命令队列、settings/监听器快照和生命周期 API；协作类处理命令（{@link MixerCommands}）、声部状态和窃取（{@link MixerVoice}/{@link MixerVoicePool}）、监听器发布（{@link MixerListenerState}）、加载策略（{@link VoiceBudgetGovernor}）和方块混合（{@link MixerBlockRenderer}）。</p>
 *
 * <p><strong>线程：</strong>游戏/渲染线程排队命令，通过 seqlock 更新监听器并发布 volatile 设置；音频线程拥有所有 {@link MixerVoice}状态并渲染音频块。热音频块渲染路径不执行任何分配。</p>
 */
public final class AudioMixer {

    /** 用于诊断和测试的不可变统计数据快照。 */
    public record MixStats(
            int activeVoices,
            int maxVoices,
            long totalPlayed,
            int stolenVoices,
            int droppedVoices,
            float lastPeak,
            long renderedFrames,
            boolean paused,
            int voiceBudget,
            long lastMixNanos) {
    }

    private volatile int sampleRate;
    private final BoundedCommandQueue<MixerCommands.Command> commands = new BoundedCommandQueue<>(512);
    private final BoundedCommandQueue<MixerCommands.Raw> rawPool = new BoundedCommandQueue<>(256);
    private final MixerVoicePool voicePool = new MixerVoicePool();
    private final MixerListenerState listenerState = new MixerListenerState();
    private final VoiceBudgetGovernor budgetGovernor = new VoiceBudgetGovernor();
    private final double[] listenerScratch = new double[6];
    private final AtomicLong nextVoiceId = new AtomicLong();
    private final AtomicLong renderedFrames = new AtomicLong();

    private volatile AudioSettings settings = AudioSettings.DEFAULT;
    private volatile EntityPositionResolver entityResolver = EntityPositionResolver.NONE;
    private volatile boolean paused;
    private volatile float lastPeak;
    private float[] leftScratch = new float[0];
    private float[] rightScratch = new float[0];

    public AudioMixer() {
        this(PcmBuffer.DEFAULT_SAMPLE_RATE);
    }

    public AudioMixer(int sampleRate) {
        if (sampleRate <= 0) {
            throw new IllegalArgumentException("Sample rate must be positive, got " + sampleRate);
        }
        this.sampleRate = sampleRate;
        for (int index = 0; index < 256; index++) {
            rawPool.offer(new MixerCommands.Raw());
        }
    }

    /**
     * {@link GameplaySoundSink} 在游戏线程/刻线程上使用的无分配即发即弃播放：填充池化命令并将其加入无锁队列。如果队列或池已耗尽，则返回 false（丢弃声部，不分配也不阻塞）。
     */
    public boolean playRaw(ResourceLocation sound, SoundCategory category, double x, double y, double z,
            boolean hasPosition, int entityId, float volume, float pitch, float pan, float range,
            SoundAttenuation attenuation, boolean looping, int priority, int maxConcurrent,
            PcmBuffer buffer) {
        MixerCommands.Raw command = rawPool.poll();
        if (command == null) {
            voicePool.incrementDropped();
            return false;
        }
        command.sound = sound;
        command.category = category;
        command.x = x;
        command.y = y;
        command.z = z;
        command.hasPosition = hasPosition;
        command.entityId = entityId;
        command.volume = volume;
        command.pitch = pitch;
        command.pan = pan;
        command.range = range;
        command.attenuation = attenuation;
        command.looping = looping;
        command.priority = priority;
        command.maxConcurrent = maxConcurrent;
        command.buffer = buffer;
        if (!enqueue(command)) {
            command.clear();
            rawPool.offer(command);
            voicePool.incrementDropped();
            return false;
        }
        return true;
    }

    public int sampleRate() {
        return sampleRate;
    }

    /** 在声部启动之前更新混合速率（由引擎的设备速率回退使用）。 */
    void setSampleRate(int newSampleRate) {
        if (newSampleRate <= 0) {
            throw new IllegalArgumentException("Sample rate must be positive, got " + newSampleRate);
        }
        this.sampleRate = newSampleRate;
    }

    /** 安排声音声部；立即返回并带有线程安全句柄。 */
    public SoundHandle play(PositionalSound request, PcmBuffer buffer) {
        Objects.requireNonNull(request, "request");
        long id = nextVoiceId.incrementAndGet();
        MixerVoiceHandle handle = new MixerVoiceHandle(id, request.sound(), request.category(), this);
        if (!enqueue(new MixerCommands.Play(handle, request, buffer))) {
            handle.markStopped();
            voicePool.incrementDropped();
        }
        return handle;
    }

    public void stopAll() {
        enqueue(new MixerCommands.StopAll());
    }

    public void stopCategory(SoundCategory category) {
        Objects.requireNonNull(category, "category");
        enqueue(new MixerCommands.StopCategory(category));
    }

    /** 停止每个活动的声部播放给定的声音 ID。 */
    public void stopSound(ResourceLocation sound) {
        if (sound != null) {
            enqueue(new MixerCommands.StopSound(sound));
        }
    }

    /** 设置监听器姿势/方向；导出正确的向量。便利对象 API。 */
    public void setListener(SoundListener listener) {
        listenerState.setListener(listener);
    }

    /**
     * 游戏/渲染线程使用的无分配监听器更新：位置加上导出的右向量（标准化）。使用 seqlock 发布，因此音频线程永远不会读取撕裂姿势，游戏线程也永远不会读取音频块。
     */
    public void setListenerPrimitives(double px, double py, double pz, double rx, double ry, double rz) {
        listenerState.setPrimitives(px, py, pz, rx, ry, rz);
    }

    public SoundListener listener() {
        return listenerState.listener();
    }

    public void setSettings(AudioSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public AudioSettings settings() {
        return settings;
    }

    public void setEntityResolver(EntityPositionResolver resolver) {
        this.entityResolver = resolver == null ? EntityPositionResolver.NONE : resolver;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    public boolean isPaused() {
        return paused;
    }

    /** 当至少有一个声部处于活动状态时为真（引擎使用它来跳过空闲混合工作）。 */
    public boolean hasActiveVoices() {
        return voicePool.hasActiveVoices();
    }

    /** 音频线程上尚未处理的排队混音器命令的大致数量。 */
    public boolean hasPendingCommands() {
        return commands.size() > 0;
    }

    /** {@link MixerVoiceHandle} 使用的包私有命令队列。 */
    boolean enqueue(MixerCommands.Command command) {
        return commands.offer(command);
    }

    /** 耗尽混合线程上最多 {@code maxCommands} 待处理的控制命令。 */
    public int processCommands(int maxCommands) {
        int processed = 0;
        while (processed < maxCommands) {
            MixerCommands.Command command = commands.poll();
            if (command == null) {
                break;
            }
            apply(command);
            processed++;
        }
        voicePool.refreshActiveCount();
        return processed;
    }

    public int processCommands() {
        return processCommands(1024);
    }

    private void apply(MixerCommands.Command command) {
        if (command instanceof MixerCommands.Play play) {
            voicePool.startVoice(play.handle(), play.request(), play.buffer(), effectiveLimit());
        } else if (command instanceof MixerCommands.Raw raw) {
            voicePool.startVoice(null, raw.sound, raw.category, raw.x, raw.y, raw.z, raw.hasPosition,
                    raw.entityId, raw.volume, raw.pitch, raw.pan, raw.range, raw.attenuation,
                    raw.looping, raw.priority, raw.maxConcurrent, raw.buffer, effectiveLimit());
            raw.clear();
            rawPool.offer(raw);
        } else if (command instanceof MixerCommands.Stop stop) {
            voicePool.stopVoice(stop.voiceId());
        } else if (command instanceof MixerCommands.StopAll) {
            voicePool.stopAll();
        } else if (command instanceof MixerCommands.StopCategory stopCategory) {
            voicePool.stopCategory(stopCategory.category());
        } else if (command instanceof MixerCommands.StopSound stopSound) {
            voicePool.stopSound(stopSound.sound());
        } else if (command instanceof MixerCommands.PauseVoice pauseVoice) {
            voicePool.pauseVoice(pauseVoice.voiceId(), pauseVoice.paused());
        } else if (command instanceof MixerCommands.Volume volume) {
            voicePool.setVoiceVolume(volume.voiceId(), volume.volume());
        } else if (command instanceof MixerCommands.Pitch pitch) {
            voicePool.setVoicePitch(pitch.voiceId(), pitch.pitch());
        } else if (command instanceof MixerCommands.Position position) {
            voicePool.setVoicePosition(position.voiceId(), position.position());
        }
    }

    private int effectiveLimit() {
        return budgetGovernor.effectiveLimit(settings);
    }

    /**
     * 在每次渲染音频块并经过混合时间后由音频引擎调用。持续过载会削减活动的声部预算（降至 8），因此音频永远不会导致游戏/渲染线程匮乏；持续的余量将其恢复到 {@link AudioSettings#maxVoices()}。
     */
    public void observeLoad(long mixNanos, long blockBudgetNanos) {
        if (budgetGovernor.observeLoad(mixNanos, blockBudgetNanos, settings)) {
            voicePool.trimToBudget(effectiveLimit());
        }
    }

    /** 将 {@code [-1, 1]} 中的 {@code frames} 立体浮点帧渲染到提供的缓冲区中。 */
    public void renderBlock(float[] left, float[] right, int frames) {
        Objects.requireNonNull(left, "left");
        Objects.requireNonNull(right, "right");
        if (frames < 0 || left.length < frames || right.length < frames) {
            throw new IllegalArgumentException("Output buffers must hold at least " + frames + " frames");
        }
        processCommands();
        if (frames == 0) {
            lastPeak = 0.0f;
            return;
        }
        Arrays.fill(left, 0, frames, 0.0f);
        Arrays.fill(right, 0, frames, 0.0f);
        if (paused) {
            lastPeak = 0.0f;
            return;
        }
        AudioSettings currentSettings = settings;
        if (currentSettings.muted() || currentSettings.categoryGain(SoundCategory.MASTER) == 0.0f) {
            // 静音输出是位静音；完全跳过每个声部混合。声部保持活跃并且
            // 取消静音后从光标处恢复。
            lastPeak = 0.0f;
            renderedFrames.addAndGet(frames);
            voicePool.refreshActiveCount();
            return;
        }
        listenerState.readPose(listenerScratch);
        lastPeak = MixerBlockRenderer.render(voicePool.voices(), sampleRate, currentSettings,
                entityResolver, listenerScratch, left, right, frames);
        renderedFrames.addAndGet(frames);
        voicePool.refreshActiveCount();
    }

    /** 使用确定性 TPDF 抖动渲染立体声签名 16 位 PCM 帧。 */
    public void renderBlock(short[] interleavedStereo, int frames) {
        Objects.requireNonNull(interleavedStereo, "interleavedStereo");
        if (frames < 0 || interleavedStereo.length < frames * 2) {
            throw new IllegalArgumentException("Output buffer must hold " + (frames * 2) + " samples");
        }
        if (leftScratch.length < frames) {
            leftScratch = new float[frames];
            rightScratch = new float[frames];
        }
        renderBlock(leftScratch, rightScratch, frames);
        boolean silent = paused || lastPeak == 0.0f;
        long frameBase = renderedFrames.get();
        for (int frame = 0; frame < frames; frame++) {
            if (silent) {
                interleavedStereo[frame * 2] = 0;
                interleavedStereo[frame * 2 + 1] = 0;
            } else {
                int state = (int) (frameBase + frame) * 0x9E3779B9;
                interleavedStereo[frame * 2] = PcmQuantizer.toPcm16(leftScratch[frame], state);
                interleavedStereo[frame * 2 + 1] = PcmQuantizer.toPcm16(rightScratch[frame], state ^ 0x5BD1E995);
            }
        }
    }

    public MixStats stats() {
        return new MixStats(
                voicePool.activeVoices(),
                settings.maxVoices(),
                voicePool.totalPlayed(),
                voicePool.stolenVoices(),
                voicePool.droppedVoices(),
                lastPeak,
                renderedFrames.get(),
                paused,
                effectiveLimit(),
                budgetGovernor.lastMixNanos());
    }
}
