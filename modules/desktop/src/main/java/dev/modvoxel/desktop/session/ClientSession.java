package dev.modvoxel.desktop.session;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.ui.LoadingScreen;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.desktop.client.ShaderResources;
import dev.modvoxel.desktop.config.ClientOptions;
import dev.modvoxel.desktop.demo.DemoShowcase;
import dev.modvoxel.desktop.gl.GlDevice;
import dev.modvoxel.desktop.gl.GlesBackend;
import dev.modvoxel.desktop.gl.GlfwGlBackend;
import dev.modvoxel.desktop.player.PlayerController;
import dev.modvoxel.desktop.text.AwtGlyphSource;
import dev.modvoxel.desktop.vk.VulkanBackend;
import dev.modvoxel.render.BackendKind;
import dev.modvoxel.render.RenderBackend;
import dev.modvoxel.render.RenderCapabilities;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderDeviceConfig;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.SurfaceDescriptor;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * 拥有已修改的运行时、window/后端、场景渲染器、UI 界面和帧循环。所有菜单、覆盖层和 HUD 添加均由共享 {@code UiHost} 框架驱动；桌面层仅转换 GLFW 输入并将设置应用于运行时/窗口功能。
 *
 * <p>会话协作者住在这个包中并共享 {@link SessionContext}：{@link InputRouter}（游戏/UI/IME 路由），{@link SignEditorController}（模态符号编辑器），{@link WorldManager}（运行时交换和世界保存），{@link UiSession}（设置，视口，吐司），{@link ScreenRouter}（界面堆栈和命令/聊天），{@link AudioController}（引擎和事件），{@link FrameRenderer}（HUD/调试叠加和场景渲染），{@link AmbientEffects}（环境粒子），{@link CursorManager}
 * （OS 光标）和 {@link BenchmarkRecorder}/{@link ResizeSmoke}（对烟雾诊断进行基准测试和调整大小）。</p>
 */
public final class ClientSession implements AutoCloseable {

    private final SessionContext ctx;

    private ClientSession(ClientOptions options, GameRuntime runtime) {
        this.ctx = new SessionContext(Objects.requireNonNull(options, "options"));
        ctx.runtime = Objects.requireNonNull(runtime, "runtime");
        ctx.ui = new UiSession(ctx);
        ctx.world = new WorldManager(ctx);
        ctx.frames = new FrameRenderer(ctx);
        ctx.ambient = new AmbientEffects(ctx);
        ctx.cursors = new CursorManager(ctx);
        ctx.signEditor = new SignEditorController(ctx);
        ctx.audio = new AudioController(ctx);
        ctx.screens = new ScreenRouter(ctx);
        ctx.input = new InputRouter(ctx);
    }

    public static ClientSession open(ClientOptions options) {
        Objects.requireNonNull(options, "options");
        long startupStart = System.nanoTime();
        GameRuntime runtime = GameRuntime.open(
                RuntimeOptions.of(options.modsDirectory(), options.seed())
                        .withDimension(ResourceLocation.parse("modvoxel.base:starter")),
                List.of(), null);
        ClientSession session = new ClientSession(options, runtime);
        try {
            session.initialize();
            session.ctx.startupNanos = System.nanoTime() - startupStart;
            return session;
        } catch (RuntimeException | Error failure) {
            try {
                session.close();
            } catch (RuntimeException closeError) {
                failure.addSuppressed(closeError);
            }
            throw failure;
        }
    }

    private void initialize() {
        if ((ctx.options.underwater() || ctx.options.waterView()) && !ctx.options.demo()) {
            throw new IllegalArgumentException(
                    "--underwater and --water-view require --demo so a water basin exists");
        }
        Registry<Block> blocks = ctx.runtime.registries().registry(Registries.BLOCK);
        Registry<EntityType> entityTypes = ctx.runtime.registries().registry(Registries.ENTITY_TYPE);
        Registry<Item> items = ctx.runtime.registries().registry(Registries.ITEM);
        ResourceLocation emptyBlockId = ctx.runtime.world().dimension().settings().emptyBlock();
        ctx.atlas = ProceduralAtlas.generate(
                blocks, ctx.runtime.registries().registry(Registries.FLUID), entityTypes, items);
        ctx.visuals = new BlockVisuals(
                blocks, ctx.runtime.registries().registry(Registries.FLUID), ctx.atlas, emptyBlockId);
        ctx.ui.prepareSettings();
        int launchWidth = ctx.uiSettings.resolutionWidth();
        int launchHeight = ctx.uiSettings.resolutionHeight();
        ctx.backend = switch (ctx.options.backend()) {
            case OPENGL -> {
                GlfwGlBackend gl = GlfwGlBackend.open("ModVoxel", launchWidth, launchHeight);
                ctx.window = gl.window();
                yield gl;
            }
            case OPENGL_ES -> {
                GlesBackend gles = GlesBackend.open("ModVoxel", launchWidth, launchHeight);
                ctx.window = gles.window();
                yield gles;
            }
            case VULKAN -> {
                VulkanBackend vulkan = VulkanBackend.open("ModVoxel", launchWidth, launchHeight);
                ctx.window = vulkan.window();
                yield vulkan;
            }
        };
        ctx.device = ctx.backend.createDevice(new RenderDeviceConfig("ModVoxel", false, 2));
        ctx.window.setImeDebug(ctx.options.imeDebug());
        ctx.surface = ctx.device.createSurface(new SurfaceDescriptor(
                "ModVoxel", launchWidth, launchHeight, ctx.uiSettings.vsync(), true, true));
        if (ctx.options.backend() != BackendKind.VULKAN) {
            ctx.window.setVsync(ctx.uiSettings.vsync());
        }
        ctx.world.initializeDerivedState();
        ctx.debugOverlay = ctx.options.screen() == ClientOptions.ScreenOption.DEBUG;
        if (ctx.options.frames() > 0) {
            // 自动运行 framecap（包括烟雾截图）就像窗口是
            // 单击以便执行定位/选择覆盖；互动会话保持
            // 释放光标直到用户单击。菜单启动界面再次释放。
            ctx.window.captureCursor(true);
            ctx.returnCapture = true;
        }
        if (ctx.options.demo()) {
            ctx.world.demoLayout(DemoShowcase.populate(ctx.runtime.world(), ctx.atlas, ctx.player));
        }
        ctx.chunks = new ChunkRenderer(
                ctx.device, ctx.runtime.world(), ctx.visuals, ctx.uiSettings.renderDistance(), true);
        DemoShowcase.DemoLayout demoLayout = ctx.world.demoLayout();
        if (demoLayout != null) {
            if ((ctx.options.underwater() || ctx.options.waterView()) && demoLayout.underwaterFeet() == null) {
                throw new IllegalArgumentException(
                        "--underwater/--water-view require a registered liquid block for the demo basin");
            }
            if (ctx.options.underwater()) {
                ctx.player.body().teleport(demoLayout.underwaterFeet());
                ctx.player.body().setYawDegrees(0.0f);
                ctx.player.body().setPitchDegrees(18.0f);
            } else if (ctx.options.waterView()) {
                ctx.player.body().teleport(demoLayout.aboveWaterFeet());
                ctx.player.body().setYawDegrees(demoLayout.aboveWaterYaw());
                ctx.player.body().setPitchDegrees(demoLayout.aboveWaterPitch());
            }
            ctx.ambient.prewarm();
        }
        ctx.textRenderer = new dev.modvoxel.client.ui.TextRenderer(
                FontCatalog.of(AwtGlyphSource.createDefault()));
        ctx.sceneRenderer = new dev.modvoxel.client.render.SceneRenderer(
                ctx.device, ctx.surface, ctx.atlas, ShaderResources.sceneShaders(ctx.options.backend()),
                ctx.textRenderer);
        RenderCapabilities capabilities = ctx.device.capabilities();
        ctx.rendererDescription = ctx.device instanceof GlDevice glDevice
                ? glDevice.versionDescription()
                : capabilities.adapterName();
        ctx.ui.initUi();
        ctx.audio.init();
        ctx.screens.openStartupScreen();
        ctx.window.requestStartupActivation();
        System.out.printf(
                "ModVoxel desktop client: backend=%s renderer=%s adapter=%s maxTexture=%d framesInFlight=%d mods=%d"
                        + " window=%dx%d renderDistance=%d atlas=%dx%d (%d sprites) screen=%s%n",
                ctx.options.backend(),
                ctx.rendererDescription,
                capabilities.adapterName(),
                capabilities.maxTextureSize(),
                capabilities.maxFramesInFlight(),
                ctx.runtime.mods().size(),
                ctx.window.framebufferWidth(),
                ctx.window.framebufferHeight(),
                ctx.chunks.renderDistance(),
                ctx.atlas.width(),
                ctx.atlas.height(),
                ctx.atlas.spriteIds().size(),
                ctx.options.screen());
        System.out.printf(
                "Spawn eye=(%.2f, %.2f, %.2f) feet=(%.2f, %.2f, %.2f) yaw=%.1f pitch=%.1f hotbar=%d"
                        + " inventory=%d fly=%s timeOfDay=%.3f entities=%d%n",
                ctx.player.position().x(),
                ctx.player.position().y(),
                ctx.player.position().z(),
                ctx.player.feetPosition().x(),
                ctx.player.feetPosition().y(),
                ctx.player.feetPosition().z(),
                ctx.player.yawDegrees(),
                ctx.player.pitchDegrees(),
                PlayerController.HOTBAR_SIZE,
                ctx.player.inventory().size(),
                ctx.player.isFlying(),
                ctx.options.timeOfDay(),
                ctx.runtime.world().entityCount());
        System.out.flush();
    }

    public int run() {
        if (ctx.closed) {
            throw new IllegalStateException("Client session is closed");
        }
        int rendered = 0;
        boolean screenshotWritten = false;
        int resizeScreenshots = 0;
        long startNanos = System.nanoTime();
        long lastNanos = startNanos;
        Path screenshot = ctx.options.screenshot();
        BenchmarkRecorder benchmark = new BenchmarkRecorder(ctx);
        ResizeSmoke resizeSmoke = new ResizeSmoke(ctx);
        while (true) {
            long frameStart = System.nanoTime();
            boolean measuring = benchmark.measuring();
            ctx.window.pollEvents();
            if (measuring) {
                benchmark.addPoll(System.nanoTime() - frameStart);
            }
            boolean closing = ctx.window.shouldClose();
            if (closing) {
                if (screenshot != null && !screenshotWritten && rendered > 0
                        && ctx.window.framebufferWidth() > 0 && ctx.window.framebufferHeight() > 0) {
                    ctx.frames.renderFrame(true, screenshot);
                    rendered++;
                    screenshotWritten = true;
                }
                break;
            }
            if (ctx.options.frames() > 0 && rendered >= ctx.options.frames()) {
                break;
            }
            int resizeStage = -1;
            int resizeFrameInStage = 0;
            if (resizeSmoke.enabled()) {
                resizeStage = resizeSmoke.stageForFrame(rendered);
                resizeFrameInStage = resizeSmoke.frameInStage(rendered);
                if (resizeFrameInStage == 0) {
                    resizeSmoke.applyStage(resizeStage);
                }
            }
            if (ctx.window.framebufferWidth() <= 0 || ctx.window.framebufferHeight() <= 0) {
                try {
                    Thread.sleep(10L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new RenderException("Interrupted while the window is minimized", interrupted);
                }
                continue;
            }
            long now = System.nanoTime();
            double elapsedMillis = (now - lastNanos) / 1_000_000.0;
            float deltaSeconds = (float) Math.min(0.1, Math.max(0.0, elapsedMillis / 1000.0));
            lastNanos = now;
            ctx.frames.updateSmoothedFrame(elapsedMillis, rendered);

            long phaseStart = benchmark.beginPhase();
            synchronized (ctx.runtime.world()) {
                ctx.input.handleInput(deltaSeconds);
            }
            ctx.uiHost.update(deltaSeconds);
            ctx.ui.updateUiTextFocus();
            if (ctx.returnCapture && ctx.uiHost.topScreen() == null && !ctx.signEditor.active()) {
                ctx.returnCapture = false;
                ctx.window.captureCursor(true);
                ctx.player.resetTargeting();
            }
            ctx.cursors.updateCursorShape();
            if (ctx.window.shouldClose()) {
                continue;
            }
            if (ctx.window.framebufferWidth() != ctx.uiHost.viewport().framebufferWidth()
                    || ctx.window.framebufferHeight() != ctx.uiHost.viewport().framebufferHeight()) {
                ctx.ui.updateViewport();
            }
            if (ctx.options.demo() && !ctx.world.demoDebrisBroken() && ctx.world.demoLayout() != null
                    && ctx.world.demoLayout().debrisTarget() != null) {
                int triggerFrame = ctx.options.frames() > 0 ? Math.max(0, ctx.options.frames() - 20) : 5;
                if (rendered == triggerFrame) {
                    ctx.world.performDemoDebrisBreak();
                }
            }
            phaseStart = benchmark.endPhase(phaseStart, BenchmarkRecorder.Phase.UI);
            if (!ctx.ui.isWorldPaused()) {
                // 修复了 20 个 TPS 模拟时钟，与渲染帧速率分离。
                ctx.tickAccumulator += deltaSeconds;
                int ticks = 0;
                while (ctx.tickAccumulator >= 0.05 && ticks < 4) {
                    ctx.tickAccumulator -= 0.05;
                    ticks++;
                    synchronized (ctx.runtime.world()) {
                        ctx.runtime.tick();
                    }
                }
                if (ctx.tickAccumulator > 0.25) {
                    ctx.tickAccumulator = 0.25;
                }
            }
            phaseStart = benchmark.endPhase(phaseStart, BenchmarkRecorder.Phase.TICK);
            if (!ctx.ui.isWorldPaused()) {
                synchronized (ctx.runtime.world()) {
                    ctx.particles.update(deltaSeconds, ctx.ambient.collider());
                }
                ctx.ambient.emit(deltaSeconds);
            }
            phaseStart = benchmark.endPhase(phaseStart, BenchmarkRecorder.Phase.EFFECTS);
            ctx.audio.update(deltaSeconds);
            benchmark.endPhase(phaseStart, BenchmarkRecorder.Phase.AUDIO);
            if (ctx.uiHost.topScreen() instanceof LoadingScreen loading) {
                loading.rebuild();
            }
            boolean manualCapture = ctx.ui.manualScreenshotPending;
            boolean lastFrame = ctx.options.frames() > 0 && rendered == ctx.options.frames() - 1;
            boolean resizeCapture = resizeSmoke.enabled() && screenshot != null
                    && resizeFrameInStage == ResizeSmoke.STAGE_FRAMES - 1;
            boolean optionCapture = lastFrame && screenshot != null && !resizeSmoke.enabled();
            boolean capture = optionCapture || manualCapture || resizeCapture;
            Path capturePath;
            if (resizeCapture) {
                capturePath = ResizeSmoke.screenshotPath(screenshot, resizeStage,
                        ctx.window.framebufferWidth(), ctx.window.framebufferHeight());
            } else {
                capturePath = optionCapture ? screenshot : ctx.ui.manualScreenshotPath;
            }
            long uploadBefore = measuring ? ctx.chunks.uploadNanos() : 0L;
            long uploadCountBefore = measuring ? ctx.chunks.uploadCount() : 0L;
            long renderStart = System.nanoTime();
            ctx.frames.renderFrame(capture, capture ? capturePath : null);
            long renderEnd = System.nanoTime();
            if (rendered == 0) {
                ctx.window.confirmFirstFramePresented();
            }
            if (measuring) {
                benchmark.addRender(renderEnd - renderStart,
                        ctx.chunks.uploadNanos() - uploadBefore,
                        ctx.chunks.uploadCount() - uploadCountBefore);
            }
            if (manualCapture && !optionCapture && !resizeCapture) {
                ctx.ui.manualScreenshotPending = false;
            }
            if (optionCapture) {
                screenshotWritten = true;
            }
            if (resizeCapture) {
                screenshotWritten = true;
                resizeScreenshots++;
                resizeSmoke.logScreenshot(resizeStage, capturePath);
            }
            rendered++;
            ctx.frames.frameRendered(rendered);
            long frameEnd = System.nanoTime();
            benchmark.recordFrame(rendered, frameStart, frameEnd, renderEnd - renderStart);
        }
        long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000L;
        System.out.printf(
                "Rendered %d frames in %d ms; chunks=%d meshes=%d visibleChunks=%d visibleTriangles=%d"
                        + " uploads=%d meshTimeMs=%.1f breaks=%d places=%d particles=%d%s%n",
                rendered,
                elapsedMillis,
                ctx.chunks.chunkCount(),
                ctx.chunks.meshCount(),
                ctx.chunks.visibleChunkCount(),
                ctx.chunks.visibleTriangles(),
                ctx.chunks.uploadCount(),
                ctx.chunks.meshNanos() / 1_000_000.0,
                ctx.player.breakCount(),
                ctx.player.placeCount(),
                ctx.particles.count(),
                screenshot == null
                        ? ""
                        : (screenshotWritten ? " screenshot=" + screenshot.toAbsolutePath() : " screenshot=NOT_WRITTEN"));
        if (resizeSmoke.enabled()) {
            resizeSmoke.verifyAndPrint(screenshot, resizeScreenshots);
        }
        if (benchmark.enabled()) {
            benchmark.printSummary(rendered);
        }
        System.out.flush();
        if (screenshot != null && !screenshotWritten && ctx.options.frames() > 0) {
            throw new RenderException("Screenshot was not captured; no frame was rendered");
        }
        return rendered;
    }

    public RenderBackend backend() {
        return ctx.backend;
    }

    public RenderDevice device() {
        return ctx.device;
    }

    @Override
    public void close() {
        if (ctx.closed) {
            return;
        }
        ctx.closed = true;
        RuntimeException failure = null;
        if (ctx.window != null) {
            ctx.window.setResizeListener(null);
        }
        ctx.ui.persistSettings();
        failure = closeStep(ctx.audio, failure);
        ctx.audio = null;
        if (ctx.inventoryScreen != null) {
            try {
                ctx.inventoryScreen.returnCursorToInventory();
            } catch (RuntimeException error) {
                failure = error;
            }
        }
        ctx.cursors.destroyCursors();
        failure = closeStep(ctx.chunks, failure);
        failure = closeStep(ctx.sceneRenderer, failure);
        failure = closeStep(ctx.surface, failure);
        failure = closeStep(ctx.device, failure);
        failure = closeStep(ctx.backend, failure);
        failure = closeStep(ctx.runtime, failure);
        ctx.sceneRenderer = null;
        ctx.chunks = null;
        ctx.surface = null;
        ctx.device = null;
        ctx.backend = null;
        ctx.window = null;
        ctx.runtime = null;
        if (failure != null) {
            throw failure;
        }
    }

    private static RuntimeException closeStep(AutoCloseable resource, RuntimeException failure) {
        if (resource == null) {
            return failure;
        }
        try {
            resource.close();
        } catch (Exception error) {
            RuntimeException wrapped = error instanceof RuntimeException runtime
                    ? runtime
                    : new RenderException("Failed to close client resource", error);
            if (failure == null) {
                return wrapped;
            }
            failure.addSuppressed(wrapped);
        }
        return failure;
    }
}
