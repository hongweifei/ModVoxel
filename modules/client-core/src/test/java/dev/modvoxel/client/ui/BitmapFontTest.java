package dev.modvoxel.client.ui;

import dev.modvoxel.render.mesh.MeshData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BitmapFontTest {

    private static boolean hasLitPixel(int[] glyph) {
        for (int row : glyph) {
            if (row != 0) {
                return true;
            }
        }
        return false;
    }

    @Test
    void glyphTableCoversAsciiAndMeasuresScaledText() {
        coversPrintableAsciiWithDeterministicGlyphTable();
        measuresTextAndValidatesScale();
    }

    @Test
    void canvasClippingAndPrimitivesStayWithinBounds() {
        clippedCircleStaysInsideClipBounds();
        canvasClipsAndBuildsRectsTrianglesAndCircles();
    }

    private void coversPrintableAsciiWithDeterministicGlyphTable() {
        for (char character = BitmapFont.FIRST_CHAR; character <= BitmapFont.LAST_CHAR; character++) {
            assertTrue(BitmapFont.hasGlyph(character), "missing glyph for " + character);
            int[] glyph = BitmapFont.glyph(character);
            assertEquals(BitmapFont.GLYPH_HEIGHT, glyph.length);
            if (character != ' ') {
                assertTrue(hasLitPixel(glyph), "empty glyph for '" + character + "'");
            }
            for (int row : glyph) {
                assertTrue((row & ~((1 << BitmapFont.GLYPH_WIDTH) - 1)) == 0);
            }
        }
        assertFalse(hasLitPixel(BitmapFont.glyph(' ')));
        assertFalse(BitmapFont.hasGlyph('\u0001'));
        assertFalse(BitmapFont.hasGlyph('é'));
        assertEquals(BitmapFont.glyph('?'), BitmapFont.glyph('é'));
        assertEquals(BitmapFont.glyph('A')[0], BitmapFont.glyph('a')[0]);
        assertEquals(BitmapFont.glyph('Z')[6], BitmapFont.glyph('z')[6]);
    }

    private void measuresTextAndValidatesScale() {
        assertEquals(0.0f, BitmapFont.measureWidth("", 2.0f));
        assertEquals(5.0f, BitmapFont.measureWidth("A", 1.0f));
        assertEquals(11.0f, BitmapFont.measureWidth("AB", 1.0f));
        assertEquals(22.0f, BitmapFont.measureWidth("AB", 2.0f));
        assertEquals(7.0f, BitmapFont.measureHeight(1.0f));
        assertEquals(14.0f, BitmapFont.measureHeight(2.0f));
        assertThrows(IllegalArgumentException.class, () -> BitmapFont.measureWidth("A", 0.0f));
        assertThrows(IllegalArgumentException.class, () -> BitmapFont.measureWidth("A", Float.NaN));
        assertThrows(NullPointerException.class, () -> BitmapFont.measureWidth(null, 1.0f));
    }

    private void clippedCircleStaysInsideClipBounds() {
        UiCanvas canvas = new UiCanvas(100, 80);
        canvas.pushClip(20, 20, 60, 60);
        canvas.fillCircle(20, 20, 8, 0xFFFFFF, 1.0f, 12);
        assertTrue(canvas.vertexCount() > 0, "partially clipped circle emits clipped geometry");
        assertTrue(canvas.vertexCount() < 13, "partially clipped circle does not emit the full fan");
        float[] vertices = canvas.vertexDataUnsafe();
        for (int index = 0; index < canvas.vertexCount(); index++) {
            float x = (vertices[index * 6] * 0.5f + 0.5f) * 100.0f;
            float y = (1.0f - vertices[index * 6 + 1]) * 0.5f * 80.0f;
            assertTrue(x >= 20.0f - 1.0e-3f && x <= 60.0f + 1.0e-3f, "clipped x outside clip rect");
            assertTrue(y >= 20.0f - 1.0e-3f && y <= 60.0f + 1.0e-3f, "clipped y outside clip rect");
        }
        assertEquals(0, canvas.indexCount() % 3);
        int verticesBefore = canvas.vertexCount();
        canvas.fillCircle(80, 20, 4, 0xFFFFFF, 1.0f, 10);
        assertEquals(verticesBefore, canvas.vertexCount(), "fully clipped circle emits nothing");
    }

    private void canvasClipsAndBuildsRectsTrianglesAndCircles() {
        UiCanvas canvas = new UiCanvas(100, 80);
        canvas.fillRect(10, 10, 50, 30, 0xFF0000, 1.0f);
        assertEquals(4, canvas.vertexCount());
        assertEquals(6, canvas.indexCount());
        canvas.fillRect(-20, -20, 0, 0, 0xFF0000, 1.0f);
        assertEquals(4, canvas.vertexCount(), "fully clipped rect emits nothing");
        canvas.pushClip(30, 20, 60, 50);
        canvas.fillRect(10, 10, 50, 30, 0x00FF00, 1.0f);
        assertEquals(8, canvas.vertexCount(), "partially clipped rect emits clipped quad");
        canvas.resetClip();
        canvas.strokeRect(10, 10, 50, 30, 2.0f, 0x0000FF, 1.0f);
        assertEquals(8 + 16, canvas.vertexCount());
        canvas.fillTriangle(10, 60, 20, 70, 30, 60, 0xFFFFFF, 1.0f);
        assertEquals(8 + 16 + 3, canvas.vertexCount());
        canvas.fillCircle(70, 50, 8, 0xFFFFFF, 1.0f, 12);
        assertEquals(8 + 16 + 3 + 13, canvas.vertexCount());
        assertEquals(0, canvas.indexCount() % 3);
        assertNotEquals(0, canvas.toMeshData().indexCount());
        assertThrows(IllegalArgumentException.class, () -> new UiCanvas(-1, 10));
    }
}
