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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;

/**
 * 后台音频引擎专为接近零的游戏/渲染线程成本而设计。
 *
 * <ul>
 * <li>游戏线程 {@link #play(PositionalSound)} 仅分配一个小的延迟句柄并将其提供给有界无锁队列；合成/缓存查找发生在音频线程上。热门游戏/UI 路径使用池化原始排队方法，每次调用分配为零。无头引擎（无输出端/后端）同步解析以进行测试。</li>
 * <li>设备枚举与打开在音频线程上异步进行；{@link #start()} 立即返回。暂停/恢复、设置和监听器更新通过非阻塞的 volatile/seqlock 写入完成；{@link #close()} 发出关闭信号，不等待线程结束，也不在调用者线程上操作设备。</li>
 * <li>低优先级 {@code ModVoxel-AudioWarmup} 服务在启动后预先合成一个小的、延迟的、条目/字节限制的短提示集；第一次播放时会延迟合成较长的环境/天气/音乐循环。</li>
 * <li>混合器线程在正常优先级下运行，并观察每个音频块的混合时间，在负载下削减其声部预算，以便音频永远不会缺乏渲染或模拟。</li>
 * </ul>
 *
 * <p>协作类：{@link AudioDeviceOpener}（设备选择/打开）、{@link AudioWarmup}/{@link PrewarmCatalog}（有界预热）、{@link AudioProfile}（桌面/移动限制）、{@link DeferredSoundHandle}/{@link PendingSoundPlay}（处理播放）和 {@link RawSoundPlay}（池化的即发即弃负载）。</p>
 */
public final class AudioEngine implements AutoCloseable {

    public static final int SAMPLE_RATE = 48_000;
    public static final int DEFAULT_SAMPLE_RATE = SAMPLE_RATE;
    public static final int FALLBACK_SAMPLE_RATE = 44_100;
    public static final int BLOCK_FRAMES = 512;
    /** 低内存移动配置文件使用的声部上限。 */
    public static final int LOW_MEMORY_MAX_VOICES = 32;
    private static final long DEFAULT_PREWARM_DELAY_MS = 1_500L;

    private final SoundBank bank;
    private final AudioMixer mixer;
    private volatile AudioSink providedSink;
    private final boolean threaded;
    private final AudioBackend backend;
    private final String requestedDevice;
    private final int preferredSampleRate;
    private final int blockFrames;
    private final short[] pcmScratch;
    private final Thread thread;
    private final AtomicBoolean running = new AtomicBoolean();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicBoolean threadStarted = new AtomicBoolean();
    private final Object lifecycleMonitor = new Object();
    private boolean outputReady;
    private boolean firstBlockWritten;
    private volatile boolean outputTerminated;
    private final Object rawResolvedMonitor = new Object();
    private final AtomicInteger rawResolvedWaiters = new AtomicInteger();
    private final Object prewarmMonitor = new Object();
    private final AtomicInteger prewarmWaiters = new AtomicInteger();
    private final BoundedCommandQueue<PendingSoundPlay> pendingPlays = new BoundedCommandQueue<>(256);
    private final BoundedCommandQueue<RawSoundPlay> rawPlays = new BoundedCommandQueue<>(256);
    private final BoundedCommandQueue<RawSoundPlay> rawPlayPool = new BoundedCommandQueue<>(256);
    private final AtomicLong nextHandleId = new AtomicLong();
    private final AtomicLong pendingDropped = new AtomicLong();
    private final AtomicLong resolvedPlays = new AtomicLong();
    private final AtomicLong resolvedRawPlays = new AtomicLong();
    private final AtomicLong enqueueNanos = new AtomicLong();
    private final AtomicLong maxEnqueueNanos = new AtomicLong();
    private final long blockBudgetNanos;
    private volatile AudioSink sink;
    private volatile boolean failed;
    private volatile String failureReason = "";
    private volatile String outputDescription = "";
    private volatile boolean pauseRequested;
    private volatile boolean prewarmEnabled = true;
    private volatile boolean lowMemoryProfile;
    private volatile int maxVoicesCap = AudioProfile.BALANCED.maxVoices();
    private volatile int audioThreadPriority = Math.max(Thread.MIN_PRIORITY, Thread.NORM_PRIORITY - 1);
    private volatile int warmupThreadPriority = Thread.MIN_PRIORITY + 1;
    private volatile AudioSettings desiredSettings = AudioSettings.DEFAULT;
    private volatile long prewarmDelayMs = DEFAULT_PREWARM_DELAY_MS;
    private volatile int prewarmMaxEntries = AudioProfile.BALANCED.prewarmEntries();
    private volatile long prewarmMaxBytes = AudioProfile.BALANCED.prewarmBytes();
    private final AtomicLong prewarmedCount = new AtomicLong();
    private volatile boolean scratchSilent = true;
    private volatile Consumer<String> log = line -> {
    };
    private volatile AudioWarmup warmup;

    public AudioEngine(SoundBank bank, AudioSettings settings, AudioSink sink) {
        this(bank, settings, sink, null, "", SAMPLE_RATE, BLOCK_FRAMES);
    }

    public AudioEngine(SoundBank bank, AudioSettings settings, AudioSink sink, int sampleRate, int blockFrames) {
        this(bank, settings, sink, null, "", sampleRate, blockFrames);
    }

    /** 创建一个在音频线程上异步打开平台后端的引擎。 */
    public AudioEngine(SoundBank bank, AudioSettings settings, AudioBackend backend, String deviceId) {
        this(bank, settings, null, backend, deviceId, SAMPLE_RATE, BLOCK_FRAMES);
    }

    public AudioEngine(SoundBank bank, AudioSettings settings, AudioBackend backend, String deviceId,
            int sampleRate, int blockFrames) {
        this(bank, settings, null, backend, deviceId, sampleRate, blockFrames);
    }

    private AudioEngine(SoundBank bank, AudioSettings settings, AudioSink sink, AudioBackend backend,
            String deviceId, int sampleRate, int blockFrames) {
        this.bank = Objects.requireNonNull(bank, "bank");
        if (sampleRate <= 0 || blockFrames <= 0) {
            throw new IllegalArgumentException("Sample rate and block frames must be positive");
        }
        this.mixer = new AudioMixer(sampleRate);
        this.desiredSettings = settings == null ? AudioSettings.DEFAULT : settings;
        this.mixer.setSettings(this.desiredSettings);
        this.providedSink = sink;
        this.threaded = sink != null || backend != null;
        this.backend = backend;
        this.requestedDevice = deviceId == null ? "" : deviceId.trim();
        this.preferredSampleRate = sampleRate;
        this.blockFrames = blockFrames;
        this.pcmScratch = new short[blockFrames * 2];
        this.blockBudgetNanos = (long) (blockFrames * 1_000_000_000.0 / sampleRate);
        this.thread = new Thread(this::runLoop, "ModVoxel-Audio");
        this.thread.setDaemon(true);
        this.thread.setPriority(audioThreadPriority);
        for (int index = 0; index < 256; index++) {
            rawPlayPool.offer(new RawSoundPlay());
        }
    }

    /** 创建一个从不启动线程或接触输出设备的无头引擎。 */
    public static AudioEngine headless(SoundBank bank, AudioSettings settings) {
        return new AudioEngine(bank, settings, (AudioSink) null);
    }

    /** 用于异步设备/打开/故障消息的可选日志输出端（取消游戏线程）。 */
    public AudioEngine setLogger(Consumer<String> logger) {
        this.log = logger == null ? line -> {
        } : logger;
        return this;
    }

    /** 启用/禁用后台预热（线程引擎默认启用）。 */
    public AudioEngine setPrewarmEnabled(boolean enabled) {
        this.prewarmEnabled = enabled;
        return this;
    }

    public boolean isPrewarmEnabled() {
        return prewarmEnabled;
    }

    /**
     * 配置有界后台预热：任何合成之前的初始延迟、最大缓存条目和最大缓存 PCM 字节。热身只会触及短的热提示并在物品之间休眠，因此它不会使核心饱和或触发 GC 风暴。
     */
    public AudioEngine setPrewarmLimits(long delayMillis, int maxEntries, long maxBytes) {
        this.prewarmDelayMs = Math.max(0L, Math.min(60_000L, delayMillis));
        this.prewarmMaxEntries = Math.max(1, Math.min(1024, maxEntries));
        this.prewarmMaxBytes = Math.max(0L, Math.min(64L * 1024L * 1024L, maxBytes));
        return this;
    }

    public long prewarmDelayMillis() {
        return prewarmDelayMs;
    }

    public int prewarmMaxEntries() {
        return prewarmMaxEntries;
    }

    public long prewarmMaxBytes() {
        return prewarmMaxBytes;
    }

    public long prewarmedCount() {
        return prewarmedCount.get();
    }

    /**
     * 在平衡桌面配置文件和低内存移动配置文件之间切换：较小的 LRU 缓存（6 MiB / 40 个条目）、32-声部上限、微小延迟预热预算且无长轨缓存。在 {@link #start()} 之前或之后拨打电话都是安全的；银行立即削减。
     */
    public AudioEngine setLowMemoryProfile(boolean enabled) {
        this.lowMemoryProfile = enabled;
        AudioProfile profile = AudioProfile.of(enabled);
        bank.setCacheLimits(profile.cacheEntries(), profile.cacheBytes());
        maxVoicesCap = profile.maxVoices();
        prewarmMaxEntries = profile.prewarmEntries();
        prewarmMaxBytes = profile.prewarmBytes();
        mixer.setSettings(clampVoiceCap(desiredSettings));
        return this;
    }

    public boolean lowMemoryProfile() {
        return lowMemoryProfile;
    }

    /**
     * 配置后台音频线程的 Java 优先级（输出线程与预热线程共用同一设置）。默认输出线程为
     * {@code NORM_PRIORITY - 1}、预热线程为 {@code MIN_PRIORITY + 1}；嵌入/诊断可在启动前设置
     * 普通优先级，避免宿主进程高负载时低优先级守护线程被长期饿死。返回当前引擎以便链式配置。
     */
    public AudioEngine setThreadPriority(int priority) {
        if (priority < Thread.MIN_PRIORITY || priority > Thread.MAX_PRIORITY) {
            throw new IllegalArgumentException("Thread priority out of range: " + priority);
        }
        audioThreadPriority = priority;
        warmupThreadPriority = priority;
        thread.setPriority(priority);
        AudioWarmup service = warmup;
        if (service != null) {
            service.setPriority(priority);
        }
        return this;
    }

    public int maxVoicesCap() {
        return maxVoicesCap;
    }

    private AudioSettings clampVoiceCap(AudioSettings settings) {
        int cap = maxVoicesCap;
        if (cap < AudioSettings.MIN_VOICES) {
            cap = AudioSettings.MIN_VOICES;
        }
        if (cap > AudioSettings.MAX_VOICES) {
            cap = AudioSettings.MAX_VOICES;
        }
        return settings.maxVoices() <= cap ? settings : settings.withMaxVoices(cap);
    }

    /** 启动后台音频线程（以及异步设备打开/预热）。非阻塞。 */
    public AudioEngine start() {
        if (closed.get()) {
            throw new IllegalStateException("Audio engine is closed");
        }
        if (!isThreaded()) {
            return this;
        }
        if (running.compareAndSet(false, true) && threadStarted.compareAndSet(false, true)) {
            thread.start();
        }
        return this;
    }

    private boolean isThreaded() {
        return threaded;
    }

    private void startWarmup() {
        AudioWarmup service = new AudioWarmup(bank, mixer, running, closed, prewarmedCount,
                () -> prewarmDelayMs, () -> prewarmMaxEntries, () -> prewarmMaxBytes, warmupThreadPriority,
                this::signalPrewarmed);
        warmup = service;
        service.start();
    }

    /**
     * 启动后在低优先级预热线程上预先合成短热路径线索。长环境/天气/音乐循环被故意排除并在第一次播放时延迟合成，因此预热保持较小且有限（参见 {@link #setPrewarmLimits}）。
     */
    public static List<ResourceLocation> prewarmIds() {
        return new ArrayList<>(PrewarmCatalog.shortHotCues());
    }

    private void runLoop() {
        AudioSink activeSink = null;
        boolean pausedSink = false;
        try {
            if (providedSink != null) {
                activeSink = providedSink;
            } else if (backend != null) {
                AudioDeviceOpener.OpenedOutput opened = AudioDeviceOpener.open(
                        backend, requestedDevice, preferredSampleRate, blockFrames, log);
                activeSink = opened.sink();
                if (opened.sampleRate() != mixer.sampleRate()) {
                    mixer.setSampleRate(opened.sampleRate());
                }
                sink = activeSink;
                outputDescription = opened.description();
                log.accept("Audio: output ready: " + opened.description());
            }
            if (activeSink == null) {
                return;
            }
            signalOutputReady();
            // 即使在 PCM 预热时，也将内置 ID/材质元数据从游戏线程中移除
            // 禁用，因此第一个游戏线程触发器只是无锁队列。
            PrewarmCatalog.pretouch();
            if (prewarmEnabled) {
                startWarmup();
            }
            long budgetNanos = (long) (blockFrames * 1_000_000_000.0 / mixer.sampleRate());
            while (running.get() && !closed.get()) {
                if (pauseRequested) {
                    if (!pausedSink) {
                        try {
                            activeSink.pause();
                        } catch (RuntimeException ignored) {
                            // 暂停是尽最大努力；混音器仍然输出静音。
                        }
                        pausedSink = true;
                    }
                    sleepQuietly(5L);
                    continue;
                }
                if (pausedSink) {
                    try {
                        activeSink.resume();
                    } catch (RuntimeException ignored) {
                        // 简历是尽力而为。
                    }
                    pausedSink = false;
                }
                drainRawPlays(24);
                drainPending(12);
                // 在决定是否听到任何声音之前应用排队的启动/停止命令。
                mixer.processCommands();
                boolean idle = !mixer.hasActiveVoices() && rawPlays.size() == 0 && pendingPlays.size() == 0;
                if (idle) {
                    if (!scratchSilent) {
                        Arrays.fill(pcmScratch, (short) 0);
                        scratchSilent = true;
                    }
                    mixer.observeLoad(0L, budgetNanos);
                } else {
                    long mixStart = System.nanoTime();
                    mixer.renderBlock(pcmScratch, blockFrames);
                    long mixNanos = System.nanoTime() - mixStart;
                    mixer.observeLoad(mixNanos, budgetNanos);
                    scratchSilent = false;
                }
                long writeStart = System.nanoTime();
                activeSink.write(pcmScratch, blockFrames);
                signalFirstBlockWritten();
                if (idle) {
                    // 非阻塞接收端（测试/模拟器）立即返回：改为沉默
                    // 旋转核心；阻塞设备输出端已经消耗了大部分音频块。
                    long spare = budgetNanos - (System.nanoTime() - writeStart);
                    if (spare > 2_000_000L) {
                        LockSupport.parkNanos(spare);
                    }
                }
            }
        } catch (RuntimeException failure) {
            failureReason = failure.getMessage() == null ? failure.toString() : failure.getMessage();
            failed = true;
            running.set(false);
            log.accept("Audio: output failed (" + failureReason + "); continuing without sound output");
        } finally {
            running.set(false);
            if (providedSink != null) {
                closeQuietly(providedSink);
                providedSink = null;
            } else if (activeSink != null) {
                closeQuietly(activeSink);
            }
            sink = null;
            mixer.stopAll();
            signalOutputTerminated();
        }
    }

    private void drainRawPlays(int maxPlays) {
        int processed = 0;
        while (processed < maxPlays) {
            RawSoundPlay raw = rawPlays.poll();
            if (raw == null) {
                break;
            }
            PcmBuffer buffer = bank.resolve(raw.sound, mixer.sampleRate(), raw.seed);
            mixer.playRaw(raw.sound, raw.category, raw.x, raw.y, raw.z, raw.hasPosition, raw.entityId,
                    raw.volume, raw.pitch, raw.pan, raw.range, raw.attenuation, raw.looping,
                    raw.priority, raw.maxConcurrent, buffer);
            raw.sound = null;
            rawPlayPool.offer(raw);
            signalRawResolved();
            processed++;
        }
    }

    private void drainPending(int maxPlays) {
        int processed = 0;
        while (processed < maxPlays) {
            PendingSoundPlay pending = pendingPlays.poll();
            if (pending == null) {
                break;
            }
            PositionalSound request = pending.handle().adjustedRequest(pending.request());
            PcmBuffer buffer = bank.resolve(request.sound(), mixer.sampleRate(), request.seed());
            SoundHandle mixerHandle = mixer.play(request, buffer);
            pending.handle().attach(mixerHandle);
            resolvedPlays.incrementAndGet();
            processed++;
        }
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static void closeQuietly(AudioSink sink) {
        try {
            sink.flush();
        } catch (RuntimeException ignored) {
            // 尽力冲洗。
        }
        try {
            sink.close();
        } catch (RuntimeException ignored) {
            // 关闭故障设备不得掩盖关机。
        }
    }

    public int sampleRate() {
        return mixer.sampleRate();
    }

    public int blockFrames() {
        return blockFrames;
    }

    public SoundBank bank() {
        return bank;
    }

    public AudioMixer mixer() {
        return mixer;
    }

    public boolean hasOutput() {
        return providedSink != null || sink != null || backend != null;
    }

    public boolean isRunning() {
        return running.get() && !failed;
    }

    /**
     * 等待音频线程建立输出并进入实时循环。仅用于诊断和测试；超时有界，不会在游戏/渲染线程热路径调用。
     */
    public boolean awaitOutputReady(long timeoutMillis) throws InterruptedException {
        return awaitLifecycle(LifecycleState.READY, timeoutMillis);
    }

    /** 等待音频线程完成首块写入；仅用于诊断和测试。 */
    public boolean awaitFirstBlock(long timeoutMillis) throws InterruptedException {
        return awaitLifecycle(LifecycleState.FIRST_BLOCK, timeoutMillis);
    }

    /** 等待音频线程结束（关闭或故障）；仅用于诊断和测试。 */
    public boolean awaitOutputStopped(long timeoutMillis) throws InterruptedException {
        return awaitLifecycle(LifecycleState.STOPPED, timeoutMillis);
    }

    /**
     * 等待至少 {@code targetResolvedRawPlays} 个原始播放命令解析完成。等待采用条件通知而非固定轮询；仅用于诊断和测试。
     */
    public boolean awaitRawResolved(long targetResolvedRawPlays, long timeoutMillis) throws InterruptedException {
        requireWaitTimeout(timeoutMillis);
        if (targetResolvedRawPlays <= 0L || resolvedRawPlays() >= targetResolvedRawPlays) {
            return true;
        }
        rawResolvedWaiters.incrementAndGet();
        try {
            long deadline = deadlineNanos(timeoutMillis);
            synchronized (rawResolvedMonitor) {
                while (resolvedRawPlays() < targetResolvedRawPlays) {
                    if (outputTerminated) {
                        return false;
                    }
                    long remaining = deadline - System.nanoTime();
                    if (remaining <= 0L) {
                        return false;
                    }
                    TimeUnit.NANOSECONDS.timedWait(rawResolvedMonitor, remaining);
                }
                return true;
            }
        } finally {
            rawResolvedWaiters.decrementAndGet();
        }
    }

    /** 等待预热至少完成给定条目数；仅用于诊断和测试。 */
    public boolean awaitPrewarmedAtLeast(long targetEntries, long timeoutMillis) throws InterruptedException {
        requireWaitTimeout(timeoutMillis);
        if (targetEntries <= 0L || prewarmedCount.get() >= targetEntries) {
            return true;
        }
        prewarmWaiters.incrementAndGet();
        try {
            long deadline = deadlineNanos(timeoutMillis);
            synchronized (prewarmMonitor) {
                while (prewarmedCount.get() < targetEntries) {
                    if (outputTerminated) {
                        return false;
                    }
                    long remaining = deadline - System.nanoTime();
                    if (remaining <= 0L) {
                        return false;
                    }
                    TimeUnit.NANOSECONDS.timedWait(prewarmMonitor, remaining);
                }
                return true;
            }
        } finally {
            prewarmWaiters.decrementAndGet();
        }
    }

    private enum LifecycleState {
        READY, FIRST_BLOCK, STOPPED
    }

    private boolean awaitLifecycle(LifecycleState state, long timeoutMillis) throws InterruptedException {
        requireWaitTimeout(timeoutMillis);
        if (!isThreaded() && state != LifecycleState.STOPPED) {
            return false;
        }
        long deadline = deadlineNanos(timeoutMillis);
        synchronized (lifecycleMonitor) {
            while (true) {
                boolean reached = switch (state) {
                    case READY -> outputReady || outputTerminated;
                    case FIRST_BLOCK -> firstBlockWritten || outputTerminated;
                    case STOPPED -> outputTerminated;
                };
                if (reached) {
                    return switch (state) {
                        case READY -> outputReady;
                        case FIRST_BLOCK -> firstBlockWritten;
                        case STOPPED -> true;
                    };
                }
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0L) {
                    return false;
                }
                TimeUnit.NANOSECONDS.timedWait(lifecycleMonitor, remaining);
            }
        }
    }

    private static void requireWaitTimeout(long timeoutMillis) {
        if (timeoutMillis <= 0L) {
            throw new IllegalArgumentException("Timeout must be positive");
        }
    }

    private static long deadlineNanos(long timeoutMillis) {
        long add = TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        long now = System.nanoTime();
        return now + add;
    }

    private void signalOutputReady() {
        synchronized (lifecycleMonitor) {
            outputReady = true;
            lifecycleMonitor.notifyAll();
        }
    }

    private void signalFirstBlockWritten() {
        if (firstBlockWritten) {
            return;
        }
        synchronized (lifecycleMonitor) {
            firstBlockWritten = true;
            lifecycleMonitor.notifyAll();
        }
    }

    private void signalOutputTerminated() {
        outputTerminated = true;
        synchronized (lifecycleMonitor) {
            lifecycleMonitor.notifyAll();
        }
        if (rawResolvedWaiters.get() > 0) {
            synchronized (rawResolvedMonitor) {
                rawResolvedMonitor.notifyAll();
            }
        }
        if (prewarmWaiters.get() > 0) {
            synchronized (prewarmMonitor) {
                prewarmMonitor.notifyAll();
            }
        }
    }

    private void signalRawResolved() {
        resolvedRawPlays.incrementAndGet();
        if (rawResolvedWaiters.get() > 0) {
            synchronized (rawResolvedMonitor) {
                rawResolvedMonitor.notifyAll();
            }
        }
    }

    private void signalPrewarmed() {
        if (prewarmWaiters.get() > 0) {
            synchronized (prewarmMonitor) {
                prewarmMonitor.notifyAll();
            }
        }
    }

    public boolean isFailed() {
        return failed;
    }

    public String failureReason() {
        return failureReason;
    }

    public String outputDescription() {
        return outputDescription;
    }

    public long pendingDropped() {
        return pendingDropped.get();
    }

    public long pendingPlays() {
        return pendingPlays.size();
    }

    public long resolvedPlays() {
        return resolvedPlays.get() + resolvedRawPlays.get();
    }

    public long resolvedRawPlays() {
        return resolvedRawPlays.get();
    }

    /** {@link #play(PositionalSound)} 观察到的平均/最大游戏线程排队成本。 */
    public long enqueueNanos() {
        return enqueueNanos.get();
    }

    public long maxEnqueueNanos() {
        return maxEnqueueNanos.get();
    }

    /**
     * 安排声音。线程引擎仅将一个小的延迟句柄排入队列（所有合成和缓存工作都在音频线程上运行）；无头引擎同步解析以进行测试。
     */
    public SoundHandle play(PositionalSound request) {
        Objects.requireNonNull(request, "request");
        if (!isThreaded()) {
            if (closed.get()) {
                return stoppedHandle(request);
            }
            PcmBuffer buffer = bank.resolve(request.sound(), mixer.sampleRate(), request.seed());
            return mixer.play(request, buffer);
        }
        long start = System.nanoTime();
        long id = nextHandleId.incrementAndGet();
        DeferredSoundHandle handle = new DeferredSoundHandle(id, request);
        if (closed.get()) {
            handle.markStopped();
            return handle;
        }
        if (!pendingPlays.offer(new PendingSoundPlay(request, handle))) {
            handle.markStopped();
            pendingDropped.incrementAndGet();
        }
        long elapsed = System.nanoTime() - start;
        enqueueNanos.addAndGet(elapsed);
        long previousMax;
        while (elapsed > (previousMax = maxEnqueueNanos.get())) {
            maxEnqueueNanos.compareAndSet(previousMax, elapsed);
        }
        return handle;
    }

    private SoundHandle stoppedHandle(PositionalSound request) {
        DeferredSoundHandle handle = new DeferredSoundHandle(nextHandleId.incrementAndGet(), request);
        handle.markStopped();
        return handle;
    }

    /**
     * 面向热门游戏/UI 路径的无分配即发即弃播放。在线程引擎上，这只填充池化命令并将其加入无锁队列；所有解析和混音都在音频线程上完成。返回 void，且在类初始化后不分配内存。
     */
    public void playSpatial(ResourceLocation sound, SoundCategory category, double x, double y, double z,
            float volume, float pitch, float range, int priority, int maxConcurrent, long seed) {
        enqueueRaw(sound, category, x, y, z, true, -1, volume, pitch, 0.0f, range,
                SoundAttenuation.LINEAR, false, priority, maxConcurrent, seed);
    }

    public void playSpatial(ResourceLocation sound, SoundCategory category, double x, double y, double z,
            float volume, float pitch, float pan, float range,
            SoundAttenuation attenuation, boolean looping, int priority,
            int maxConcurrent, long seed) {
        enqueueRaw(sound, category, x, y, z, true, -1, volume, pitch, pan, range, attenuation, looping,
                priority, maxConcurrent, seed);
    }

    public void playGlobal(ResourceLocation sound, SoundCategory category, float volume, float pitch,
            int priority, int maxConcurrent, long seed) {
        enqueueRaw(sound, category, 0.0, 0.0, 0.0, false, -1, volume, pitch, 0.0f, 16.0f,
                SoundAttenuation.LINEAR, false, priority, maxConcurrent, seed);
    }

    /** 免分配非位置循环床（环境/天气/音乐）排队。 */
    public void playGlobalLoop(ResourceLocation sound, SoundCategory category, float volume, float pitch,
            float range, int priority, int maxConcurrent, long seed) {
        enqueueRaw(sound, category, 0.0, 0.0, 0.0, false, -1, volume, pitch, 0.0f, range,
                SoundAttenuation.LINEAR, true, priority, maxConcurrent, seed);
    }

    public void playAtEntity(ResourceLocation sound, SoundCategory category, int entityId,
            double fallbackX, double fallbackY, double fallbackZ, boolean hasFallback,
            float volume, float pitch, float range, int priority, int maxConcurrent, long seed) {
        enqueueRaw(sound, category, fallbackX, fallbackY, fallbackZ, hasFallback, entityId,
                volume, pitch, 0.0f, range, SoundAttenuation.LINEAR, false,
                priority, maxConcurrent, seed);
    }

    private void enqueueRaw(ResourceLocation sound, SoundCategory category, double x, double y, double z,
            boolean hasPosition, int entityId, float volume, float pitch, float pan, float range,
            SoundAttenuation attenuation, boolean looping, int priority,
            int maxConcurrent, long seed) {
        if (closed.get()) {
            return;
        }
        if (!isThreaded()) {
            PcmBuffer buffer = bank.resolve(sound, mixer.sampleRate(), seed);
            mixer.playRaw(sound, category, x, y, z, hasPosition, entityId, volume, pitch, pan, range,
                    attenuation, looping, priority, maxConcurrent, buffer);
            return;
        }
        RawSoundPlay raw = rawPlayPool.poll();
        if (raw == null) {
            pendingDropped.incrementAndGet();
            return;
        }
        raw.sound = sound;
        raw.category = category;
        raw.x = x;
        raw.y = y;
        raw.z = z;
        raw.hasPosition = hasPosition;
        raw.entityId = entityId;
        raw.volume = volume;
        raw.pitch = pitch;
        raw.pan = pan;
        raw.range = range;
        raw.attenuation = attenuation;
        raw.looping = looping;
        raw.priority = priority;
        raw.maxConcurrent = maxConcurrent;
        raw.seed = seed;
        if (!rawPlays.offer(raw)) {
            raw.sound = null;
            rawPlayPool.offer(raw);
            pendingDropped.incrementAndGet();
        }
    }

    public SoundHandle playAt(ResourceLocation sound, SoundCategory category, Vec3 position, float volume, float pitch) {
        return play(PositionalSound.builder(sound).category(category).position(position)
                .volume(volume).pitch(pitch).build());
    }

    public SoundHandle playGlobal(ResourceLocation sound, SoundCategory category, float volume, float pitch) {
        return play(PositionalSound.builder(sound).category(category).volume(volume).pitch(pitch).build());
    }

    public SoundHandle playUi(ResourceLocation sound) {
        return play(PositionalSound.ui(sound));
    }

    public SoundHandle playMusic(ResourceLocation sound) {
        return play(PositionalSound.music(sound));
    }

    public void stopAll() {
        mixer.stopAll();
    }

    public void stopCategory(SoundCategory category) {
        mixer.stopCategory(category);
    }

    public void stopSound(ResourceLocation sound) {
        mixer.stopSound(sound);
    }

    /** 非阻塞暂停请求；音频线程在下次唤醒时暂停设备。 */
    public void pause() {
        pauseRequested = true;
        mixer.setPaused(true);
    }

    /** 非阻塞恢复请求。 */
    public void resume() {
        pauseRequested = false;
        mixer.setPaused(false);
    }

    public void setPaused(boolean paused) {
        if (paused) {
            pause();
        } else {
            resume();
        }
    }

    public boolean isPaused() {
        return pauseRequested;
    }

    public void updateListener(SoundListener listener) {
        mixer.setListener(listener);
    }

    /** 游戏/渲染线程使用的无分配监听器更新。 */
    public void updateListener(double px, double py, double pz, double fx, double fy, double fz) {
        // 右 = 归一化（前向 x up(0,1,0)）= 归一化（（-fz，0, fx））
        double rx = -fz;
        double rz = fx;
        double length = Math.sqrt(rx * rx + rz * rz);
        if (length < 1.0e-9) {
            rx = 1.0;
            rz = 0.0;
        } else {
            rx /= length;
            rz /= length;
        }
        mixer.setListenerPrimitives(px, py, pz, rx, 0.0, rz);
    }

    public void setEntityResolver(EntityPositionResolver resolver) {
        mixer.setEntityResolver(resolver);
    }

    public void applySettings(AudioSettings settings) {
        AudioSettings requested = settings == null ? AudioSettings.DEFAULT : settings;
        desiredSettings = requested;
        mixer.setSettings(clampVoiceCap(requested));
    }

    public AudioSettings settings() {
        return mixer.settings();
    }

    public AudioMixer.MixStats stats() {
        return mixer.stats();
    }

    /** 发出关闭信号，而不阻塞设备 I/O 或加入音频线程。 */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        running.set(false);
        Thread audioThread = thread;
        if (audioThread.isAlive()) {
            audioThread.interrupt();
        }
        AudioWarmup warmupService = warmup;
        if (warmupService != null) {
            warmupService.interrupt();
        }
        if (!threadStarted.get()) {
            AudioSink owned = providedSink;
            providedSink = null;
            if (owned != null) {
                closeQuietly(owned);
            }
        }
        mixer.stopAll();
    }

    /** 等待音频线程完成清理（仅限测试/关闭诊断）。 */
    public boolean closeAndAwait(long timeoutMillis) {
        close();
        Thread audioThread = thread;
        if (audioThread.isAlive() && audioThread != Thread.currentThread()) {
            try {
                audioThread.join(Math.max(1L, timeoutMillis));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        AudioWarmup warmupService = warmup;
        if (warmupService != null) {
            warmupService.join(timeoutMillis);
        }
        return !audioThread.isAlive() && (warmupService == null || !warmupService.isAlive());
    }
}
