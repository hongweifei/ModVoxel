package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * 键绑定捕获按钮。当捕获处于活动状态时，通过 {@code onRebind} 报告下一个非修饰键按下情况；Esc 取消。捕获状态归界面模型所有，因此可以重建按钮，而不会丢失待处理的捕获。
 */
public class UiKeybindButton extends UiNode {

    private final String actionId;
    private final String keyName;
    private final boolean capturing;
    private final Runnable onStartCapture;
    private final Runnable onCancelCapture;
    private final Consumer<String> onRebind;

    public UiKeybindButton(
            String actionId,
            String keyName,
            boolean capturing,
            Runnable onStartCapture,
            Runnable onCancelCapture,
            Consumer<String> onRebind) {
        this.actionId = Objects.requireNonNull(actionId, "actionId");
        this.keyName = keyName == null ? "" : keyName;
        this.capturing = capturing;
        this.onStartCapture = onStartCapture;
        this.onCancelCapture = onCancelCapture;
        this.onRebind = onRebind;
        accessibility("button", actionId + " " + this.keyName);
        width(150.0f);
        height(40.0f);
    }

    public String actionId() {
        return actionId;
    }

    public boolean capturing() {
        return capturing;
    }

    @Override
    public boolean focusable() {
        return true;
    }

    @Override
    public boolean interactive() {
        return true;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        UiTheme theme = ctx.theme();
        float height = Math.max(theme.controls().buttonHeight(), theme.controls().minTouchTarget());
        return clampSize(Math.min(availableWidth, hasFixedWidth() ? preferredWidth() : 150.0f), height);
    }

    @Override
    public void draw(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        float radius = theme.radii().sm();
        float hover = ease(hoverProgress());
        float press = ease(pressProgress());
        int background = UiColors.mix(palette.surfaceRaised(), palette.hover(), hover);
        background = UiColors.mix(background, palette.pressed(), press);
        int border = painter.isFocused(this) || capturing ? palette.focus() : palette.border();
        if (!enabled()) {
            background = palette.disabledSurface();
            border = palette.border();
        }
        if (capturing) {
            float pulse = painter.reducedMotion() ? 0.5f : 0.5f + 0.5f * (float) Math.sin(painter.timeSeconds() * 6.0);
            background = UiColors.mix(background, palette.accent(), 0.12f + 0.10f * pulse);
        }
        painter.fillRound(rect, radius, background, 0.96f);
        painter.strokeRound(rect, radius, theme.borders().regular(), border, 1.0f);
        String text = capturing ? "PRESS A KEY\u2026" : keyName;
        int textColor = !enabled() ? palette.disabledText()
                : (capturing ? palette.accent() : palette.text());
        painter.textClipped(text, rect.x() + theme.spacing().sm(),
                rect.centerY() - painter.measureHeight(UiTextRole.LABEL) * 0.5f,
                rect.width() - theme.spacing().sm() * 2.0f, UiTextRole.LABEL, textColor, 1.0f, TextAlignment.CENTER);
        float focus = Math.max(focusProgress(), painter.isFocused(this) ? 1.0f : 0.0f);
        if (focus > 0.0f) {
            painter.strokeRound(new UiRect(rect.x() - 2.0f, rect.y() - 2.0f, rect.width() + 4.0f, rect.height() + 4.0f),
                    radius + 2.0f, theme.controls().focusRingWidth(), palette.focus(), focus * 0.6f);
        }
    }

    @Override
    public boolean onPointer(UiPointerEvent event) {
        return enabled() && event.type() == UiPointerEvent.Type.PRESS && event.button() == UiPointerEvent.Button.LEFT;
    }

    @Override
    public boolean onClick(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        if (capturing) {
            if (onCancelCapture != null) {
                onCancelCapture.run();
            }
        } else if (onStartCapture != null) {
            onStartCapture.run();
        }
        return true;
    }

    @Override
    public boolean onKey(UiKeyEvent event) {
        if (!capturing) {
            return false;
        }
        if (event.key() == UiKey.ESCAPE) {
            if (onCancelCapture != null) {
                onCancelCapture.run();
            }
            return true;
        }
        String raw = event.rawName();
        if (raw.isEmpty() || isModifier(raw)) {
            return true;
        }
        if (event.repeat()) {
            return true;
        }
        if (onRebind != null) {
            onRebind.accept(normalizeKeyName(raw));
        }
        return true;
    }

    private static boolean isModifier(String raw) {
        String upper = raw.toUpperCase(java.util.Locale.ROOT);
        return upper.contains("SHIFT") || upper.contains("CONTROL") || upper.contains("CTRL")
                || upper.contains("ALT") || upper.contains("SUPER") || upper.contains("META");
    }

    private static String normalizeKeyName(String raw) {
        String trimmed = raw.trim();
        if (trimmed.length() == 1) {
            return trimmed.toUpperCase(java.util.Locale.ROOT);
        }
        return trimmed.toUpperCase(java.util.Locale.ROOT);
    }

    @Override
    public boolean onActivate() {
        return onClick(UiPointerEvent.press(bounds().centerX(), bounds().centerY(),
                UiPointerEvent.Button.LEFT, false, false, false));
    }
}
