package dev.modvoxel.desktop.session;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.render.HudOverlaySource;
import dev.modvoxel.client.render.SceneOverlay;
import dev.modvoxel.client.scene.EnvironmentState;
import dev.modvoxel.client.scene.HotbarSlot;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.target.Targeting;
import dev.modvoxel.client.ui.DebugInfo;
import dev.modvoxel.client.ui.HudOverlayRenderer;
import dev.modvoxel.client.ui.HudState;
import dev.modvoxel.client.ui.SignEditorRenderer;
import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.client.ui.UiCanvas;
import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiItemIcons;
import dev.modvoxel.client.ui.UiMesh;
import dev.modvoxel.client.ui.UiOverlayComposer;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.text.SignEditor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 构建每个帧场景覆盖（HUD、调试界面、符号编辑器、目标轮廓）并发出场景渲染调用。缓存 HUD 状态盘点时，选中的槽位和界面内容没有变化所以稳定-状态帧避免重建叠加几何体。
 */
final class FrameRenderer {

    private final SessionContext ctx;
    private double smoothedFrameMillis;
    private int renderedFrames;
    private ProceduralAtlas cachedHudAtlas;
    private final ItemStack[] cachedHudStacks = new ItemStack[SceneState.HOTBAR_SLOTS];
    private List<HotbarSlot> cachedHudHotbar;
    private int cachedHudSelected = -1;
    private boolean cachedHudHasStacks;
    private HudState cachedHudState;

    FrameRenderer(SessionContext ctx) {
        this.ctx = ctx;
    }

    void updateSmoothedFrame(double elapsedMillis, int renderedBeforeFrame) {
        smoothedFrameMillis = renderedBeforeFrame == 0 || smoothedFrameMillis <= 0.0
                ? Math.max(0.0, elapsedMillis)
                : smoothedFrameMillis * 0.9 + Math.max(0.0, elapsedMillis) * 0.1;
    }

    void frameRendered(int renderedFrames) {
        this.renderedFrames = renderedFrames;
    }

    void renderFrame(boolean captureScreenshot, Path screenshotPath) {
        EnvironmentState environment = EnvironmentState.fromWorldTime(
                ctx.runtime.world().currentTick(),
                EnvironmentState.DEFAULT_DAY_LENGTH_TICKS,
                ctx.options.timeOfDay());
        float mouseX = (float) ctx.window.input().mouseX();
        float mouseY = (float) ctx.window.input().mouseY();
        boolean menuOpen = ctx.uiHost.topScreen() != null;
        boolean signActive = ctx.signEditor.active();
        SceneOverlay.TargetOverlay targetOverlay = null;
        Targeting.RayHit hit = ctx.player.currentTarget();
        if (!menuOpen && !signActive && hit != null) {
            targetOverlay = new SceneOverlay.TargetOverlay(
                    hit.block(), ctx.visuals.shape(hit.state()), ctx.player.breakProgress().progress());
        }
        DebugInfo debugInfo = ctx.debugOverlay
                ? buildDebugInfo(environment, hit)
                : null;
        double fps = smoothedFrameMillis > 0.0 ? 1000.0 / smoothedFrameMillis : 0.0;
        ctx.debugHistory.record(fps, (float) smoothedFrameMillis, ctx.particles.count());
        final SceneState frameScene = ctx.player.sceneState(ctx.atlas);
        HudOverlaySource uiOverlay;
        if (signActive) {
            final SignEditor activeSign = ctx.signEditor.editor();
            final float signMouseX = mouseX;
            final float signMouseY = mouseY;
            uiOverlay = new HudOverlaySource() {
                @Override
                public UiMesh buildUi(int w, int h, ProceduralAtlas a, TextRenderer text) {
                    return SignEditorRenderer.render(activeSign, w, h, signMouseX, signMouseY, text);
                }
            };
        } else {
            final boolean showHud = !menuOpen;
            final HudState hudState = showHud ? currentHudState(ctx.atlas, frameScene) : null;
            final DebugInfo frameDebug = debugInfo;
            final boolean overlayStatic = showHud && hudState != null && !ctx.demoHud && !ctx.debugOverlay
                    && !menuOpen && !ctx.uiHost.hasOverlayContent()
                    && (ctx.uiRegistry == null || ctx.uiRegistry.hudElements().isEmpty())
                    && hudState.damageFlash() <= 0.0f && hudState.lowHealth() <= 0.0f;
            final long overlayVersion = overlayStatic
                    ? hudOverlayVersion(hudState, ctx.uiHost)
                    : HudOverlaySource.DYNAMIC_VERSION;
            uiOverlay = new HudOverlaySource() {
                @Override
                public UiMesh buildUi(int w, int h, ProceduralAtlas a, TextRenderer text) {
                    UiCanvas canvas = new UiCanvas(w, h);
                    paintInto(canvas, a, text);
                    return UiMesh.of(canvas);
                }

                @Override
                public boolean paintInto(UiCanvas canvas, ProceduralAtlas a, TextRenderer text) {
                    canvas.reset();
                    UiOverlayComposer.paint(canvas, ctx.uiHost, text, hudState, frameDebug,
                            ctx.debugHistory, ctx.uiRegistry);
                    return true;
                }

                @Override
                public long version() {
                    return overlayVersion;
                }

                @Override
                public boolean isStatic() {
                    return overlayStatic;
                }
            };
        }
        SceneOverlay overlay = SceneOverlay.of(
                targetOverlay, ctx.particles, uiOverlay,
                menuOpen || signActive);
        ctx.sceneRenderer.render(
                frameScene, ctx.chunks, captureScreenshot, screenshotPath, environment, overlay);
    }

    private static long hudOverlayVersion(HudState state, dev.modvoxel.client.ui.UiHost host) {
        long hash = 0xCBF29CE484222325L;
        hash = mixOverlay(hash, state.selectedSlot());
        hash = mixOverlay(hash, state.minimal() ? 1 : 0);
        hash = mixOverlay(hash, state.hotbar().hashCode());
        hash = mixOverlay(hash, state.durability().hashCode());
        hash = mixOverlay(hash, state.offhand().hashCode());
        hash = mixOverlay(hash, state.bars().hashCode());
        hash = mixOverlay(hash, state.bossBar() == null ? 0 : state.bossBar().hashCode());
        hash = mixOverlay(hash, state.actionBar().hashCode());
        hash = mixOverlay(hash, state.crosshair().ordinal());
        hash = mixOverlay(hash, state.itemIcons().hashCode());
        hash = mixOverlay(hash, state.offhandIcon() == null ? 0 : state.offhandIcon().hashCode());
        hash = mixOverlay(hash, Float.floatToIntBits(state.damageFlash()));
        hash = mixOverlay(hash, Float.floatToIntBits(state.lowHealth()));
        hash = mixOverlay(hash, host.reducedMotion() ? 1 : 0);
        hash = mixOverlay(hash, Math.round(
                HudOverlayRenderer.selectedSlotPulse(host.clock(), host.reducedMotion()) * 1024.0f));
        return hash == Long.MIN_VALUE ? 0L : hash;
    }

    private static long mixOverlay(long hash, long value) {
        return (hash ^ value) * 0x100000001B3L;
    }

    private HudState currentHudState(ProceduralAtlas currentAtlas, SceneState scene) {
        List<HotbarSlot> hotbar = scene.hotbarSlots();
        int selected = scene.selectedHotbarSlot();
        int slotCount = Math.min(hotbar.size(), SceneState.HOTBAR_SLOTS);
        boolean stacksMatch = cachedHudHasStacks && cachedHudStacks.length >= slotCount;
        if (stacksMatch) {
            for (int index = 0; index < slotCount; index++) {
                if (cachedHudStacks[index] != ctx.player.inventory().getStack(index)) {
                    stacksMatch = false;
                    break;
                }
            }
        }
        if (cachedHudState != null && cachedHudAtlas == currentAtlas && cachedHudSelected == selected
                && cachedHudHotbar == hotbar && stacksMatch) {
            return cachedHudState;
        }
        Registry<Item> itemRegistry = ctx.runtime.registries().registry(Registries.ITEM);
        List<Float> durability = new ArrayList<>(hotbar.size());
        List<UiIcon> icons = new ArrayList<>(hotbar.size());
        UiIcon offhandIcon = null;
        for (int index = 0; index < hotbar.size(); index++) {
            ItemStack stack = ctx.player.inventory().getStack(index);
            float fraction = -1.0f;
            UiIcon icon = null;
            if (!stack.isEmpty()) {
                ResourceLocation id = itemRegistry.keyOf(stack.item()).map(key -> key.location())
                        .orElse(ResourceLocation.of("modvoxel", "unknown"));
                icon = UiItemIcons.icon(stack, currentAtlas, id);
                if (stack.item().isDamageable() && stack.item().maxDamage() > 0 && stack.damage() > 0) {
                    fraction = Math.max(0.0f, 1.0f - stack.damage() / (float) stack.item().maxDamage());
                }
            }
            durability.add(fraction);
            icons.add(icon);
            if (ctx.demoHud && index == 1 && icon != null) {
                offhandIcon = icon;
            }
        }
        // 制作游戏没有副手/生存模拟，因此那些组件不会出现。
        // 记录的 --screen hud 展示清楚地提供了屏幕截图的演示值。
        HotbarSlot offhand = ctx.demoHud && hotbar.size() > 1
                ? hotbar.get(1) : HotbarSlot.EMPTY;
        HudState.Bars bars = ctx.demoHud ? new HudState.Bars(15.0f, 14.0f, 12.0f, 9.0f, 7, 0.62f)
                : HudState.Bars.NONE;
        HudState.BossBar boss = ctx.demoHud
                ? new HudState.BossBar("Warden of the Deep", 0.68f, UiTheme.Status.DANGER) : null;
        String actionBar = ctx.demoHud ? "HUD showcase \u00b7 press F3 for performance graphs" : "";
        HudState.CrosshairStyle crosshair = ctx.demoHud
                ? HudState.CrosshairStyle.ATTACK : HudState.CrosshairStyle.DEFAULT;
        float lowHealth = ctx.demoHud ? 0.45f : 0.0f;
        HudState result = new HudState(scene.selectedHotbarSlot(), hotbar, durability, offhand, bars, boss,
                actionBar, crosshair, false, icons, offhandIcon, 0.0f, lowHealth);
        cachedHudAtlas = currentAtlas;
        cachedHudSelected = selected;
        cachedHudHotbar = hotbar;
        for (int index = 0; index < slotCount; index++) {
            cachedHudStacks[index] = ctx.player.inventory().getStack(index);
        }
        cachedHudHasStacks = true;
        cachedHudState = result;
        return result;
    }

    private DebugInfo buildDebugInfo(EnvironmentState environment, Targeting.RayHit hit) {
        Vec3 eye = ctx.player.position();
        int chunkX = Math.floorDiv((int) Math.floor(eye.x()), 16);
        int chunkZ = Math.floorDiv((int) Math.floor(eye.z()), 16);
        Biome biome = ctx.runtime.world().biomeAt((int) Math.floor(eye.x()), (int) Math.floor(eye.z()));
        String biomeId = ctx.runtime.registries().registry(Registries.BIOME).keyOf(biome)
                .map(key -> key.location().toString())
                .orElse("unknown");
        String target;
        if (hit == null) {
            target = "none";
        } else {
            String blockId = ctx.runtime.registries().registry(Registries.BLOCK).keyOf(hit.state().block())
                    .map(key -> key.location().toString())
                    .orElse("unknown");
            target = blockId + " @ " + hit.block().x() + "," + hit.block().y() + "," + hit.block().z()
                    + " " + hit.state().values();
        }
        long totalMemory = Runtime.getRuntime().totalMemory();
        long freeMemory = Runtime.getRuntime().freeMemory();
        long usedMb = Math.max(0L, (totalMemory - freeMemory) / (1024L * 1024L));
        long totalMb = totalMemory / (1024L * 1024L);
        double fps = smoothedFrameMillis > 0.0 ? 1000.0 / smoothedFrameMillis : 0.0;
        return new DebugInfo(
                fps,
                (float) smoothedFrameMillis,
                ctx.options.backend().name(),
                ctx.rendererDescription,
                eye.x(), eye.y(), eye.z(),
                chunkX, chunkZ,
                biomeId,
                target,
                ctx.runtime.world().entityCount(),
                ctx.chunks.chunkCount(),
                ctx.chunks.visibleChunkCount(),
                ctx.chunks.visibleTriangles(),
                environment.timeOfDay(),
                usedMb, totalMb,
                ctx.runtime.world().seed(),
                renderedFrames,
                ctx.particles.count());
    }
}
