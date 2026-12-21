package dev.modvoxel.client.render;

import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.LiquidAnimationClock;
import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.client.scene.LiquidViewState;
import dev.modvoxel.client.scene.SceneCamera;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.scene.UnderwaterState;
import dev.modvoxel.client.scene.UnderwaterStateTracker;
import dev.modvoxel.client.text.TextMeshBuilder;
import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.client.ui.UiCanvas;
import dev.modvoxel.client.ui.UiMesh;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.HudBuilder;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.world.VoxelMesher;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderException;
import dev.modvoxel.render.RenderFrame;
import dev.modvoxel.render.RenderSurface;
import dev.modvoxel.render.math.Mat4;
import dev.modvoxel.render.mesh.MeshBuffer;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.mesh.VertexLayout;
import dev.modvoxel.render.pipeline.BlendMode;
import dev.modvoxel.render.pipeline.CullMode;
import dev.modvoxel.render.pipeline.DepthMode;
import dev.modvoxel.render.pipeline.PipelineDescriptor;
import dev.modvoxel.render.pipeline.RenderPipeline;
import dev.modvoxel.render.scene.Camera;
import dev.modvoxel.render.scene.Frustum;
import dev.modvoxel.render.texture.Texture;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * 平台中立场景渲染器驾驶地形、实体、半透明几何体以及 HUD 通过 {@link ClientRenderDevice} 及其 {@link RenderSurface}。GPU 资源生命周期、每槽位网格池、覆盖缓存和分析实时集中在协作者中；该类编排一个帧并保留面向平台的公众 API。
 */
public final class SceneRenderer implements AutoCloseable {

    private final RenderSurface surface;
    private final ClientRenderDevice clientDevice;
    private final ProceduralAtlas cpuAtlas;
    private final TextRenderer textRenderer;
    private final SceneGpuResources gpu;
    private final SceneMeshPools pools;
    private final SceneOverlayCache overlayCache;
    private final SceneProfiler profiler = new SceneProfiler();
    private final EntityMeshBuilder entityMeshBuilder = new EntityMeshBuilder();
    private final OverlayMeshBuilder overlayMeshBuilder = new OverlayMeshBuilder();
    private final ParticleMeshBuilder particleMeshBuilder = new ParticleMeshBuilder();
    private final HudBuilder.Frame hudFrame = new HudBuilder.Frame();
    private final UnderwaterStateTracker underwaterTracker = new UnderwaterStateTracker();
    private final Frustum frustum = new Frustum();
    private final ProceduralAtlas.LiquidAtlas liquidAtlas;
    private final LiquidMaterialTable liquidMaterials;
    private long entityMeshGeneration;
    private SceneCamera cachedSceneCamera;
    private float cachedAspect;
    private float cachedFar;
    private Camera cachedCamera;
    private Mat4 cachedViewProjection;
    private boolean closed;

    /**
     * 上传图集并为提供的着色器源编译地形/HUD 管线。
     *
     * @param device 设备实现 {@link ClientRenderDevice}
     * @param surface 美观的表面；对于 Vulkan 它必须在创建管线之前存在
     * @param atlas CPU 程序图集作为地形上传一次纹理图集
     * @param shaders 平台着色器地形来源和 HUD 管线
     */
    public SceneRenderer(
            RenderDevice device,
            RenderSurface surface,
            ProceduralAtlas atlas,
            SceneShaders shaders) {
        this(device, surface, atlas, shaders, null);
    }

    /**
     * 具有共享 Unicode 文本渲染器的完整构造函数。当存在 {@code textRenderer} 和文本着色器阶段时，UI 覆盖层可以发出纹理文本网格，并且渲染器保持上传的 R8 字体图集页面。
     */
    public SceneRenderer(
            RenderDevice device,
            RenderSurface surface,
            ProceduralAtlas atlas,
            SceneShaders shaders,
            TextRenderer textRenderer) {
        Objects.requireNonNull(device, "device");
        this.surface = Objects.requireNonNull(surface, "surface");
        this.cpuAtlas = Objects.requireNonNull(atlas, "atlas");
        Objects.requireNonNull(shaders, "shaders");
        if (!(device instanceof ClientRenderDevice client)) {
            throw new RenderException("Render device does not support client scene rendering");
        }
        this.clientDevice = client;
        this.textRenderer = textRenderer;
        SceneGpuResources createdGpu = null;
        SceneMeshPools createdPools = null;
        try {
            createdGpu = new SceneGpuResources(device, atlas, shaders, textRenderer);
            int slots = device.capabilities().maxFramesInFlight();
            int maxTextPages = textRenderer == null ? 0 : textRenderer.atlas().maxPages();
            createdPools = new SceneMeshPools(device, slots, maxTextPages);
        } catch (RuntimeException | Error failure) {
            if (createdPools != null) {
                closeSuppressing(createdPools, failure);
            }
            if (createdGpu != null) {
                closeSuppressing(createdGpu, failure);
            }
            throw failure;
        }
        this.gpu = createdGpu;
        this.pools = createdPools;
        this.overlayCache = new SceneOverlayCache(createdPools.slots());
        this.liquidAtlas = cpuAtlas.liquidAtlas().orElse(null);
        this.liquidMaterials = cpuAtlas.liquidMaterialTable();
    }

    /** 半透明地形管线描述符；背面剔除由地形着色器按水下状态执行，以兼容水下观察水面。 */
    public static PipelineDescriptor translucentTerrainDescriptor() {
        return new PipelineDescriptor(
                "terrain-translucent",
                VoxelMesher.LAYOUT,
                PrimitiveTopology.TRIANGLES,
                CullMode.NONE,
                DepthMode.LESS_OR_EQUAL,
                false,
                BlendMode.ALPHA);
    }

    private static void closeSuppressing(AutoCloseable resource, Throwable failure) {
        try {
            resource.close();
        } catch (Exception closeError) {
            failure.addSuppressed(closeError);
        }
    }

    /**
     * 渲染一个帧地形、半透明几何体和 HUD 并呈现它。
     *
     * @param state 由平台输入层构建的不可变相机和热栏状态
     * @param chunks 区块网格缓存/网格更新和绘制
     * @param captureScreenshot 当 true 时，后端捕获帧到 {@code screenshotPath}
     * 在演示之前；PNG 编码是后端的责任
     * @param screenshotPath 当 {@code captureScreenshot} 为 true 时需要可空输出路径
     */
    public void render(
            SceneState state,
            ChunkRenderer chunks,
            boolean captureScreenshot,
            Path screenshotPath) {
        render(state, chunks, captureScreenshot, screenshotPath, EnvironmentState.DAY);
    }

    /**
     * 渲染 1 个帧地形、实体、半透明几何体、天空体和 HUD，并使用提供的白天/夜间环境进行呈现。
     */
    public void render(
            SceneState state,
            ChunkRenderer chunks,
            boolean captureScreenshot,
            Path screenshotPath,
            EnvironmentState environment) {
        render(state, chunks, captureScreenshot, screenshotPath, environment, SceneOverlay.NONE);
    }

    /**
     * 渲染地形、实体、裂缝/选择/粒子叠加、UI 叠加和 HUD，然后呈现或捕获帧。
     */
    public void render(
            SceneState state,
            ChunkRenderer chunks,
            boolean captureScreenshot,
            Path screenshotPath,
            EnvironmentState environment,
            SceneOverlay overlay) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(chunks, "chunks");
        Objects.requireNonNull(environment, "environment");
        Objects.requireNonNull(overlay, "overlay");
        if (closed) {
            throw new IllegalStateException("SceneRenderer is closed");
        }
        boolean profiling = profiler.enabled();
        long profileStart = profiling ? System.nanoTime() : 0L;
        long phaseStart = profileStart;
        RenderFrame frame = surface.acquireFrame();
        if (profiling) {
            long now = System.nanoTime();
            profiler.addAcquire(now - phaseStart);
            phaseStart = now;
        }
        try (frame) {
            int width = frame.width();
            int height = frame.height();
            if (width <= 0 || height <= 0) {
                return;
            }
            RenderPipeline terrainOpaque = gpu.terrainOpaque();
            RenderPipeline terrainTranslucent = gpu.terrainTranslucent();
            RenderPipeline hudPipeline = gpu.hudPipeline();
            RenderPipeline overlayPipeline = gpu.overlayPipeline();
            RenderPipeline textPipeline = gpu.textPipeline();
            Texture atlasTexture = gpu.atlasTexture();
            float aspect = width / (float) height;
            float far = chunks.renderDistance() * 16.0f + 24.0f;
            SceneCamera sceneCamera = state.camera();
            Camera camera;
            Mat4 viewProjection;
            if (cachedCamera != null && sceneCamera.equals(cachedSceneCamera)
                    && aspect == cachedAspect && far == cachedFar) {
                camera = cachedCamera;
                viewProjection = cachedViewProjection;
            } else {
                camera = sceneCamera.toCamera(aspect, far);
                viewProjection = camera.viewProjection(aspect);
                cachedSceneCamera = sceneCamera;
                cachedAspect = aspect;
                cachedFar = far;
                cachedCamera = camera;
                cachedViewProjection = viewProjection;
                frustum.updateFromViewProjection(viewProjection);
            }
            chunks.update(camera.position(), frustum);
            if (profiling) {
                long now = System.nanoTime();
                profiler.addChunkUpdate(now - phaseStart);
                phaseStart = now;
            }
            int slot = Math.floorMod(frame.index(), pools.slots());
            if (entityMeshBuilder.updateRaw(
                    chunks.world(), cpuAtlas, camera.position(), EntityMeshBuilder.DEFAULT_MAX_DISTANCE)) {
                entityMeshGeneration++;
            }
            VertexLayout entityLayout = VoxelMesher.LAYOUT;
            MeshBuffer entityOpaque = pools.updateRaw(
                    pools.entityOpaqueBuffers(), pools.entityOpaqueSignatures(), slot, entityLayout,
                    entityMeshBuilder.opaqueVertexDataUnsafe(), entityMeshBuilder.opaqueVertexCount(),
                    entityMeshBuilder.opaqueIndexDataUnsafe(), entityMeshBuilder.opaqueIndexCount(),
                    entityMeshGeneration);
            MeshBuffer entityTranslucent = pools.updateRaw(
                    pools.entityTranslucentBuffers(), pools.entityTranslucentSignatures(), slot, entityLayout,
                    entityMeshBuilder.translucentVertexDataUnsafe(), entityMeshBuilder.translucentVertexCount(),
                    entityMeshBuilder.translucentIndexDataUnsafe(), entityMeshBuilder.translucentIndexCount(),
                    entityMeshGeneration);
            MeshBuffer crackBuffer = null;
            if (overlay.target() != null && overlay.target().breakProgress() > 0.0f) {
                MeshData crackData = TargetOverlayMeshBuilder.buildCrack(cpuAtlas, overlay.target());
                crackBuffer = pools.updateRaw(
                        pools.crackBuffers(), pools.crackSignatures(), slot, entityLayout,
                        crackData.vertexDataUnsafe(), crackData.vertexCount(),
                        crackData.indexDataUnsafe(), crackData.indexCount(),
                        SceneMeshPools.contentSignature(entityLayout, crackData.vertexDataUnsafe(),
                                crackData.vertexCount(), crackData.indexDataUnsafe(), crackData.indexCount()));
            }
            MeshBuffer overlayBuffer = null;
            if (overlayPipeline != null && overlay.target() != null) {
                overlayMeshBuilder.update(width, height, viewProjection, overlay.target());
                overlayBuffer = pools.updateRaw(
                        pools.overlayBuffers(), pools.overlaySignatures(), slot, OverlayMeshBuilder.LAYOUT,
                        overlayMeshBuilder.vertexDataUnsafe(), overlayMeshBuilder.vertexCount(),
                        overlayMeshBuilder.indexDataUnsafe(), overlayMeshBuilder.indexCount(),
                        SceneMeshPools.contentSignature(OverlayMeshBuilder.LAYOUT,
                                overlayMeshBuilder.vertexDataUnsafe(), overlayMeshBuilder.vertexCount(),
                                overlayMeshBuilder.indexDataUnsafe(), overlayMeshBuilder.indexCount()));
            }
            particleMeshBuilder.update(camera, overlay.particles(), cpuAtlas);
            MeshBuffer particleBuffer = pools.updateRaw(
                    pools.particleBuffers(), pools.particleSignatures(), slot, entityLayout,
                    particleMeshBuilder.vertexDataUnsafe(), particleMeshBuilder.vertexCount(),
                    particleMeshBuilder.indexDataUnsafe(), particleMeshBuilder.indexCount(),
                    SceneMeshPools.contentSignature(entityLayout, particleMeshBuilder.vertexDataUnsafe(),
                            particleMeshBuilder.vertexCount(), particleMeshBuilder.indexDataUnsafe(),
                            particleMeshBuilder.indexCount()));
            LiquidViewState liquidView = chunks.liquidView(camera.position());
            float surfaceOffset = underwaterTracker.latched() && !liquidView.submerged()
                    ? chunks.liquidSurfaceOffset(camera.position(), underwaterTracker.exitAboveMargin())
                    : Float.NaN;
            UnderwaterState underwater = underwaterTracker.update(environment, liquidView, surfaceOffset);
            hudFrame.updateSky(width, height, environment, camera, underwater, viewProjection);
            MeshBuffer skyBuffer = pools.updateRaw(
                    pools.skyBuffers(), pools.skySignatures(), slot, HudBuilder.LAYOUT,
                    hudFrame.skyVertexDataUnsafe(), hudFrame.skyVertexCount(),
                    hudFrame.skyIndexDataUnsafe(), hudFrame.skyIndexCount(), hudFrame.skySignature());
            hudFrame.updateHud(width, height, state, underwater);
            MeshBuffer hudBuffer = pools.updateRaw(
                    pools.hudBuffers(), pools.hudSignatures(), slot, HudBuilder.LAYOUT,
                    hudFrame.vertexDataUnsafe(), hudFrame.vertexCount(),
                    hudFrame.indexDataUnsafe(), hudFrame.indexCount(), hudFrame.signature());
            if (profiling) {
                long now = System.nanoTime();
                profiler.addScenePrep(now - phaseStart);
                phaseStart = now;
            }

            HudOverlaySource overlaySource = overlay.hudOverlay();
            boolean overlayCacheable = overlaySource != null && overlaySource != HudOverlaySource.NONE
                    && overlaySource.isStatic();
            long overlayVersion = overlayCacheable ? overlaySource.version() : Long.MIN_VALUE;
            if (overlayVersion == HudOverlaySource.DYNAMIC_VERSION) {
                overlayCacheable = false;
                overlayVersion = Long.MIN_VALUE;
            }
            overlayCache.prepareVersion(overlayCacheable, overlayVersion, width, height);
            MeshBuffer hudOverlayBuffer = null;
            UiMesh uiMesh = null;
            UiCanvas paintedCanvas = null;
            boolean paintedOverlay = false;
            boolean overlayCacheHit = false;
            long overlayTextPageMask = 0L;
            int textPageLimit = 0;
            if (overlaySource != null && overlaySource != HudOverlaySource.NONE) {
                if (overlayCacheable && overlayCache.hasCached(slot, overlayVersion)) {
                    overlayCacheHit = true;
                    paintedOverlay = true;
                    SceneOverlayCache.CachedOverlay cached = overlayCache.cached(slot);
                    hudOverlayBuffer = cached.buffer();
                    textPageLimit = cached.textPageLimit();
                    overlayTextPageMask = cached.textPageMask();
                } else {
                    paintedCanvas = overlayCache.canvas(width, height);
                    if (textPipeline != null && textRenderer != null) {
                        textRenderer.beginFrame();
                        try {
                            paintedOverlay = overlaySource.paintInto(paintedCanvas, cpuAtlas, textRenderer);
                            if (!paintedOverlay) {
                                uiMesh = overlaySource.buildUi(width, height, cpuAtlas, textRenderer);
                            }
                        } finally {
                            textRenderer.endFrame();
                        }
                    } else {
                        paintedOverlay = overlaySource.paintInto(paintedCanvas, cpuAtlas, null);
                        if (!paintedOverlay) {
                            uiMesh = overlaySource.buildUi(width, height, cpuAtlas, null);
                        }
                    }
                    if (paintedOverlay) {
                        hudOverlayBuffer = pools.updateRaw(
                                pools.hudOverlayBuffers(), pools.hudOverlaySignatures(), slot, UiCanvas.LAYOUT,
                                paintedCanvas.vertexDataUnsafe(), paintedCanvas.vertexCount(),
                                paintedCanvas.indexDataUnsafe(), paintedCanvas.indexCount(),
                                SceneMeshPools.contentSignature(UiCanvas.LAYOUT,
                                        paintedCanvas.vertexDataUnsafe(), paintedCanvas.vertexCount(),
                                        paintedCanvas.indexDataUnsafe(), paintedCanvas.indexCount()));
                        textPageLimit = paintedCanvas.textBuilderCount();
                    } else if (uiMesh != null && uiMesh.solid() != null && uiMesh.solid().indexCount() > 0) {
                        MeshData solid = uiMesh.solid();
                        hudOverlayBuffer = pools.updateRaw(
                                pools.hudOverlayBuffers(), pools.hudOverlaySignatures(), slot, UiCanvas.LAYOUT,
                                solid.vertexDataUnsafe(), solid.vertexCount(),
                                solid.indexDataUnsafe(), solid.indexCount(),
                                SceneMeshPools.contentSignature(UiCanvas.LAYOUT, solid.vertexDataUnsafe(),
                                        solid.vertexCount(), solid.indexDataUnsafe(), solid.indexCount()));
                    }
                }
            }
            if (textPipeline != null && textRenderer != null) {
                gpu.syncFontAtlas();
            }
            List<UiMesh.TextPage> textPages = uiMesh == null ? null : uiMesh.textPages();
            if (paintedOverlay && textPipeline != null) {
                if (!overlayCacheHit) {
                    MeshBuffer[] textPool = pools.textBuffers(slot);
                    long[] textSigs = pools.textSignatures(slot);
                    long pageMask = 0L;
                    for (int page = 0; page < textPageLimit && page < textPool.length; page++) {
                        TextMeshBuilder builder = paintedCanvas.textBuilderOrNull(page);
                        if (builder == null || builder.indexCount() == 0) {
                            continue;
                        }
                        pools.updateRaw(textPool, textSigs, page, TextMeshBuilder.LAYOUT,
                                builder.vertexDataUnsafe(), builder.vertexCount(),
                                builder.indexDataUnsafe(), builder.indexCount(),
                                SceneMeshPools.contentSignature(TextMeshBuilder.LAYOUT,
                                        builder.vertexDataUnsafe(), builder.vertexCount(),
                                        builder.indexDataUnsafe(), builder.indexCount()));
                        pageMask |= 1L << page;
                    }
                    overlayTextPageMask = pageMask;
                }
            } else if (textPages != null && textPipeline != null) {
                MeshBuffer[] textPool = pools.textBuffers(slot);
                long[] textSigs = pools.textSignatures(slot);
                for (int index = 0; index < textPages.size(); index++) {
                    UiMesh.TextPage page = textPages.get(index);
                    if (page.page() >= textPool.length) {
                        continue;
                    }
                    MeshData mesh = page.mesh();
                    pools.updateRaw(textPool, textSigs, page.page(), TextMeshBuilder.LAYOUT,
                            mesh.vertexDataUnsafe(), mesh.vertexCount(),
                            mesh.indexDataUnsafe(), mesh.indexCount(),
                            SceneMeshPools.contentSignature(TextMeshBuilder.LAYOUT,
                                    mesh.vertexDataUnsafe(), mesh.vertexCount(),
                                    mesh.indexDataUnsafe(), mesh.indexCount()));
                }
            }
            if (paintedOverlay && overlayCacheable && !overlayCacheHit) {
                overlayCache.store(slot, overlayVersion, hudOverlayBuffer, textPageLimit, overlayTextPageMask);
            }
            if (profiling) {
                long now = System.nanoTime();
                profiler.addUiOverlay(now - phaseStart);
                phaseStart = now;
            }

            ClientRenderDevice.FrameSession session = clientDevice.beginFrame(frame, width, height);
            EnvironmentState.Color skyColor = environment.skyColor();
            float clearRed = skyColor.red();
            float clearGreen = skyColor.green();
            float clearBlue = skyColor.blue();
            if (underwater.underwater()) {
                float blend = underwater.strength();
                EnvironmentState.Color fogColor = underwater.fogColor();
                clearRed += (fogColor.red() - clearRed) * blend;
                clearGreen += (fogColor.green() - clearGreen) * blend;
                clearBlue += (fogColor.blue() - clearBlue) * blend;
            }
            session.setEnvironment(environment);
            session.setUnderwater(underwater);
            session.setLiquidMaterials(liquidMaterials);
            float animationTime = LiquidAnimationClock.timeSeconds(frame.index());
            if (liquidAtlas != null) {
                session.setWaterAnimation(
                        animationTime,
                        liquidAtlas.originU(),
                        liquidAtlas.originV(),
                        liquidAtlas.tileU(),
                        liquidAtlas.tileV(),
                        liquidAtlas.frameCount());
            } else {
                session.setWaterAnimation(animationTime, 0.0f, 0.0f, 0.0f, 0.0f, 0);
            }
            session.clear(clearRed, clearGreen, clearBlue);
            float fogStart = far * underwater.fogStartFraction();
            float fogEnd = far * underwater.fogEndFraction();
            float eyeX = (float) camera.position().x();
            float eyeY = (float) camera.position().y();
            float eyeZ = (float) camera.position().z();
            if (skyBuffer != null) {
                session.drawWorldPass(
                        skyBuffer, hudPipeline, terrainTranslucent, atlasTexture,
                        viewProjection, eyeX, eyeY, eyeZ, fogStart, fogEnd);
            }
            session.beginTerrain(
                    viewProjection,
                    eyeX,
                    eyeY,
                    eyeZ,
                    fogStart,
                    fogEnd,
                    terrainOpaque,
                    terrainTranslucent,
                    atlasTexture);
            chunks.renderOpaque(session);
            if (entityOpaque != null) {
                session.drawOpaque(entityOpaque);
            }
            // 目标裂纹与选择轮廓属于不透明方块表面，必须先于半透明液体提交，
            // 这样水下目标的轮廓和裂纹会被水体正确染色和遮挡，不会浮在水面上。
            if (crackBuffer != null) {
                session.drawTranslucent(crackBuffer);
            }
            if (overlayBuffer != null && overlayPipeline != null) {
                session.drawWorldPass(
                        overlayBuffer, overlayPipeline, terrainTranslucent, atlasTexture,
                        viewProjection, eyeX, eyeY, eyeZ, fogStart, fogEnd);
            }
            chunks.renderTranslucent(session);
            if (entityTranslucent != null) {
                session.drawTranslucent(entityTranslucent);
            }
            if (particleBuffer != null) {
                session.drawTranslucent(particleBuffer);
            }
            if ((!overlay.hideHud() && hudBuffer != null) || hudOverlayBuffer != null) {
                session.beginHud(hudPipeline);
                if (!overlay.hideHud() && hudBuffer != null) {
                    session.drawHud(hudBuffer);
                }
                if (hudOverlayBuffer != null) {
                    session.drawHud(hudOverlayBuffer);
                }
            }
            if (textPipeline != null) {
                if (paintedOverlay) {
                    MeshBuffer[] textPool = pools.textBuffers(slot);
                    for (int page = 0; page < textPageLimit && page < textPool.length; page++) {
                        if ((overlayTextPageMask & (1L << page)) == 0L) {
                            continue;
                        }
                        MeshBuffer textBuffer = textPool[page];
                        Texture fontTexture = gpu.fontTexture(page);
                        if (textBuffer == null || fontTexture == null) {
                            continue;
                        }
                        session.beginText(textPipeline, fontTexture);
                        session.drawText(textBuffer);
                    }
                } else if (textPages != null) {
                    MeshBuffer[] textPool = pools.textBuffers(slot);
                    for (int index = 0; index < textPages.size(); index++) {
                        UiMesh.TextPage page = textPages.get(index);
                        int pageIndex = page.page();
                        MeshBuffer textBuffer = pageIndex < textPool.length ? textPool[pageIndex] : null;
                        Texture fontTexture = gpu.fontTexture(pageIndex);
                        if (textBuffer == null || fontTexture == null) {
                            continue;
                        }
                        session.beginText(textPipeline, fontTexture);
                        session.drawText(textBuffer);
                    }
                }
            }

            if (captureScreenshot) {
                if (screenshotPath == null) {
                    throw new IllegalArgumentException("Screenshot requested without a path");
                }
                session.captureScreenshot(screenshotPath);
            }
            if (profiling) {
                long now = System.nanoTime();
                profiler.addDraw(now - phaseStart);
                phaseStart = now;
            }
            frame.present();
            if (profiling) {
                long now = System.nanoTime();
                profiler.addPresent(now - phaseStart);
                profiler.addTotal(now - profileStart);
            }
        }
    }

    void syncFontAtlas() {
        gpu.syncFontAtlas();
    }

    /** 启用或禁用详细的每帧相位计时计数器。 */
    public void setProfiling(boolean enabled) {
        profiler.setEnabled(enabled);
    }

    /** 重置累积的分析总数。 */
    public void resetProfile() {
        profiler.reset();
    }

    public long profileAcquireNanos() {
        return profiler.acquireNanos();
    }

    public long profileChunkUpdateNanos() {
        return profiler.chunkUpdateNanos();
    }

    public long profileScenePrepNanos() {
        return profiler.scenePrepNanos();
    }

    public long profileUiOverlayNanos() {
        return profiler.uiOverlayNanos();
    }

    public long profileDrawNanos() {
        return profiler.drawNanos();
    }

    public long profilePresentNanos() {
        return profiler.presentNanos();
    }

    public long profileTotalNanos() {
        return profiler.totalNanos();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        RuntimeException failure = null;
        try {
            pools.close();
        } catch (RuntimeException error) {
            failure = accumulate(failure, error);
        }
        try {
            gpu.close();
        } catch (RuntimeException error) {
            failure = accumulate(failure, error);
        }
        if (failure != null) {
            throw failure;
        }
    }

    private static RuntimeException accumulate(RuntimeException failure, Throwable error) {
        RuntimeException wrapped = error instanceof RuntimeException runtime
                ? runtime
                : new RenderException("Failed to close scene resource", error);
        if (failure == null) {
            return wrapped;
        }
        failure.addSuppressed(wrapped);
        return failure;
    }
}
