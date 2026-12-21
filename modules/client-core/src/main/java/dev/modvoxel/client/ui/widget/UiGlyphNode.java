package dev.modvoxel.client.ui.widget;

import dev.modvoxel.client.ui.UiGlyph;
import dev.modvoxel.client.ui.UiGlyphs;
import dev.modvoxel.client.ui.UiLayoutContext;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiPainter;
import dev.modvoxel.client.ui.UiSize;
import dev.modvoxel.client.ui.UiTone;

/** 小语义向量字形用于标题、统计卡和紧凑操作行。 */
public final class UiGlyphNode extends UiNode {

    private final UiGlyph glyph;
    private final UiTone tone;

    public UiGlyphNode(UiGlyph glyph, float width, float height, UiTone tone) {
        this.glyph = glyph;
        this.tone = tone == null ? UiTone.ACCENT : tone;
        size(width, height);
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float w = hasFixedWidth() ? preferredWidth() : 20.0f;
        float h = hasFixedHeight() ? preferredHeight() : 20.0f;
        return clampSize(Math.min(w, availableWidth), Math.min(h, availableHeight));
    }

    @Override
    public void draw(UiPainter painter) {
        UiGlyphs.draw(painter, glyph, bounds(), painter.theme().tone(tone), 1.0f);
    }
}
