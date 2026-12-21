package dev.modvoxel.client.ui;

/** 带选择环的只读颜色预览样本（例如主题预览或方块颜色）。 */
public class UiColorSwatch extends UiNode {

    private final int rgb;
    private final boolean selected;
    private final String label;

    public UiColorSwatch(int rgb, String label, boolean selected) {
        this.rgb = rgb & 0xFFFFFF;
        this.label = label == null ? "" : label;
        this.selected = selected;
        size(28.0f, 28.0f);
        accessibility("img", this.label);
    }

    public int rgb() {
        return rgb;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float size = Math.min(hasFixedWidth() ? preferredWidth() : 28.0f, Math.min(availableWidth, availableHeight));
        return clampSize(size, size);
    }

    @Override
    public void draw(UiPainter painter) {
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        UiTheme theme = painter.theme();
        float radius = theme.radii().sm();
        if (selected) {
            painter.strokeRound(new UiRect(rect.x() - 3.0f, rect.y() - 3.0f, rect.width() + 6.0f, rect.height() + 6.0f),
                    radius + 2.0f, theme.controls().focusRingWidth(), theme.tone(UiTone.FOCUS), 1.0f);
        }
        painter.fillRound(rect, radius, rgb, 1.0f);
        painter.strokeRound(rect, radius, theme.borders().regular(), theme.tone(UiTone.BORDER_STRONG), 0.9f);
    }
}
