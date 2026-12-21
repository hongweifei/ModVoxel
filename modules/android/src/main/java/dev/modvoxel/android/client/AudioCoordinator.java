package dev.modvoxel.android.client;

import android.util.Log;

import dev.modvoxel.android.audio.AndroidAudioBackend;
import dev.modvoxel.android.game.AndroidPlayer;
import dev.modvoxel.api.event.Subscription;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.audio.AmbientController;
import dev.modvoxel.client.audio.AudioEngine;
import dev.modvoxel.client.audio.GameplaySoundSink;
import dev.modvoxel.client.audio.SoundBank;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.engine.action.BlockBreakEvent;
import dev.modvoxel.engine.action.BlockPlaceEvent;
import dev.modvoxel.engine.block.BlockUseEvent;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemPickupEvent;
import dev.modvoxel.engine.fluid.FluidEnterEvent;
import dev.modvoxel.api.event.EventBus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 拥有 Android 游戏音频子系统及其事件接线。GL 线程驱动正常的初始化/更新；主机 UI 线程可以调用 {@link #pause()} 和 {@link #resume()}。
 */
final class AudioCoordinator {

    private final GameRenderer renderer;

    volatile AudioEngine audio;
    AndroidAudioBackend audioBackend;
    GameplaySoundSink soundSink;
    AmbientController ambientAudio;
    private final List<Subscription> audioSubscriptions = new ArrayList<>();
    private volatile boolean hostPaused;
    private volatile boolean enabled = true;
    private volatile boolean prewarmEnabled = false;
    private volatile boolean lowMemory = true;
    private Vec3 cachedAudioPosition;
    private float cachedAudioYaw = Float.NaN;
    private float cachedAudioPitch = Float.NaN;
    private float ambientTimer = 1.0f;
    private String cachedLiquidId = "";
    private boolean cachedInLava;
    private double lastPlayerHealth;
    private int lastRespawnCount;
    long initStartNanos;
    long initEndNanos;

    AudioCoordinator(GameRenderer renderer) {
        this.renderer = renderer;
    }

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    void setPrewarmEnabled(boolean enabled) {
        this.prewarmEnabled = enabled;
    }

    void setLowMemory(boolean lowMemory) {
        this.lowMemory = lowMemory;
    }

    void initialize() {
        initStartNanos = System.nanoTime();
        ClientSession session = renderer.session;
        AndroidPlayer player = session.player;
        soundSink = new GameplaySoundSink(null, session.runtime.world());
        if (renderer.ui.uiHost != null) {
            renderer.ui.uiHost.setSoundSink((sound, source) -> soundSink.ui(sound));
        }
        if (!enabled) {
            initEndNanos = System.nanoTime();
            Log.i(GameRenderer.TAG, "Audio disabled by launch extra (initMs="
                    + BenchmarkCoordinator.formatMillis(initEndNanos - initStartNanos) + ")");
            return;
        }
        audioBackend = new AndroidAudioBackend();
        SoundBank bank = new SoundBank(session.runtime.sounds());
        AudioEngine engine = new AudioEngine(
                bank, renderer.ui.uiSettings.audioSettings(), audioBackend, "")
                .setLowMemoryProfile(lowMemory)
                .setPrewarmEnabled(prewarmEnabled)
                .setLogger(line -> Log.i(GameRenderer.TAG, line));
        engine.setEntityResolver(id -> session.runtime.world().entity(id)
                .filter(Entity::isAlive)
                .map(Entity::position)
                .orElse(null));
        engine.start();
        if (hostPaused) {
            engine.pause();
        }
        audio = engine;
        soundSink = new GameplaySoundSink(engine, session.runtime.world());
        if (renderer.ui.uiHost != null) {
            renderer.ui.uiHost.setSoundSink((sound, source) -> soundSink.ui(sound));
        }
        ambientAudio = new AmbientController(engine);
        if (player != null) {
            lastPlayerHealth = player.body().health();
            lastRespawnCount = player.body().respawnCount();
        }
        EventBus events = session.runtime.events();
        audioSubscriptions.add(events.subscribe(BlockBreakEvent.class,
                event -> soundSink.blockBreak(event.position(), event.brokenState())));
        audioSubscriptions.add(events.subscribe(BlockPlaceEvent.class,
                event -> soundSink.blockPlace(event.position(), event.newState())));
        audioSubscriptions.add(events.subscribe(BlockUseEvent.class,
                event -> soundSink.blockUse(event.position(), event.state())));
        audioSubscriptions.add(events.subscribe(ItemPickupEvent.class, event -> {
            AndroidPlayer current = session.player;
            if (current != null && event.picker() == current.body().entity()) {
                soundSink.itemPickup(event.itemEntity().position());
            }
        }));
        audioSubscriptions.add(events.subscribe(FluidEnterEvent.class, event -> {
            AndroidPlayer current = session.player;
            if (current != null && event.entity() == current.body().entity()) {
                soundSink.fluidEnter(current.position(), event.fluid());
            }
        }));
        initEndNanos = System.nanoTime();
        Log.i(GameRenderer.TAG, "Audio ready: backend=" + audioBackend.name()
                + " rate=" + AudioEngine.SAMPLE_RATE + " voices=" + engine.settings().maxVoices()
                + " profile=" + (engine.lowMemoryProfile() ? "low-memory" : "full")
                + " cacheMaxMB=" + String.format(Locale.ROOT, "%.1f",
                        engine.bank().maxCacheBytes() / (1024.0 * 1024.0))
                + " prewarm=" + engine.isPrewarmEnabled()
                + " modSounds=" + session.runtime.sounds().size()
                + " initMs=" + BenchmarkCoordinator.formatMillis(initEndNanos - initStartNanos)
                + " (async open/prewarm)");
    }

    void update(float deltaSeconds, EnvironmentState environment, boolean underwater,
            String liquidId, boolean paused) {
        AudioEngine engine = audio;
        ClientSession session = renderer.session;
        AndroidPlayer player = session.player;
        if (engine == null || player == null) {
            return;
        }
        Vec3 position = player.position();
        float yawDegrees = player.yawDegrees();
        float pitchDegrees = player.pitchDegrees();
        if (position != cachedAudioPosition || yawDegrees != cachedAudioYaw
                || pitchDegrees != cachedAudioPitch) {
            cachedAudioPosition = position;
            cachedAudioYaw = yawDegrees;
            cachedAudioPitch = pitchDegrees;
            double yaw = Math.toRadians(yawDegrees);
            double pitch = Math.toRadians(pitchDegrees);
            double cosPitch = Math.cos(pitch);
            engine.updateListener(position.x(), position.y(), position.z(),
                    -Math.sin(yaw) * cosPitch, Math.sin(pitch), -Math.cos(yaw) * cosPitch);
        }
        GameplaySoundSink footsteps = soundSink;
        if (footsteps != null) {
            Vec3 feet = player.feetPosition();
            footsteps.updatePlayerFootsteps(feet.x(), feet.y(), feet.z(),
                    player.isOnGround(), player.isFlying(),
                    player.body().isSneaking(), player.body().isSprinting());
        }
        if (player.body().respawnCount() > lastRespawnCount) {
            lastRespawnCount = player.body().respawnCount();
            lastPlayerHealth = player.body().health();
            soundSink.death(player.position());
        } else {
            double health = player.body().health();
            if (health < lastPlayerHealth - 1.0e-4) {
                soundSink.hurt(player.position(), lastPlayerHealth - health);
            }
            lastPlayerHealth = health;
        }
        if (ambientAudio != null) {
            ambientTimer += deltaSeconds;
            if (ambientTimer >= 0.2f) {
                ambientTimer = 0.0f;
                if (!liquidId.equals(cachedLiquidId)) {
                    cachedLiquidId = liquidId;
                    cachedInLava = liquidId.toLowerCase(Locale.ROOT).contains("lava");
                }
                ambientAudio.update(0.2f, underwater, cachedInLava, environment.daylight(), paused);
            }
        }
    }

    /** 暂停主机 UI 线程的音频输出（后台活动）。 */
    void pause() {
        hostPaused = true;
        AudioEngine engine = audio;
        if (engine != null) {
            engine.pause();
        }
    }

    /** 恢复主机 UI 线程的音频输出（前台活动）。 */
    void resume() {
        hostPaused = false;
        AudioEngine engine = audio;
        if (engine != null) {
            engine.resume();
        }
    }

    void close() {
        for (Subscription subscription : audioSubscriptions) {
            subscription.unsubscribe();
        }
        audioSubscriptions.clear();
        if (ambientAudio != null) {
            ambientAudio.stopAll();
            ambientAudio = null;
        }
        AudioEngine engine = audio;
        audio = null;
        if (engine != null) {
            try {
                engine.close();
            } catch (RuntimeException failure) {
                Log.w(GameRenderer.TAG, "Error closing audio engine", failure);
            }
        }
        soundSink = new GameplaySoundSink(null,
                renderer.session.runtime == null ? null : renderer.session.runtime.world());
    }
}
