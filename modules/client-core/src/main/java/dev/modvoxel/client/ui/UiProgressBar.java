package dev.modvoxel.client.ui;

/** 确定带有可选标签/值标题的进度条。 */
public class UiProgressBar extends UiNode {

    private float value;
    private float maximum = 1.0f;
    private UiTone tone = UiTone.ACCENT;
    private String label = "";
    private String valueText = "";

    public UiProgressBar() {
        width(200.0f);
        accessibility("progressbar", "");
    }

    public UiProgressBar value(float newValue) {
        this.value = newValue;
        return this;
    }

    public UiProgressBar maximum(float newMaximum) {
        if (!Float.isFinite(newMaximum) || newMaximum <= 0.0f) {
            throw new IllegalArgumentException("Progress maximum must be positive and finite");
        }
        this.maximum = newMaximum;
        return this;
    }

    public UiProgressBar tone(UiTone newTone) {
        this.tone = java.util.Objects.requireNonNull(newTone, "tone");
        return this;
    }

    public UiProgressBar label(String newLabel) {
        this.label = newLabel == null ? "" : newLabel;
        refreshAccessibility();
        return this;
    }

    public UiProgressBar valueText(String newValueText) {
        this.valueText = newValueText == null ? "" : newValueText;
        refreshAccessibility();
        return this;
    }

    private void refreshAccessibility() {
        String text = (label + " " + valueText).trim();
        accessibility("progressbar", text.isEmpty() ? Math.round(fraction() * 100.0f) + "%" : text);
    }

    /** {@code [0, 1]} 的标准化进度。 */
    public float fraction() {
        if (maximum <= 0.0f) {
            return 0.0f;
        }
        float ratio = value / maximum;
        return Math.max(0.0f, Math.min(1.0f, ratio));
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float width = Math.min(availableWidth, hasFixedWidth() ? preferredWidth() : Math.max(120.0f, availableWidth));
        float height = 10.0f;
        if (!label.isEmpty() || !valueText.isEmpty()) {
            height += ctx.textHeight(UiTextRole.CAPTION) + ctx.theme().spacing().xs();
        }
        return clampSize(width, height);
    }

    @Override
    public void draw(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        float captionHeight = 0.0f;
        if (!label.isEmpty() || !valueText.isEmpty()) {
            captionHeight = painter.measureHeight(UiTextRole.CAPTION);
            float textY = rect.y();
            if (!label.isEmpty()) {
                painter.textClipped(label, rect.x(), textY, rect.width() * 0.7f, UiTextRole.CAPTION,
                        theme.tone(UiTone.DEFAULT), 1.0f, dev.modvoxel.client.text.TextAlignment.LEFT);
            }
            if (!valueText.isEmpty()) {
                painter.textClipped(valueText, rect.x(), textY, rect.width(), UiTextRole.CAPTION,
                        theme.tone(UiTone.MUTED), 1.0f, dev.modvoxel.client.text.TextAlignment.RIGHT);
            }
            captionHeight += theme.spacing().xs();
        }
        float trackHeight = 8.0f;
        float trackY = rect.y() + captionHeight + (rect.height() - captionHeight - trackHeight) * 0.5f;
        UiRect track = new UiRect(rect.x(), trackY, rect.width(), trackHeight);
        float radius = trackHeight * 0.5f;
        painter.fillRound(track, radius, theme.palette().surfaceSunken(), 0.95f);
        painter.strokeRound(track, radius, theme.borders().hairline(), theme.palette().border(), 0.8f);
        float fraction = fraction();
        if (fraction > 0.0f) {
            float fillWidth = Math.max(trackHeight, track.width() * fraction);
            fillWidth = Math.min(track.width(), fillWidth);
            int color = !enabled() ? theme.palette().disabledText() : theme.tone(tone);
            painter.fillRound(new UiRect(track.x(), track.y(), fillWidth, track.height()), radius, color, 1.0f);
        }
    }
}
