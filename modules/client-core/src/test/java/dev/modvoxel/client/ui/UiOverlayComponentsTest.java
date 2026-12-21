package dev.modvoxel.client.ui;

import dev.modvoxel.client.scene.HotbarSlot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.modvoxel.client.ui.UiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiOverlayComponentsTest {

    @Test
    void debugHistoryHudPanelAndComposerComposeOverlayLayers() {
        debugHistoryIsRingBufferWithStableChronologicalReads();
        hudOverlayDrawsBarsBossActionOffhandDurabilityAndCrosshair();
        debugOverlaySectionsGraphsMinimalAndCompactModesRender();
        composerOrdersHudScreenToastsAndDebugAndHandlesEmptyHost();
    }

    private void debugHistoryIsRingBufferWithStableChronologicalReads() {
        DebugHistory history = new DebugHistory();
        assertEquals(0, history.size());
        assertEquals(0.0, history.fpsAt(0));
        for (int index = 0; index < DebugHistory.CAPACITY + 5; index++) {
            history.record(50.0 + index, 10.0f + index * 0.5f);
        }
        assertEquals(DebugHistory.CAPACITY, history.size());
        assertEquals(55.0, history.fpsAt(0), 1.0e-6);
        assertEquals(50.0 + DebugHistory.CAPACITY + 4, history.fpsAt(DebugHistory.CAPACITY - 1), 1.0e-6);
        assertEquals(10.0f + 5 * 0.5f, history.frameMillisAt(0), 1.0e-4f);
        assertEquals(50.0 + DebugHistory.CAPACITY + 4, history.maxFps(), 1.0e-6);
        assertEquals(10.0f + (DebugHistory.CAPACITY + 4) * 0.5f, history.maxFrameMillis(), 1.0e-4f);
        assertEquals(0.0, history.fpsAt(-1));
        assertEquals(0.0, history.fpsAt(DebugHistory.CAPACITY));
        history.record(Double.NaN, Float.NaN);
        assertEquals(DebugHistory.CAPACITY, history.size());
        assertEquals(0.0, history.fpsAt(DebugHistory.CAPACITY - 1), 1.0e-6);
        history.clear();
        assertEquals(0, history.size());
    }

    private void hudOverlayDrawsBarsBossActionOffhandDurabilityAndCrosshair() {
        UiHost host = host(960, 540);
        UiCanvas canvas = new UiCanvas(960, 540);
        List<HotbarSlot> hotbar = List.of(HotbarSlot.EMPTY, HotbarSlot.EMPTY);
        HudState full = new HudState(1, hotbar, List.of(-1.0f, 0.35f, 0.8f), new HotbarSlot(0xAA8844, "item", 3),
                new HudState.Bars(15.0f, 14.0f, 200.0f, 7.0f, 12, 0.62f),
                new HudState.BossBar("Ender Dragon", 0.72f, UiTheme.Status.DANGER),
                "Action bar text", HudState.CrosshairStyle.ATTACK, false,
                List.of(), null, 0.0f, 0.0f);
        UiOverlayComposer.paint(canvas, host, host.textRenderer(), full, null, null);
        UiMesh fullMesh = UiMesh.of(canvas);
        assertTrue(fullMesh.solid().vertexCount() > 50);
        assertFalse(fullMesh.textPages().isEmpty());
        assertEquals(0, fullMesh.solid().indexCount() % 3);

        UiCanvas minimalCanvas = new UiCanvas(960, 540);
        HudState minimal = new HudState(1, hotbar, List.of(-1.0f, 0.35f, 0.8f), HotbarSlot.EMPTY,
                HudState.Bars.NONE, null, "", HudState.CrosshairStyle.DEFAULT, true,
                List.of(), null, 0.0f, 0.0f);
        UiOverlayComposer.paint(minimalCanvas, host, host.textRenderer(), minimal, null, null);
        UiMesh minimalMesh = UiMesh.of(minimalCanvas);
        assertTrue(minimalMesh.solid().vertexCount() > 0);
        assertTrue(minimalMesh.solid().vertexCount() < fullMesh.solid().vertexCount());

        // HiDPI （2x）几何体必须仍然对齐，没有异常。
        UiHost hiDpi = host(1920, 1080);
        hiDpi.setViewport(UiViewport.of(1920, 1080, 2.0f));
        UiCanvas hiCanvas = new UiCanvas(1920, 1080);
        UiOverlayComposer.paint(hiCanvas, hiDpi, hiDpi.textRenderer(), full, null, null);
        assertTrue(UiMesh.of(hiCanvas).solid().vertexCount() > 50);

        UiCanvas empty = new UiCanvas(0, 0);
        UiOverlayComposer.paint(empty, host, host.textRenderer(), full, null, null);
        assertTrue(UiMesh.of(empty).isEmpty());
        assertTrue(full.durabilityAt(1) > 0.3f);
        assertEquals(-1.0f, full.durabilityAt(5));
    }

    private void debugOverlaySectionsGraphsMinimalAndCompactModesRender() {
        TextRenderer renderer = renderer();
        DebugInfo info = new DebugInfo(59.5, 16.8f, "OPENGL", "Test Renderer",
                8.5, 67.6, 8.5, 0, 0, "modvoxel.deepfreeze:cold_peaks",
                "modvoxel.stone:stone @ 1,2,3 {lit=true}", 4, 169, 145, 318468,
                0.3f, 128, 512, 42L, 30);
        DebugHistory history = new DebugHistory();
        for (int index = 0; index < 20; index++) {
            history.record(55.0 + index, 16.5f + index * 0.1f);
        }
        UiHost host = host(1920, 1080);
        host.setViewport(UiViewport.of(1920, 1080, 2.0f));
        UiCanvas canvas = new UiCanvas(1920, 1080);
        UiOverlayComposer.paint(canvas, host, renderer, null, info, history);
        UiMesh full = UiMesh.of(canvas);
        assertTrue(full.solid().vertexCount() > 100);
        assertTrue(full.textPages().size() > 0);

        // 最小 HUD 模式将调试面板缩小为紧凑的摘要。
        UiCanvas minimalCanvas = new UiCanvas(1920, 1080);
        UiOverlayComposer.paint(minimalCanvas, host, renderer,
                new HudState(0, List.of(), List.of(), HotbarSlot.EMPTY, HudState.Bars.NONE, null, "",
                        HudState.CrosshairStyle.DEFAULT, true, List.of(), null, 0.0f, 0.0f),
                info, history);
        UiMesh minimal = UiMesh.of(minimalCanvas);
        assertTrue(minimal.solid().vertexCount() > 0);

        // 紧凑的手机高度视口省略图表以适合界面。
        UiHost compact = new UiHost(UiTheme.DARK, UiViewport.of(640, 360, 1.0f), UiStrings.english());
        compact.setReducedMotion(true);
        compact.setTextRenderer(renderer);
        UiCanvas compactCanvas = new UiCanvas(640, 360);
        UiOverlayComposer.paint(compactCanvas, compact, renderer, null, info, history);
        UiMesh compactMesh = UiMesh.of(compactCanvas);
        assertTrue(compactMesh.solid().vertexCount() > 0);
        assertTrue(compactMesh.solid().vertexCount() < full.solid().vertexCount());

        // 没有调试信息意味着没有调试几何体。
        UiCanvas noneCanvas = new UiCanvas(960, 540);
        UiOverlayComposer.paint(noneCanvas, host, renderer, null, null, history);
        assertTrue(UiMesh.of(noneCanvas).isEmpty());
    }

    private void composerOrdersHudScreenToastsAndDebugAndHandlesEmptyHost() {
        UiHost host = host(960, 540);
        TestScreen screen = new TestScreen("composer.screen", () -> {
            UiPanel panel = new UiPanel(UiPanel.Surface.RAISED);
            panel.width(300.0f).height(180.0f);
            panel.id("composer.panel");
            return panel;
        });
        host.pushImmediate(screen);
        host.toast("Saved", UiTheme.Status.SUCCESS, 2000);
        DebugInfo debug = new DebugInfo(60, 16, "VULKAN", "GPU", 1, 2, 3, 0, 0,
                "biome", "none", 0, 1, 1, 10, 0.25f, 10, 100, 1, 1);
        UiCanvas canvas = new UiCanvas(960, 540);
        UiOverlayComposer.paint(canvas, host, host.textRenderer(),
                HudState.hotbar(0, List.of(HotbarSlot.EMPTY)), debug, null);
        UiMesh mesh = UiMesh.of(canvas);
        assertTrue(mesh.solid().vertexCount() > 100);
        assertTrue(mesh.textPages().size() > 0);

        // 当帧缓冲区更改（调整大小处理）时，Composer 会重新同步主机视口。
        UiCanvas resized = new UiCanvas(1280, 720);
        UiOverlayComposer.paint(resized, host, host.textRenderer(), null, null, null);
        assertEquals(1280, host.viewport().framebufferWidth());
        assertEquals(720, host.viewport().framebufferHeight());
        assertTrue(UiMesh.of(resized).solid().vertexCount() > 20);
    }

}
