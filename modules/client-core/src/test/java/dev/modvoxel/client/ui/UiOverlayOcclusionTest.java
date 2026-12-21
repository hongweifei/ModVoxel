package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.ui.internal.host.UiOverlayPainter;
import dev.modvoxel.client.ui.internal.host.UiToast;
import dev.modvoxel.render.mesh.MeshData;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.modvoxel.client.ui.UiTestSupport.renderer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiOverlayOcclusionTest {

    private static final int WIDTH = 960;
    private static final int HEIGHT = 540;
    private static final int BACKDROP_COLOR = 0xFE01FE;
    private static final String TOOLTIP_TITLE = "平滑石台阶 x6";
    private static final String TOOLTIP_BODY = "背包中缺少所需材料\n产物：平滑石台阶 x6\n"
            + "· 平滑石 x3\n· 平滑石英台阶 x6\n有形配方\n双击：填充并全部合成";

    @Test
    void tooltipAndToastOccludeUnderlyingTextWithoutHidingOwnText() {
        for (UiTheme theme : UiTheme.BUILT_IN) {
            UiViewport viewport = UiViewport.of(WIDTH, HEIGHT, 1.0f);
            TextRenderer renderer = renderer();
            UiHost host = new UiHost(theme, viewport, UiStrings.simplifiedChinese());
            host.setReducedMotion(true);
            host.setTextRenderer(renderer);
            UiNode backdrop = backdropNode();
            host.pushImmediate(new UiTestSupport.TestScreen("overlay.backdrop", () -> backdrop));
            float pointerX = 100.0f;
            float pointerY = 100.0f;
            host.pointerMove(pointerX, pointerY, false, false, false);
            host.update(0.01f);
            assertTrue(host.tooltipVisible(), "hovered backdrop must open tooltip");
            host.toast("保存成功", UiTheme.Status.INFO, 5000);

            UiCanvas canvas = new UiCanvas(WIDTH, HEIGHT);
            host.draw(canvas, renderer);
            UiMesh mesh = UiMesh.of(canvas);

            UiPainter measurePainter = new UiPainter(new UiCanvas(WIDTH, HEIGHT), renderer, theme, viewport,
                    host.strings());
            UiRect tooltipRect = UiOverlayPainter.tooltipBounds(measurePainter, theme, viewport, backdrop,
                    host.visibleTooltipText(), pointerX, pointerY);
            assertNotNull(tooltipRect);
            List<UiRect> toastBounds = UiOverlayPainter.toastBounds(measurePainter, theme, viewport,
                    List.of(new UiToast("保存成功", UiTheme.Status.INFO, 5.0f, null)), true);
            assertEquals(1, toastBounds.size());
            UiRect toastRect = toastBounds.get(0);

            TextStats tooltipStats = textStatsInside(mesh, tooltipRect, BACKDROP_COLOR);
            assertEquals(0, tooltipStats.backdropVertices,
                    "underlying text must be excluded from the tooltip panel for " + theme.id());
            assertTrue(tooltipStats.otherVertices > 0,
                    "tooltip text must remain visible inside the panel for " + theme.id());

            TextStats toastStats = textStatsInside(mesh, toastRect, BACKDROP_COLOR);
            assertEquals(0, toastStats.backdropVertices,
                    "underlying text must be excluded from the toast panel for " + theme.id());
            assertTrue(toastStats.otherVertices > 0,
                    "toast text must remain visible inside the panel for " + theme.id());

            assertTrue(countColor(mesh, BACKDROP_COLOR) > 0,
                    "underlying text outside transient panels must remain visible for " + theme.id());
        }
    }

    @Test
    void composerOccludesHudTextUnderTooltip() {
        UiTheme theme = UiTheme.LIGHT;
        UiViewport viewport = UiViewport.of(WIDTH, HEIGHT, 1.0f);
        TextRenderer renderer = renderer();
        UiHost host = new UiHost(theme, viewport, UiStrings.simplifiedChinese());
        host.setReducedMotion(true);
        host.setTextRenderer(renderer);
        UiNode target = new UiNode() {
            @Override
            public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
                return new UiSize(availableWidth, availableHeight);
            }

            @Override
            public void draw(UiPainter painter) {
            }
        };
        target.id("hud.overlay.target");
        target.tooltipTitle(TOOLTIP_TITLE);
        target.tooltip(TOOLTIP_BODY);
        host.pushImmediate(new UiTestSupport.TestScreen("hud.overlay", () -> target));
        host.pointerMove(100.0f, 100.0f, false, false, false);
        host.update(0.01f);
        assertTrue(host.tooltipVisible());

        UiRegistry registry = new UiRegistry();
        registry.registerHudElement(ResourceLocation.of("test", "overlay_text"),
                UiRegistry.HudAnchor.TOP_LEFT, 0, 0.0f, 0.0f, true, (painter, context) -> {
                    String row = "MMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMM";
                    for (float y = 20.0f; y < HEIGHT - 8.0f; y += 24.0f) {
                        painter.text(row, 20.0f, y, UiTextRole.BODY, BACKDROP_COLOR, 1.0f,
                                dev.modvoxel.client.text.TextAlignment.LEFT);
                    }
                });
        UiCanvas canvas = new UiCanvas(WIDTH, HEIGHT);
        UiOverlayComposer.paint(canvas, host, renderer, HudState.EMPTY, null, null, registry);
        UiMesh mesh = UiMesh.of(canvas);
        UiRect tooltipRect = UiOverlayPainter.tooltipBounds(
                new UiPainter(new UiCanvas(WIDTH, HEIGHT), renderer, theme, viewport, host.strings()),
                theme, viewport, target, host.visibleTooltipText(), 100.0f, 100.0f);
        assertNotNull(tooltipRect);
        TextStats stats = textStatsInside(mesh, tooltipRect, BACKDROP_COLOR);
        assertEquals(0, stats.backdropVertices(), "HUD text must be occluded by the tooltip panel");
        assertTrue(stats.otherVertices() > 0, "tooltip text must remain visible over the HUD");
        assertTrue(countColor(mesh, BACKDROP_COLOR) > 0, "HUD text outside the tooltip must remain visible");
    }

    @Test
    void tooltipAndToastBackgroundsAreOpaque() {
        TextRenderer renderer = renderer();
        UiViewport viewport = UiViewport.of(WIDTH, HEIGHT, 1.0f);
        for (UiTheme theme : UiTheme.BUILT_IN) {
            UiNode target = new UiNode() {
                @Override
                public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
                    return new UiSize(availableWidth, availableHeight);
                }

                @Override
                public void draw(UiPainter painter) {
                }
            };
            target.tooltipTitle(TOOLTIP_TITLE);
            target.tooltip(TOOLTIP_BODY);

            UiCanvas tooltipCanvas = new UiCanvas(WIDTH, HEIGHT);
            UiPainter tooltipPainter = new UiPainter(tooltipCanvas, renderer, theme, viewport,
                    UiStrings.simplifiedChinese());
            UiOverlayPainter.drawTooltip(tooltipPainter, theme, viewport, target, TOOLTIP_BODY, 120.0f, 120.0f);
            assertOpaqueFill(tooltipCanvas.toMeshData(), theme.palette().tooltipSurface(), theme);

            UiCanvas toastCanvas = new UiCanvas(WIDTH, HEIGHT);
            UiPainter toastPainter = new UiPainter(toastCanvas, renderer, theme, viewport, UiStrings.english());
            UiOverlayPainter.drawToasts(toastPainter, theme, viewport,
                    List.of(new UiToast("Saved", UiTheme.Status.SUCCESS, 5.0f, null)), true);
            assertOpaqueFill(toastCanvas.toMeshData(), theme.palette().surfaceOverlay(), theme);
        }
    }

    @Test
    void longTooltipWrapsClipsAndStaysInsideViewport() {
        TextRenderer renderer = renderer();
        UiViewport viewport = UiViewport.of(WIDTH, HEIGHT, 1.0f);
        StringBuilder body = new StringBuilder();
        for (int line = 0; line < 24; line++) {
            if (line > 0) {
                body.append('\n');
            }
            body.append("这是一条很长的配方说明文本用于检查换行与屏幕边界裁切 ").append(line)
                    .append(" long-token-").append(line);
        }
        UiNode target = new UiNode() {
            @Override
            public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
                return new UiSize(availableWidth, availableHeight);
            }

            @Override
            public void draw(UiPainter painter) {
            }
        };
        target.tooltipTitle("长文本提示框");
        target.tooltip(body.toString());
        UiCanvas canvas = new UiCanvas(WIDTH, HEIGHT);
        UiPainter painter = new UiPainter(canvas, renderer, UiTheme.LIGHT, viewport, UiStrings.simplifiedChinese());
        float pointerX = 930.0f;
        float pointerY = 520.0f;
        UiRect rect = UiOverlayPainter.tooltipBounds(painter, UiTheme.LIGHT, viewport, target,
                body.toString(), pointerX, pointerY);
        assertNotNull(rect);
        assertTrue(rect.x() >= 4.0f && rect.y() >= 4.0f);
        assertTrue(rect.x1() <= WIDTH - 4.0f + 0.01f);
        assertTrue(rect.y1() <= HEIGHT - 4.0f + 0.01f);
        assertTrue(rect.height() <= HEIGHT - 8.0f + 0.01f);

        UiOverlayPainter.drawTooltip(painter, UiTheme.LIGHT, viewport, target, body.toString(), pointerX, pointerY);
        UiMesh mesh = UiMesh.of(canvas);
        for (UiMesh.TextPage page : mesh.textPages()) {
            MeshData pageMesh = page.mesh();
            float[] vertices = pageMesh.vertexData();
            int stride = pageMesh.layout().floatsPerVertex();
            for (int index = 0; index < pageMesh.vertexCount(); index++) {
                float x = (vertices[index * stride] + 1.0f) * 0.5f * WIDTH;
                float y = (1.0f - vertices[index * stride + 1]) * 0.5f * HEIGHT;
                assertTrue(x >= rect.x() - 1.0f && x <= rect.x1() + 1.0f, "x " + x + " outside " + rect);
                assertTrue(y >= rect.y() - 1.0f && y <= rect.y1() + 1.0f, "y " + y + " outside " + rect);
            }
        }
        assertFalse(mesh.textPages().isEmpty(), "clipped tooltip must still draw visible text");
    }

    private static UiNode backdropNode() {
        UiNode node = new UiNode() {
            @Override
            public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
                return new UiSize(availableWidth, availableHeight);
            }

            @Override
            public void draw(UiPainter painter) {
                String row = "MMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMM";
                for (float y = 20.0f; y < HEIGHT - 8.0f; y += 24.0f) {
                    painter.text(row, 20.0f, y, UiTextRole.BODY, BACKDROP_COLOR, 1.0f,
                            dev.modvoxel.client.text.TextAlignment.LEFT);
                    painter.text(row, 620.0f, y, UiTextRole.BODY, BACKDROP_COLOR, 1.0f,
                            dev.modvoxel.client.text.TextAlignment.LEFT);
                }
            }
        };
        node.id("overlay.backdrop");
        node.tooltipTitle(TOOLTIP_TITLE);
        node.tooltip(TOOLTIP_BODY);
        return node;
    }

    private record TextStats(int backdropVertices, int otherVertices) {
    }

    private static TextStats textStatsInside(UiMesh mesh, UiRect rect, int backdropColor) {
        int backdrop = 0;
        int other = 0;
        float margin = 0.75f;
        for (UiMesh.TextPage page : mesh.textPages()) {
            MeshData pageMesh = page.mesh();
            float[] vertices = pageMesh.vertexData();
            int stride = pageMesh.layout().floatsPerVertex();
            for (int index = 0; index < pageMesh.vertexCount(); index++) {
                int base = index * stride;
                float x = (vertices[base] + 1.0f) * 0.5f * WIDTH;
                float y = (1.0f - vertices[base + 1]) * 0.5f * HEIGHT;
                if (x <= rect.x() + margin || x >= rect.x1() - margin
                        || y <= rect.y() + margin || y >= rect.y1() - margin) {
                    continue;
                }
                if (matchesColor(vertices, base + 4, backdropColor)) {
                    backdrop++;
                } else {
                    other++;
                }
            }
        }
        return new TextStats(backdrop, other);
    }

    private static int countColor(UiMesh mesh, int rgb) {
        int count = 0;
        for (UiMesh.TextPage page : mesh.textPages()) {
            MeshData pageMesh = page.mesh();
            float[] vertices = pageMesh.vertexData();
            int stride = pageMesh.layout().floatsPerVertex();
            for (int index = 0; index < pageMesh.vertexCount(); index++) {
                if (matchesColor(vertices, index * stride + 4, rgb)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static void assertOpaqueFill(MeshData solid, int rgb, UiTheme theme) {
        float[] vertices = solid.vertexData();
        int stride = solid.layout().floatsPerVertex();
        int matched = 0;
        for (int index = 0; index < solid.vertexCount(); index++) {
            int base = index * stride;
            if (matchesColor(vertices, base + 2, rgb)) {
                matched++;
                assertTrue(vertices[base + 5] >= 0.9999f,
                        "overlay background must be opaque for " + theme.id() + " alpha=" + vertices[base + 5]);
            }
        }
        assertTrue(matched > 0, "missing opaque overlay fill for " + theme.id());
    }

    private static boolean matchesColor(float[] vertices, int offset, int rgb) {
        float r = ((rgb >>> 16) & 0xFF) / 255.0f;
        float g = ((rgb >>> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;
        return Math.abs(vertices[offset] - r) <= 0.002f
                && Math.abs(vertices[offset + 1] - g) <= 0.002f
                && Math.abs(vertices[offset + 2] - b) <= 0.002f;
    }
}
