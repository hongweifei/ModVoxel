package dev.modvoxel.android.client;

import android.util.Log;

import dev.modvoxel.android.game.AndroidDemoShowcase;
import dev.modvoxel.android.game.AndroidPlayer;
import dev.modvoxel.android.game.DayNightClock;
import dev.modvoxel.android.game.PlayerState;
import dev.modvoxel.android.game.PlayerStateStore;
import dev.modvoxel.android.input.GameLoopClock;
import dev.modvoxel.android.log.AndroidModLogFactory;
import dev.modvoxel.android.mods.AndroidMods;
import dev.modvoxel.android.render.AndroidGlesBackend;
import dev.modvoxel.android.text.AndroidGlyphSource;
import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.log.ModLogFactory;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.client.command.LocalCommandService;
import dev.modvoxel.client.scene.SceneCamera;
import dev.modvoxel.client.ui.ChatModel;
import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.loader.ModContainer;
import dev.modvoxel.loader.ModSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 拥有 GL 线程上的世界/player/session 生命周期：后台运行时和资产初始化、演示/恢复状态、播放器持久性和运行时关闭。GL 资源和 UI 控件由渲染/UI 协调器在此会话准备就绪后创建。
 */
final class ClientSession {

    private final GameRenderer renderer;

    GameRuntime runtime;
    ProceduralAtlas atlas;
    BlockVisuals visuals;
    AndroidPlayer player;
    GameLoopClock clock;
    DayNightClock environmentClock;
    TextRenderer textRenderer;
    InventoryScreen inventoryScreen;
    LocalCommandService localCommands;
    ChatModel commandChat = new ChatModel();
    AndroidDemoShowcase.DemoLayout demoLayout;
    long sessionStartNanos;

    volatile boolean initializing;
    volatile boolean gameStateReady;
    volatile Throwable initFailure;
    volatile String languageOverride;

    ClientSession(GameRenderer renderer) {
        this.renderer = renderer;
    }

    void setLanguageOverride(String languageTag) {
        languageOverride = languageTag == null || languageTag.isBlank() ? null : languageTag.trim();
    }

    void startBackgroundInitialization() {
        if (initializing || gameStateReady || runtime != null || initFailure != null) {
            return;
        }
        initializing = true;
        initFailure = null;
        renderer.bench.initBackgroundStartNanos = System.nanoTime();
        Thread thread = new Thread(() -> {
            try {
                ensureGameState();
                renderer.bench.initBackgroundEndNanos = System.nanoTime();
                gameStateReady = true;
            } catch (Throwable failure) {
                initFailure = failure;
                Log.e(GameRenderer.TAG, "Background game initialization failed", failure);
            } finally {
                initializing = false;
                renderer.commands.add(renderer::onBackgroundInitComplete);
            }
        }, "ModVoxel-init");
        thread.setDaemon(true);
        thread.start();
    }

    void ensureGameState() {
        if (runtime != null) {
            return;
        }
        BenchmarkCoordinator bench = renderer.bench;
        bench.runtimeInitStartedNanos = System.nanoTime();
        RuntimeOptions options = RuntimeOptions.of(
                renderer.modsDirectory.resolveSibling(".file-mod-scan-disabled"),
                GameRenderer.DEFAULT_TICK_SEED)
                .withDimension(ResourceLocation.parse("modvoxel.base:starter"));
        List<ModSource> sources = AndroidMods.sources(
                renderer.appContext, GameRenderer.class.getClassLoader());
        ModLogFactory logFactory = new AndroidModLogFactory();
        if (!renderer.demoMode && Files.isRegularFile(renderer.saveFile)) {
            try {
                runtime = GameRuntime.load(options, renderer.saveFile, sources, logFactory);
                Log.i(GameRenderer.TAG, "Loaded world from " + renderer.saveFile);
            } catch (RuntimeException failure) {
                Log.e(GameRenderer.TAG, "Failed to load world from " + renderer.saveFile
                        + "; refusing to start a replacement world", failure);
                throw failure;
            }
        } else {
            runtime = GameRuntime.open(options, sources, logFactory);
        }
        for (ModContainer mod : runtime.mods().mods()) {
            Log.i(GameRenderer.TAG, "Mod loaded: id=" + mod.id()
                    + " version=" + mod.descriptor().version()
                    + " origin=" + mod.origin());
        }
        bench.runtimeLoadedNanos = System.nanoTime();
        Log.i(GameRenderer.TAG, "Total mods loaded: " + runtime.mods().size());
        Registry<Block> blocks = runtime.registries().registry(Registries.BLOCK);
        Registry<dev.modvoxel.api.content.EntityType> entityTypes =
                runtime.registries().registry(Registries.ENTITY_TYPE);
        Registry<Item> items = runtime.registries().registry(Registries.ITEM);
        Registry<Fluid> fluids = runtime.registries().registry(Registries.FLUID);
        var preloadWorld = runtime.world();
        AtomicReference<Throwable> spawnPreloadFailure = new AtomicReference<>();
        Thread spawnPreload = new Thread(() -> {
            try {
                preloadWorld.getBlockState(8, preloadWorld.maxYExclusive() - 1, 8);
            } catch (Throwable failure) {
                spawnPreloadFailure.set(failure);
            }
        }, "ModVoxel-spawn-preload");
        spawnPreload.setDaemon(true);
        spawnPreload.start();
        bench.atlasStartedNanos = System.nanoTime();
        atlas = ProceduralAtlas.generate(blocks, fluids, entityTypes, items);
        bench.atlasFinishedNanos = System.nanoTime();
        try {
            spawnPreload.join();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while preloading spawn chunk", interrupted);
        }
        Throwable preloadFailure = spawnPreloadFailure.get();
        if (preloadFailure != null) {
            throw new IllegalStateException("Spawn chunk preload failed", preloadFailure);
        }
        bench.playerInitStartNanos = System.nanoTime();
        visuals = new BlockVisuals(blocks, atlas, runtime.world().dimension().settings().emptyBlock());
        bench.visualsEndNanos = System.nanoTime();
        player = new AndroidPlayer(runtime.world(), runtime.events(), AndroidPlayer.HOTBAR_SIZE);
        bench.playerCtorEndNanos = System.nanoTime();
        inventoryScreen = new InventoryScreen(
                player.inventory(), runtime.recipes(), items, player.body(), runtime.registries());
        localCommands = new LocalCommandService(
                runtime.world(), player.inventory(), player.body(),
                runtime.advancements(), runtime.localProgress(), null, null, null);
        localCommands.attach(commandChat);
        runtime.setAdvancementListener(advancement -> {
            Log.i(GameRenderer.TAG, "Advancement unlocked: " + advancement.title());
            for (var reward : runtime.advancements().rewardStacks(advancement, runtime.registries())) {
                player.inventory().insert(reward);
            }
        });
        bench.playerInitEndNanos = System.nanoTime();
        if (textRenderer == null) {
            textRenderer = new TextRenderer(FontCatalog.of(new AndroidGlyphSource()));
        }
        renderer.ui.initializeForRuntime(
                runtime, player, textRenderer, languageOverride,
                renderer.gl.qualityPreset.renderDistance(), renderer.gl.backendName);
        bench.uiInitEndNanos = System.nanoTime();
        sessionStartNanos = System.nanoTime();
        if (renderer.demoMode) {
            environmentClock = new DayNightClock(DayNightClock.DEFAULT_START_TIME);
            demoLayout = AndroidDemoShowcase.populate(runtime.world(), player).orElse(null);
            if (demoLayout == null) {
                Log.w(GameRenderer.TAG, "Demo showcase: no registered liquid blocks available");
            } else {
                String applied = AndroidDemoShowcase.applyView(
                        player, demoLayout, renderer.demoView);
                Log.i(GameRenderer.TAG, "Demo showcase ready: view=" + applied
                        + " liquids=" + demoLayout.liquidIds()
                        + " feet=" + player.feetPosition()
                        + " yaw=" + player.yawDegrees()
                        + " pitch=" + player.pitchDegrees());
            }
        } else {
            PlayerStateStore.LoadResult loaded = PlayerStateStore.load(renderer.playerFile);
            if (loaded.warning() != null) {
                Log.w(GameRenderer.TAG, loaded.warning());
            }
            PlayerState persisted = loaded.state().orElse(null);
            float startTime = persisted != null ? persisted.timeOfDay()
                    : DayNightClock.DEFAULT_START_TIME;
            environmentClock = new DayNightClock(startTime);
            if (persisted != null) {
                player.restoreState(persisted);
                Log.i(GameRenderer.TAG, "Restored player state from " + renderer.playerFile
                        + ": feet=" + player.feetPosition()
                        + " yaw=" + player.yawDegrees()
                        + " pitch=" + player.pitchDegrees()
                        + " slot=" + player.selectedSlot()
                        + " fly=" + player.isFlying()
                        + " timeOfDay=" + environmentClock.baseTimeOfDay());
            } else {
                Log.i(GameRenderer.TAG, "Starting at spawn: feet=" + player.feetPosition()
                        + " eye=" + player.position()
                        + " yaw=" + player.yawDegrees()
                        + " pitch=" + player.pitchDegrees()
                        + " timeOfDay=" + environmentClock.baseTimeOfDay());
            }
        }
        clock = new GameLoopClock();
        renderer.audio.initialize();
        renderer.ui.applyUiSettings();
        bench.stateInitEndNanos = System.nanoTime();
        Log.i(GameRenderer.TAG, "Runtime ready: mods=" + runtime.mods().size()
                + " blocks=" + blocks.size()
                + " items=" + items.size()
                + " recipes=" + runtime.recipes().size()
                + " lootTables=" + runtime.registries().registry(Registries.LOOT_TABLE).size()
                + " fluids=" + runtime.registries().registry(Registries.FLUID).size()
                + " liquidAnimations=" + atlas.liquidAnimations().size()
                + " entities=" + runtime.world().entityCount()
                + " inventory=" + player.inventory().size()
                + " atlas=" + atlas.width() + "x" + atlas.height()
                + " (" + atlas.spriteIds().size() + " sprites)"
                + " hotbar=" + player.inventory().size()
                + " textPages=" + textRenderer.atlas().maxPages());
    }

    void saveWorld() {
        if (runtime == null || runtime.isClosed()) {
            return;
        }
        try {
            Path parent = renderer.saveFile.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            runtime.save(renderer.saveFile);
            Log.i(GameRenderer.TAG, "Saved world to " + renderer.saveFile
                    + " (bytes=" + Files.size(renderer.saveFile)
                    + ", tick=" + runtime.currentTick() + ")");
        } catch (IOException | RuntimeException failure) {
            Log.e(GameRenderer.TAG, "Failed to save world to " + renderer.saveFile, failure);
        }
        savePlayerState();
    }

    void savePlayerState() {
        if (player == null || environmentClock == null || runtime == null) {
            return;
        }
        try {
            PlayerState state = player.captureState(
                    environmentClock.timeOfDay(runtime.world().currentTick()));
            PlayerStateStore.save(renderer.playerFile, state);
            Log.i(GameRenderer.TAG, "Saved player state to " + renderer.playerFile
                    + " (feet=(" + state.x() + ", " + state.y() + ", " + state.z() + ")"
                    + ", yaw=" + state.yawDegrees()
                    + ", pitch=" + state.pitchDegrees()
                    + ", slot=" + state.selectedSlot()
                    + ", fly=" + state.flying()
                    + ", timeOfDay=" + state.timeOfDay() + ")");
        } catch (IOException | RuntimeException failure) {
            Log.e(GameRenderer.TAG, "Failed to save player state to " + renderer.playerFile, failure);
        }
    }

    void closeRuntime() {
        if (runtime != null) {
            try {
                runtime.close();
            } catch (RuntimeException failure) {
                Log.e(GameRenderer.TAG, "Failed to close runtime", failure);
            }
            runtime = null;
        }
    }
}
