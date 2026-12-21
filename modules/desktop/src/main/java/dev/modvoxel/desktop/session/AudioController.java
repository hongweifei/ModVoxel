package dev.modvoxel.desktop.session;

import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.audio.AmbientController;
import dev.modvoxel.client.audio.AudioEngine;
import dev.modvoxel.client.audio.AudioMixer;
import dev.modvoxel.client.audio.GameplaySoundSink;
import dev.modvoxel.client.audio.SoundBank;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.desktop.audio.JavaSoundAudioBackend;
import dev.modvoxel.engine.action.BlockBreakEvent;
import dev.modvoxel.engine.action.BlockPlaceEvent;
import dev.modvoxel.engine.block.BlockUseEvent;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemPickupEvent;
import dev.modvoxel.engine.fluid.FluidEnterEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 拥有桌面音频生命周期：引擎/后端创建、游戏事件订阅、监听器/健康/环境更新和关闭。所有方法都在渲染线程上运行；引擎本身在其自己的工作线程上执行设备 I/O。
 */
public final class AudioController implements AutoCloseable {

    private final SessionContext ctx;
    private final List<Subscription> subscriptions = new ArrayList<>();
    private JavaSoundAudioBackend backend;
    private AudioEngine engine;
    private GameplaySoundSink soundSink;
    private AmbientController ambient;
    private double lastPlayerHealth;
    private int lastRespawnCount;
    private double lastEyeX = Double.NaN;
    private double lastEyeY;
    private double lastEyeZ;
    private float lastYaw = Float.NaN;
    private float lastPitch = Float.NaN;
    private float ambientTimer = 1.0f;
    private long lastEnvironmentTick = Long.MIN_VALUE;
    private float cachedDaylight = 0.5f;

    public AudioController(SessionContext ctx) {
        this.ctx = ctx;
    }

    public AudioEngine engine() {
        return engine;
    }

    public void init() {
        soundSink = new GameplaySoundSink(null, ctx.runtime.world());
        if (ctx.uiHost != null) {
            ctx.uiHost.setSoundSink((sound, source) -> soundSink.ui(sound));
        }
        if (ctx.options.noAudio()) {
            System.out.println("Audio: disabled (--no-audio)");
            return;
        }
        String requestedDevice = !ctx.options.audioDevice().isEmpty()
                ? ctx.options.audioDevice() : ctx.uiSettings.audioDeviceId();
        long audioInitStart = System.nanoTime();
        backend = new JavaSoundAudioBackend();
        SoundBank bank = new SoundBank(ctx.runtime.sounds());
        AudioEngine started = new AudioEngine(bank, ctx.uiSettings.audioSettings(), backend, requestedDevice)
                .setLogger(System.out::println);
        started.start();
        engine = started;
        soundSink = new GameplaySoundSink(engine, ctx.runtime.world());
        if (ctx.uiHost != null) {
            ctx.uiHost.setSoundSink((sound, source) -> soundSink.ui(sound));
        }
        ambient = new AmbientController(engine);
        engine.setEntityResolver(id -> ctx.runtime.world().entity(id)
                .filter(Entity::isAlive)
                .map(Entity::position)
                .orElse(null));
        lastPlayerHealth = ctx.player.body().health();
        lastRespawnCount = ctx.player.body().respawnCount();
        EventBus events = ctx.runtime.events();
        subscriptions.add(events.subscribe(BlockBreakEvent.class,
                event -> soundSink.blockBreak(event.position(), event.brokenState())));
        subscriptions.add(events.subscribe(BlockPlaceEvent.class,
                event -> soundSink.blockPlace(event.position(), event.newState())));
        subscriptions.add(events.subscribe(BlockUseEvent.class,
                event -> soundSink.blockUse(event.position(), event.state())));
        subscriptions.add(events.subscribe(ItemPickupEvent.class, event -> {
            if (event.picker() == ctx.player.body().entity()) {
                soundSink.itemPickup(event.itemEntity().position());
            }
        }));
        subscriptions.add(events.subscribe(FluidEnterEvent.class, event -> {
            if (event.entity() == ctx.player.body().entity()) {
                soundSink.fluidEnter(ctx.player.position(), event.fluid());
            }
        }));
        double audioInitMs = (System.nanoTime() - audioInitStart) / 1_000_000.0;
        System.out.printf(Locale.ROOT, "Audio: backend=%s rate=%d voices=%d modSounds=%d initMs=%.3f"
                        + " (async open/prewarm)%n", backend.name(), AudioEngine.SAMPLE_RATE,
                engine.settings().maxVoices(), ctx.runtime.sounds().size(), audioInitMs);
    }

    public void applySettings() {
        if (engine != null) {
            engine.applySettings(ctx.uiSettings.audioSettings());
        }
    }

    public void update(float deltaSeconds) {
        AudioEngine active = engine;
        if (active == null) {
            return;
        }
        // 免分配监听器更新；仅当眼睛姿势或外观实际发生变化时才重新计算。
        Vec3 feet = ctx.player.body().feetPosition();
        double eyeX = feet.x();
        double eyeY = feet.y() + dev.modvoxel.client.player.PlayerBody.EYE_HEIGHT;
        double eyeZ = feet.z();
        float yawDegrees = ctx.player.yawDegrees();
        float pitchDegrees = ctx.player.pitchDegrees();
        if (eyeX != lastEyeX || eyeY != lastEyeY || eyeZ != lastEyeZ
                || yawDegrees != lastYaw || pitchDegrees != lastPitch) {
            lastEyeX = eyeX;
            lastEyeY = eyeY;
            lastEyeZ = eyeZ;
            lastYaw = yawDegrees;
            lastPitch = pitchDegrees;
            double yaw = Math.toRadians(yawDegrees);
            double pitch = Math.toRadians(pitchDegrees);
            double cosPitch = Math.cos(pitch);
            active.updateListener(eyeX, eyeY, eyeZ,
                    -Math.sin(yaw) * cosPitch, Math.sin(pitch), -Math.cos(yaw) * cosPitch);
        }
        GameplaySoundSink footsteps = soundSink;
        if (footsteps != null) {
            footsteps.updatePlayerFootsteps(feet.x(), feet.y(), feet.z(),
                    ctx.player.body().isOnGround(), ctx.player.body().isFlying(),
                    ctx.player.body().isSneaking(), ctx.player.body().isSprinting());
        }
        if (ctx.player.body().respawnCount() > lastRespawnCount) {
            lastRespawnCount = ctx.player.body().respawnCount();
            lastPlayerHealth = ctx.player.body().health();
            soundSink.death(ctx.player.position());
        } else {
            double health = ctx.player.body().health();
            if (health < lastPlayerHealth - 1.0e-4) {
                soundSink.hurt(ctx.player.position(), lastPlayerHealth - health);
            }
            lastPlayerHealth = health;
        }
        if (ambient != null) {
            ambientTimer += deltaSeconds;
            if (ambientTimer >= 0.2f) {
                ambientTimer = 0.0f;
                long tick = ctx.runtime.world().currentTick();
                if (tick != lastEnvironmentTick) {
                    lastEnvironmentTick = tick;
                    cachedDaylight = EnvironmentState.fromWorldTime(
                            tick, EnvironmentState.DEFAULT_DAY_LENGTH_TICKS, ctx.options.timeOfDay()).daylight();
                }
                boolean underwater = ctx.chunks.isUnderwater(feet);
                boolean inLava = ctx.player.body().activeFluidState()
                        .map(fluid -> fluid.fluid().block().path().toLowerCase(Locale.ROOT).contains("lava"))
                        .orElse(false);
                ambient.update(ambientTimer, underwater, inLava, cachedDaylight, ctx.ui.isWorldPaused());
            }
        }
    }

    /** 打印基准运行的 {@code BENCHMARK-AUDIO} 行。 */
    public void printBenchmarkSummary() {
        AudioEngine benchmarkAudio = engine;
        if (benchmarkAudio != null) {
            AudioMixer.MixStats audioStats = benchmarkAudio.stats();
            System.out.printf(Locale.ROOT,
                    "BENCHMARK-AUDIO profile=%s prewarm=%s prewarmed=%d activeVoices=%d voiceBudget=%d"
                            + " mixUsPerBlock=%.2f pendingDropped=%d resolvedPlays=%d cacheHits=%d"
                            + " cacheMisses=%d cacheEntries=%d cacheBytes=%d cacheMaxBytes=%d output=%s%n",
                    benchmarkAudio.lowMemoryProfile() ? "low-memory" : "full",
                    benchmarkAudio.isPrewarmEnabled(), benchmarkAudio.prewarmedCount(),
                    audioStats.activeVoices(), audioStats.voiceBudget(), audioStats.lastMixNanos() / 1000.0,
                    benchmarkAudio.pendingDropped(), benchmarkAudio.resolvedPlays(),
                    benchmarkAudio.bank().cacheHits(), benchmarkAudio.bank().cacheMisses(),
                    benchmarkAudio.bank().cacheSize(), benchmarkAudio.bank().cacheBytes(),
                    benchmarkAudio.bank().maxCacheBytes(),
                    benchmarkAudio.outputDescription().isEmpty() ? "opening" : benchmarkAudio.outputDescription());
        } else {
            System.out.println("BENCHMARK-AUDIO disabled");
        }
    }

    @Override
    public void close() {
        for (Subscription subscription : subscriptions) {
            subscription.unsubscribe();
        }
        subscriptions.clear();
        if (ambient != null) {
            ambient.stopAll();
            ambient = null;
        }
        AudioEngine closing = engine;
        engine = null;
        soundSink = null;
        if (closing != null) {
            closing.close();
        }
    }
}
