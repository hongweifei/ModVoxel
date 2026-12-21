package dev.modvoxel.client.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextLayoutEngineTest {

    private final TextStyle style = TextStyle.of(12, 0xFFFFFF);

    private TextLayoutEngine engine() {
        return new TextLayoutEngine(
                FontCatalog.of(FakeGlyphSource.defaultSource()),
                new GlyphAtlas(64, 1, 4));
    }

    @Test
    void latinCombiningAndWrappingLayoutUsesClusterMetrics() {
        distinguishesLowerAndUpperLatinAndMeasuresMultiLineText();
        shapesCombiningClusterAndSurrogatePairAsSingleGlyphs();
        wrapsCjkAndHangulAtCharacterBoundaries();
    }

    @Test
    void caretHitTestingAndEllipsisStayWithinLayoutBounds() {
        caretAndHitTestingStayWithinLinesAndClusters();
        ellipsizeSingleLineWithoutSplittingClusters();
    }

    private void distinguishesLowerAndUpperLatinAndMeasuresMultiLineText() {
        TextLayoutEngine engine = engine();
        float lower = engine.measureWidth("a", style);
        float upper = engine.measureWidth("A", style);
        assertFalse(lower == upper, "lower and upper must have different advances");
        assertTrue(lower > 0.0f && upper > 0.0f);
        TextLayout multi = engine.layout("A\nB", style, 0.0f, false);
        assertEquals(2, multi.lineCount());
        assertEquals(multi.lineHeight() * 2, multi.height(), 1.0e-3f);
        assertEquals(1, multi.line(0).end() - multi.line(0).start());
    }

    private void shapesCombiningClusterAndSurrogatePairAsSingleGlyphs() {
        TextLayoutEngine engine = engine();
        TextLayout combining = engine.layout("e\u0301", style, 0.0f, false);
        assertEquals(1, combining.lineCount());
        assertEquals(1, combining.line(0).glyphs().size(), "combining mark must stay one cluster");
        TextLayout surrogate = engine.layout("\uD83D\uDE00", style, 0.0f, false);
        assertEquals(1, surrogate.line(0).glyphs().size(), "surrogate pair must be one glyph");
        assertEquals(2, surrogate.text().length());
    }

    private void wrapsCjkAndHangulAtCharacterBoundaries() {
        TextLayoutEngine engine = engine();
        TextLayout cjk = engine.layout("你好世界", style, 18.0f, true);
        assertEquals(2, cjk.lineCount());
        assertEquals(2, cjk.line(0).end() - cjk.line(0).start());
        assertEquals(2, cjk.line(1).end() - cjk.line(1).start());
        TextLayout hangul = engine.layout("한국어", style, 18.0f, true);
        assertTrue(hangul.lineCount() >= 2);
        for (TextLayout.Line line : hangul.lines()) {
            assertTrue(line.width() <= 18.0f + 1.0e-3f, "wrapped line exceeded limit: " + line.width());
        }
    }

    private void caretAndHitTestingStayWithinLinesAndClusters() {
        TextLayoutEngine engine = engine();
        TextLayout layout = engine.layout("AB", style, 0.0f, false, 10.0f, TextAlignment.LEFT);
        float[] start = layout.caretPosition(0);
        float[] end = layout.caretPosition(2);
        assertTrue(end[0] >= start[0]);
        assertEquals(0, layout.caretIndexAt(start[0], start[1] + layout.lineHeight() * 0.2f));
        assertEquals(2, layout.caretIndexAt(end[0] + 50.0f, end[1] + layout.lineHeight() * 0.2f));
    }

    private void ellipsizeSingleLineWithoutSplittingClusters() {
        TextLayoutEngine engine = engine();
        String longCjk = "你好世界你好世界你好世界";
        String result = engine.ellipsize(longCjk, style, 12.0f);
        assertTrue(engine.measureWidth(result, style) <= 12.0f + 1.0e-3f);
        assertTrue(result.endsWith("\u2026"));
        assertThrows(NullPointerException.class, () -> engine.ellipsize(null, style, 10.0f));
    }
}
