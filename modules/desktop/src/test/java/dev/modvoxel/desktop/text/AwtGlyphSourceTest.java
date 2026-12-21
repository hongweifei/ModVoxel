package dev.modvoxel.desktop.text;

import dev.modvoxel.client.text.FontMetrics;
import dev.modvoxel.client.text.GlyphBitmap;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AwtGlyphSourceTest {

    @Test
    void rasterizesScriptsAndProducesFiniteMetrics() {
        rasterizesLatinCjkAndHangulFromInstalledSystemFonts();
        metricsAndCombiningClusterAreFinite();
    }

    private void rasterizesLatinCjkAndHangulFromInstalledSystemFonts() {
        AwtGlyphSource source = AwtGlyphSource.createDefault();
        assertFalse(source.families().isEmpty());
        Assumptions.assumeTrue(source.covers('A'), "no Latin-capable system font");
        GlyphBitmap latin = source.rasterize("A", 24, false, false);
        assertNotNull(latin);
        assertTrue(latin.width() > 0 && latin.height() > 0);
        assertTrue(latin.advance() > 0.0f);
        assertTrue(hasCoverage(latin));
        GlyphBitmap lower = source.rasterize("a", 24, false, false);
        assertNotNull(lower);
        assertFalse(java.util.Arrays.equals(latin.alpha(), lower.alpha()), "A and a must differ");

        Assumptions.assumeTrue(source.covers('\u4F60'), "no CJK-capable system font");
        GlyphBitmap chinese = source.rasterize("\u4F60", 24, false, false);
        assertNotNull(chinese);
        assertTrue(hasCoverage(chinese));
        assertTrue(chinese.advance() >= 20.0f, "CJK glyph should be about one em wide");

        Assumptions.assumeTrue(source.covers('\uD55C'), "no Hangul-capable system font");
        GlyphBitmap hangul = source.rasterize("\uD55C", 24, false, false);
        assertNotNull(hangul);
        assertTrue(hasCoverage(hangul));
    }

    private void metricsAndCombiningClusterAreFinite() {
        AwtGlyphSource source = AwtGlyphSource.createDefault();
        FontMetrics metrics = source.metrics(18, false, false);
        assertTrue(metrics.ascent() > 0.0f);
        assertTrue(metrics.lineHeight() > 0.0f);
        GlyphBitmap combining = source.rasterize("e\u0301", 24, false, false);
        Assumptions.assumeTrue(combining != null, "font cannot shape combining cluster");
        assertTrue(hasCoverage(combining));
    }

    private static boolean hasCoverage(GlyphBitmap bitmap) {
        for (byte value : bitmap.alpha()) {
            if (value != 0) {
                return true;
            }
        }
        return false;
    }
}
