package dev.modvoxel.client.ui;

/**
 * 不确定加载指示器：带有移动亮度波的圆点。运动使用主机动画时钟，并在启用减少运动时变成静态环。
 */
public class UiSpinner extends UiNode {

    private static final int DOTS = 8;

    public UiSpinner() {
        size(24.0f, 24.0f);
    }

    public UiSpinner(float diameter) {
        size(diameter, diameter);
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float diameter = Math.min(hasFixedWidth() ? preferredWidth() : 24.0f, Math.min(availableWidth, availableHeight));
        return clampSize(diameter, diameter);
    }

    @Override
    public void draw(UiPainter painter) {
        UiRect rect = bounds();
        float radius = Math.min(rect.width(), rect.height()) * 0.5f;
        if (radius <= 1.0f) {
            return;
        }
        UiTheme theme = painter.theme();
        float centerX = rect.centerX();
        float centerY = rect.centerY();
        float dotRadius = Math.max(1.5f, radius * 0.16f);
        float orbit = radius - dotRadius;
        float phase = painter.reducedMotion() ? 0.35f : (painter.timeSeconds() * 2.4f) % 1.0f;
        int accent = theme.tone(UiTone.ACCENT);
        int muted = theme.tone(UiTone.BORDER);
        for (int index = 0; index < DOTS; index++) {
            double angle = Math.PI * 2.0 * index / DOTS;
            float px = centerX + (float) Math.cos(angle) * orbit;
            float py = centerY + (float) Math.sin(angle) * orbit;
            float distance = wrappedDistance(index / (float) DOTS, phase);
            float intensity = painter.reducedMotion() ? (index == 0 ? 1.0f : 0.35f) : (1.0f - distance);
            float alpha = 0.25f + 0.75f * Math.max(0.0f, intensity);
            int color = UiColors.mix(muted, accent, Math.max(0.0f, intensity));
            painter.circle(px, py, dotRadius, color, alpha, 10);
        }
    }

    private static float wrappedDistance(float position, float phase) {
        float delta = Math.abs(position - phase);
        return Math.min(delta, 1.0f - delta);
    }
}
