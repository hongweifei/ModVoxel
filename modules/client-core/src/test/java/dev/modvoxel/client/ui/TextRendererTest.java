package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.FontCatalog;
import dev.modvoxel.client.text.FakeGlyphSource;
import dev.modvoxel.client.text.GlyphAtlas;
import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.text.TextStyle;
import dev.modvoxel.client.text.TextMeshBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextRendererTest {

    private final TextRenderer renderer = new TextRenderer(
            FontCatalog.of(FakeGlyphSource.defaultSource()), new GlyphAtlas(64, 1, 4));
    private final TextStyle style = TextStyle.of(12, 0xFFFFFF);

    @Test
    void textShadowAndClippingRenderIntoTexturedPages() {
        textDrawsIntoTexturedTextMeshesWithoutTouchingSolidCanvas();
        shadowedTextEmitsTwoPassesOfGlyphQuads();
        clipsTextToCanvasBoundsAndKeepsTextPagesAtZeroWhenOutside();
    }

    @Test
    void selectionCaretAndUnderlineUseAtlasDecorations() {
        selectionCaretAndPreeditDecorationsUseReservedWhiteAtlasPixel();
    }

    private void textDrawsIntoTexturedTextMeshesWithoutTouchingSolidCanvas() {
        UiCanvas canvas = new UiCanvas(200, 100);
        renderer.draw(canvas, "AB", 10.0f, 10.0f, style, TextAlignment.LEFT);
        assertEquals(0, canvas.vertexCount(), "text must not use the solid HUD layout");
        assertTrue(canvas.hasText());
        UiMesh mesh = UiMesh.of(canvas);
        assertEquals(0, mesh.solid().indexCount());
        assertEquals(1, mesh.textPages().size());
        assertEquals(0, mesh.textPages().get(0).page());
        assertEquals(TextMeshBuilder.LAYOUT, mesh.textPages().get(0).mesh().layout());
        assertTrue(mesh.textPages().get(0).mesh().indexCount() > 0);
    }

    private void shadowedTextEmitsTwoPassesOfGlyphQuads() {
        UiCanvas plain = new UiCanvas(200, 100);
        renderer.draw(plain, "A", 10.0f, 10.0f, style, TextAlignment.LEFT);
        int plainText = plain.textBuilder(0).indexCount();
        UiCanvas shadowed = new UiCanvas(200, 100);
        renderer.drawShadowed(shadowed, "A", 10.0f, 10.0f, style, TextAlignment.LEFT);
        assertEquals(plainText * 2, shadowed.textBuilder(0).indexCount());
    }

    private void clipsTextToCanvasBoundsAndKeepsTextPagesAtZeroWhenOutside() {
        UiCanvas inside = new UiCanvas(200, 100);
        inside.pushClip(0, 0, 80, 80);
        renderer.draw(inside, "AB", 10.0f, 10.0f, style, TextAlignment.LEFT);
        assertTrue(inside.textBuilder(0).indexCount() > 0);

        UiCanvas outside = new UiCanvas(200, 100);
        outside.pushClip(0, 0, 10, 10);
        renderer.draw(outside, "AB", 100.0f, 100.0f, style, TextAlignment.LEFT);
        assertFalse(outside.hasText());
        assertTrue(UiMesh.of(outside).isEmpty());
    }

    private void selectionCaretAndPreeditDecorationsUseReservedWhiteAtlasPixel() {
        UiCanvas canvas = new UiCanvas(200, 100);
        var layout = renderer.layout("AB", style, 0.0f, false, 10.0f, TextAlignment.LEFT);
        renderer.drawLayout(canvas, layout, 0.0f, 10.0f, style);
        int glyphs = canvas.textBuilder(0).indexCount();
        renderer.drawSelection(canvas, layout, 0.0f, 10.0f, 0, 2, 0x33455F, 0.9f);
        renderer.drawCaret(canvas, layout, 0.0f, 10.0f, 2, 0xFFD86A, 1.0f, 2.0f);
        renderer.drawUnderline(canvas, layout, 0.0f, 10.0f, 0, 1, 0xFFD86A, 1.0f, 2.0f);
        assertTrue(canvas.textBuilder(0).indexCount() > glyphs);
        var pages = UiMesh.of(canvas).textPages();
        assertEquals(1, pages.size());
        assertEquals(TextMeshBuilder.LAYOUT, pages.get(0).mesh().layout());
    }
}
