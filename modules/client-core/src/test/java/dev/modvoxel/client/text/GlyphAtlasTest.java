package dev.modvoxel.client.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlyphAtlasTest {

    @Test
    void glyphPackingDirtyRectsPaginationAndValidation() {
        packsGlyphsClampsUVsAndTracksDirtyRects();
        resetsWhenPagesAreExhaustedOutsideAFrame();
        rejectsResetDuringActiveFrameAndOversizedGlyphs();
    }

    private void packsGlyphsClampsUVsAndTracksDirtyRects() {
        GlyphAtlas atlas = new GlyphAtlas(64, 1, 4);
        GlyphSource source = FakeGlyphSource.defaultSource();
        GlyphSlot first = atlas.glyph(source, "A", 12, false, false);
        assertNotNull(first);
        assertTrue(first.hasBitmap());
        assertEquals(0, first.page());
        assertTrue(first.u0() >= 0.0f && first.v0() >= 0.0f);
        assertTrue(first.u1() <= 1.0f && first.v1() <= 1.0f);
        assertTrue(first.u1() > first.u0());
        assertTrue(first.v1() > first.v0());
        GlyphSlot second = atlas.glyph(source, "A", 12, false, false);
        assertSame(first, second, "cached glyphs must be stable");
        assertEquals(1, atlas.pageCount());
        GlyphAtlas.DirtyRect dirty = atlas.consumeDirty().get(0);
        assertEquals(64, dirty.width());
        assertEquals(64, dirty.height());
        assertEquals(64 * 64, atlas.copyRegion(dirty).length);
        assertTrue(atlas.consumeDirty().isEmpty());
    }

    private void resetsWhenPagesAreExhaustedOutsideAFrame() {
        GlyphAtlas atlas = new GlyphAtlas(32, 0, 1);
        GlyphSource source = FakeGlyphSource.defaultSource();
        for (int index = 0; index < 64; index++) {
            assertNotNull(atlas.glyph(source, "g" + index, 8, false, false));
        }
        assertTrue(atlas.resets() >= 1);
        atlas.reset();
        assertEquals(0, atlas.cachedGlyphCount());
        assertEquals(1, atlas.pageCount());
        assertFalse(atlas.consumeDirty().isEmpty());
        assertNotNull(atlas.glyph(source, "字", 8, false, false));
    }

    private void rejectsResetDuringActiveFrameAndOversizedGlyphs() {
        GlyphAtlas atlas = new GlyphAtlas(32, 0, 1);
        atlas.reset();
        atlas.beginFrame();
        try {
            assertThrows(IllegalStateException.class, () -> atlas.reset());
        } finally {
            atlas.endFrame();
        }
        GlyphSource source = new FakeGlyphSource("wide") {
            @Override
            public GlyphBitmap rasterize(String cluster, int pixelSize, boolean bold, boolean italic) {
                return new GlyphBitmap(40, 40, 0, 0, 40f, new byte[40 * 40]);
            }
        };
        assertThrows(IllegalStateException.class, () -> atlas.glyph(source, "X", 8, false, false));
    }
}
