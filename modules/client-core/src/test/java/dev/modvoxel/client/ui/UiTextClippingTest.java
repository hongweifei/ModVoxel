package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.text.FontMetrics;
import dev.modvoxel.client.text.GlyphAtlas;
import dev.modvoxel.client.text.GlyphBitmap;
import dev.modvoxel.client.text.GlyphSource;
import dev.modvoxel.client.text.TextLayout;
import dev.modvoxel.client.text.TextStyle;
import dev.modvoxel.client.ui.internal.host.UiOverlayPainter;
import dev.modvoxel.render.mesh.MeshData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dev.modvoxel.client.ui.UiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiTextClippingTest {

    /** 确定性字体，其线度量和字形边界随像素大小缩放。 */
    private static final class ScalingGlyphSource implements GlyphSource {
        @Override
        public String id() {
            return "test:scaling";
        }

        @Override
        public boolean covers(int codePoint) {
            return Character.isValidCodePoint(codePoint) && codePoint != 0;
        }

        @Override
        public FontMetrics metrics(int pixelSize, boolean bold, boolean italic) {
            int ascent = Math.max(1, Math.round(pixelSize * 0.8f));
            int descent = Math.max(1, pixelSize - ascent);
            return new FontMetrics(ascent, descent, 0.0f);
        }

        @Override
        public GlyphBitmap rasterize(String cluster, int pixelSize, boolean bold, boolean italic) {
            float advance = Math.max(1.0f, pixelSize * 0.62f);
            if (cluster.isBlank()) {
                return new GlyphBitmap(0, 0, 0, 0, advance, new byte[0]);
            }
            int ascent = Math.max(1, Math.round(pixelSize * 0.8f));
            int width = Math.max(1, Math.round(pixelSize * 0.6f));
            int height = pixelSize;
            byte[] alpha = new byte[width * height];
            Arrays.fill(alpha, (byte) 255);
            return new GlyphBitmap(width, height, 0, ascent, advance, alpha);
        }
    }

    private static TextRenderer textRenderer() {
        return new TextRenderer(FontCatalog.of(new ScalingGlyphSource()), new GlyphAtlas(256, 2, 8));
    }

    private static TextStyle physicalStyle(UiTheme theme, UiTextRole role, float scale) {
        TextStyle base = theme.textStyle(role);
        int physicalPx = Math.max(1, Math.round(base.pixelSize() * scale));
        return new TextStyle(physicalPx, base.rgb(), 1.0f, base.bold(), base.italic(), false,
                base.scale(), base.lineGap());
    }

    private static float physicalHeight(TextRenderer renderer, UiTheme theme, UiTextRole role, float scale) {
        return renderer.measureHeight("Ag", physicalStyle(theme, role, scale)) / scale;
    }

    @Test
    void wrappedHeightMatchesPhysicalFontMetricsAtEveryScaleAndTheme() {
        String text = "客户端网络渲染尚未提供\n第二行 gypq";
        float maxWidth = 110.0f;
        for (UiTheme theme : UiTheme.BUILT_IN) {
            for (float scale : new float[] {1.0f, 1.5f, 2.0f}) {
                TextRenderer renderer = textRenderer();
                UiViewport viewport = UiViewport.of(Math.round(960.0f * scale), Math.round(540.0f * scale), scale);
                UiPainter painter = new UiPainter(new UiCanvas(viewport.framebufferWidth(),
                        viewport.framebufferHeight()), renderer, theme, viewport, UiStrings.simplifiedChinese());
                float measured = painter.wrappedHeight(text, UiTextRole.CAPTION, maxWidth);
                TextStyle style = physicalStyle(theme, UiTextRole.CAPTION, scale);
                TextLayout layout = renderer.layout(text, style, maxWidth * scale, true);
                assertEquals(layout.height() / scale, measured, 0.002f,
                        "wrapped height must match physical font metrics for " + theme.id() + "@" + scale);
                for (TextLayout.Line line : layout.lines()) {
                    for (TextLayout.PlacedGlyph glyph : line.glyphs()) {
                        if (!glyph.visible()) {
                            continue;
                        }
                        float top = line.baseline() + glyph.y();
                        float bottom = top + glyph.slot().height();
                        assertTrue(top >= -0.01f, "glyph rises above layout at " + theme.id() + "@" + scale);
                        assertTrue(bottom <= layout.height() + 0.01f,
                                "glyph descends below layout at " + theme.id() + "@" + scale);
                    }
                }
            }
        }
    }

    @Test
    void tooltipBodyHeightIncludesCompleteScaledMultilineText() {
        String title = "多人游戏";
        String body = "客户端网络渲染尚未提供\n第二行 gypq";
        for (UiTheme theme : UiTheme.BUILT_IN) {
            for (float scale : new float[] {1.0f, 1.5f, 2.0f}) {
                TextRenderer renderer = textRenderer();
                int width = Math.round(960.0f * scale);
                int height = Math.round(540.0f * scale);
                UiViewport viewport = UiViewport.of(width, height, scale);
                UiCanvas canvas = new UiCanvas(width, height);
                UiPainter painter = new UiPainter(canvas, renderer, theme, viewport, UiStrings.simplifiedChinese());
                UiButton target = UiButton.secondary(title, null);
                target.tooltipTitle(title);
                target.tooltip(body);
                UiOverlayPainter.drawTooltip(painter, theme, viewport, target, body, 12.0f, 12.0f);
                UiMesh mesh = UiMesh.of(canvas);
                assertFalse(mesh.isEmpty());

                float pad = theme.spacing().sm();
                float maxWidth = Math.min(340.0f, Math.max(120.0f, viewport.virtualWidth() - 16.0f));
                float contentMax = maxWidth - pad * 2.0f;
                float titleHeight = physicalHeight(renderer, theme, UiTextRole.LABEL, scale) + 2.0f;
                float bodyHeight = 0.0f;
                for (String line : body.split("\\n")) {
                    bodyHeight += renderer.layout(line, physicalStyle(theme, UiTextRole.CAPTION, scale),
                            Math.max(40.0f, contentMax) * scale, true).height() / scale + 1.0f;
                }
                float expectedPanel = pad * 1.25f + titleHeight + 3.0f + bodyHeight + pad * 0.75f;
                float[] solid = boundsPixels(mesh.solid(), width, height);
                float actualPanelHeight = (solid[3] - solid[1]) / scale;
                assertTrue(actualPanelHeight >= expectedPanel - 1.5f,
                        "tooltip panel must fit complete title and body at " + theme.id() + "@" + scale
                                + " (actual " + actualPanelHeight + ", expected " + expectedPanel + ")");
                float[] text = textBoundsPixels(mesh, width, height);
                assertTrue(text[1] >= solid[1] - 2.0f);
                assertTrue(text[3] <= solid[3] + 2.0f);
                assertTrue(text[1] >= 0.0f && text[2] <= width + 0.5f && text[3] <= height + 0.5f);
            }
        }
    }

    @Test
    void titleScreenMultiplayerSubtitleAndTooltipAreCompleteAcrossThemesLanguagesAndDpi() {
        List<Object[]> configs = new ArrayList<>();
        for (UiTheme theme : UiTheme.BUILT_IN) {
            configs.add(new Object[] {theme, UiStrings.SIMPLIFIED_CHINESE, 1.5f});
            configs.add(new Object[] {theme, UiStrings.ENGLISH, 1.5f});
        }
        configs.add(new Object[] {UiTheme.LIGHT, UiStrings.SIMPLIFIED_CHINESE, 1.0f});
        configs.add(new Object[] {UiTheme.LIGHT, UiStrings.SIMPLIFIED_CHINESE, 2.0f});
        for (Object[] config : configs) {
            UiTheme theme = (UiTheme) config[0];
            String language = (String) config[1];
            float scale = (Float) config[2];
            TextRenderer renderer = textRenderer();
            int width = Math.round(960.0f * scale);
            int height = Math.round(540.0f * scale);
            UiViewport viewport = UiViewport.of(width, height, scale);
            UiStrings strings = UiStrings.of(language);
            UiHost host = new UiHost(theme, viewport, strings);
            host.setReducedMotion(true);
            host.setTextRenderer(renderer);
            host.pushImmediate(new TitleScreen("Alpha", 42L, 3, "1.0", null, null, null, null));
            UiCanvas canvas = new UiCanvas(width, height);
            host.draw(canvas, renderer);
            UiMesh mesh = UiMesh.of(canvas);

            UiRect button = node(host, "title.multiplayer").bounds();
            float labelHeight = physicalHeight(renderer, theme, UiTextRole.LABEL, scale);
            float captionHeight = physicalHeight(renderer, theme, UiTextRole.CAPTION, scale);
            assertTrue(button.height() >= labelHeight + theme.spacing().xxs() + captionHeight,
                    "button must fit both title and subtitle for " + theme.id() + "/" + language + "@" + scale);

            float px0 = Math.round(button.x() * scale) - 2.0f;
            float py0 = Math.round(button.y() * scale) - 2.0f;
            float px1 = Math.round(button.x1() * scale) + 2.0f;
            float py1 = Math.round(button.y1() * scale) + 2.0f;
            float[] inside = textBoundsInRect(mesh, width, height, px0 - 2.0f, py0 - 6.0f,
                    px1 + 2.0f, py1 + 6.0f);
            assertTrue(inside[2] > inside[0] && inside[3] > inside[1], "button text must be rendered");
            assertTrue(inside[1] >= py0 - 1.0f, "title text rises above button");
            assertTrue(inside[3] <= py1 + 1.0f, "subtitle text descends below button");
            assertTrue(inside[3] > button.centerY() * scale + 1.0f,
                    "subtitle glyphs must occupy the lower half of the button");

            host.pointerMove(button.centerX(), button.centerY(), false, false, false);
            host.update(0.01f);
            assertTrue(host.tooltipVisible(), "disabled multiplayer tooltip must open on hover");
            assertEquals(strings.text("title.multiplayer.reason"), host.visibleTooltipText());
            UiCanvas hoverCanvas = new UiCanvas(width, height);
            host.draw(hoverCanvas, renderer);
            UiMesh hoverMesh = UiMesh.of(hoverCanvas);
            assertTrue(hoverMesh.solid().vertexCount() > mesh.solid().vertexCount(),
                    "tooltip geometry must be drawn above the title screen");
            float[] allText = textBoundsPixels(hoverMesh, width, height);
            assertTrue(allText[0] >= 0.0f && allText[1] >= 0.0f);
            assertTrue(allText[2] <= width + 0.5f && allText[3] <= height + 0.5f);
        }
    }

    @Test
    void listRowTitleAndSubtitleFitMeasuredHeightAndBounds() {
        for (UiTheme theme : UiTheme.BUILT_IN) {
            for (float scale : new float[] {1.0f, 1.5f, 2.0f}) {
                TextRenderer renderer = textRenderer();
                int width = Math.round(960.0f * scale);
                int height = Math.round(540.0f * scale);
                UiHost host = new UiHost(theme, UiViewport.of(width, height, scale), UiStrings.simplifiedChinese());
                host.setReducedMotion(true);
                host.setTextRenderer(renderer);
                UiListRow row = new UiListRow("多人游戏", "客户端网络渲染尚未提供", "", "", null);
                row.id("row").width(320.0f);
                UiColumn root = new UiColumn(10.0f).padding(24.0f);
                root.add(row);
                host.pushImmediate(new TestScreen("row.screen", () -> root));
                UiCanvas canvas = new UiCanvas(width, height);
                host.draw(canvas, renderer);
                UiMesh mesh = UiMesh.of(canvas);

                UiRect bounds = row.bounds();
                float bodyHeight = physicalHeight(renderer, theme, UiTextRole.BODY, scale);
                float captionHeight = physicalHeight(renderer, theme, UiTextRole.CAPTION, scale);
                float expected = Math.max(44.0f, bodyHeight + theme.spacing().xxs() + captionHeight
                        + theme.spacing().md());
                assertTrue(bounds.height() >= expected - 0.01f,
                        "list row must fit title and subtitle for " + theme.id() + "@" + scale);
                float px0 = Math.round(bounds.x() * scale) - 2.0f;
                float py0 = Math.round(bounds.y() * scale) - 2.0f;
                float px1 = Math.round(bounds.x1() * scale) + 2.0f;
                float py1 = Math.round(bounds.y1() * scale) + 2.0f;
                float[] text = textBoundsInRect(mesh, width, height, px0 - 2.0f, py0 - 6.0f,
                        px1 + 2.0f, py1 + 6.0f);
                assertTrue(text[2] > text[0] && text[3] > text[1]);
                assertTrue(text[1] >= py0 - 1.0f);
                assertTrue(text[3] <= py1 + 1.0f);
                assertTrue(text[3] > bounds.centerY() * scale + 1.0f);
            }
        }
    }

    @Test
    void textOcclusionRemovesUnderlyingGlyphAreaWithoutAffectingPopupText() {
        TextRenderer renderer = textRenderer();
        UiTheme theme = UiTheme.LIGHT;
        int width = 960;
        int height = 540;
        UiViewport viewport = UiViewport.of(width, height, 1.0f);
        String text = "多人游戏客户端";
        UiCanvas reference = new UiCanvas(width, height);
        UiPainter referencePainter = new UiPainter(reference, renderer, theme, viewport,
                UiStrings.simplifiedChinese());
        referencePainter.text(text, 80.0f, 80.0f, UiTextRole.HEADING, theme.palette().text(), 1.0f,
                dev.modvoxel.client.text.TextAlignment.LEFT);
        UiMesh referenceMesh = UiMesh.of(reference);
        float[] referenceBounds = textBoundsPixels(referenceMesh, width, height);
        assertTrue(referenceBounds[2] > referenceBounds[0]);

        float ox0 = (referenceBounds[0] + referenceBounds[2]) * 0.5f - 12.0f;
        float oy0 = (referenceBounds[1] + referenceBounds[3]) * 0.5f - 8.0f;
        UiRect occlusion = new UiRect(ox0, oy0, 24.0f, 16.0f);
        UiCanvas canvas = new UiCanvas(width, height);
        UiPainter painter = new UiPainter(canvas, renderer, theme, viewport, UiStrings.simplifiedChinese());
        painter.setTextOcclusion(occlusion);
        painter.text(text, 80.0f, 80.0f, UiTextRole.HEADING, theme.palette().text(), 1.0f,
                dev.modvoxel.client.text.TextAlignment.LEFT);
        painter.setTextOcclusion(null);
        UiMesh mesh = UiMesh.of(canvas);
        float[] occluded = textBoundsPixels(mesh, width, height);
        assertTrue(occluded[0] < referenceBounds[0] + 1.0f || occluded[2] > referenceBounds[2] - 1.0f);
        boolean sawOutside = false;
        for (UiMesh.TextPage page : mesh.textPages()) {
            MeshData pageMesh = page.mesh();
            int stride = pageMesh.layout().floatsPerVertex();
            float[] vertices = pageMesh.vertexData();
            for (int index = 0; index < pageMesh.vertexCount(); index++) {
                float x = (vertices[index * stride] + 1.0f) * 0.5f * width;
                float y = (1.0f - vertices[index * stride + 1]) * 0.5f * height;
                boolean inside = x > occlusion.x() + 0.01f && x < occlusion.x1() - 0.01f
                        && y > occlusion.y() + 0.01f && y < occlusion.y1() - 0.01f;
                assertFalse(inside, "text vertices must not remain inside the popup occlusion rect");
                sawOutside |= !inside;
            }
        }
        assertTrue(sawOutside);

        UiCanvas hidden = new UiCanvas(width, height);
        UiPainter hiddenPainter = new UiPainter(hidden, renderer, theme, viewport, UiStrings.simplifiedChinese());
        hiddenPainter.setTextOcclusion(new UiRect(0.0f, 0.0f, width, height));
        hiddenPainter.text(text, 80.0f, 80.0f, UiTextRole.HEADING, theme.palette().text(), 1.0f,
                dev.modvoxel.client.text.TextAlignment.LEFT);
        hiddenPainter.setTextOcclusion(null);
        assertTrue(UiMesh.of(hidden).textPages().isEmpty(), "fully occluded text emits no glyph quads");
    }

    private static float[] boundsPixels(MeshData mesh, int width, int height) {
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        if (mesh == null || mesh.vertexCount() == 0) {
            return bounds;
        }
        int stride = mesh.layout().floatsPerVertex();
        float[] vertices = mesh.vertexData();
        for (int index = 0; index < mesh.vertexCount(); index++) {
            float ndcX = vertices[index * stride];
            float ndcY = vertices[index * stride + 1];
            float x = (ndcX + 1.0f) * 0.5f * width;
            float y = (1.0f - ndcY) * 0.5f * height;
            bounds[0] = Math.min(bounds[0], x);
            bounds[1] = Math.min(bounds[1], y);
            bounds[2] = Math.max(bounds[2], x);
            bounds[3] = Math.max(bounds[3], y);
        }
        return bounds;
    }

    private static float[] textBoundsPixels(UiMesh mesh, int width, int height) {
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (UiMesh.TextPage page : mesh.textPages()) {
            float[] pageBounds = boundsPixels(page.mesh(), width, height);
            bounds[0] = Math.min(bounds[0], pageBounds[0]);
            bounds[1] = Math.min(bounds[1], pageBounds[1]);
            bounds[2] = Math.max(bounds[2], pageBounds[2]);
            bounds[3] = Math.max(bounds[3], pageBounds[3]);
        }
        return bounds;
    }

    private static float[] textBoundsInRect(UiMesh mesh, int width, int height,
            float x0, float y0, float x1, float y1) {
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (UiMesh.TextPage page : mesh.textPages()) {
            MeshData pageMesh = page.mesh();
            int stride = pageMesh.layout().floatsPerVertex();
            float[] vertices = pageMesh.vertexData();
            for (int index = 0; index < pageMesh.vertexCount(); index++) {
                float ndcX = vertices[index * stride];
                float ndcY = vertices[index * stride + 1];
                float x = (ndcX + 1.0f) * 0.5f * width;
                float y = (1.0f - ndcY) * 0.5f * height;
                if (x >= x0 && x <= x1 && y >= y0 && y <= y1) {
                    bounds[0] = Math.min(bounds[0], x);
                    bounds[1] = Math.min(bounds[1], y);
                    bounds[2] = Math.max(bounds[2], x);
                    bounds[3] = Math.max(bounds[3], y);
                }
            }
        }
        return bounds;
    }
}
