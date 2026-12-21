package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 带有标签、格式化值文本和步骤捕捉的水平滑块。鼠标/触摸按下并拖动不断更新数值；键盘左/右/上/下步进（Shift = 5 步），Page 键跳转 10 步，Home/End
 * 到达边界。等宽命中几何体由绘制和输入共享。
 */
public class UiSlider extends UiNode {

    private String label;
    private final float min;
    private final float max;
    private final float step;
    private float value;
    private final Consumer<Float> onChange;
    private final Function<Float, String> formatter;
    private UiTone tone = UiTone.ACCENT;
    private boolean showValue = true;

    public UiSlider(String label, float min, float max, float step, float value, Consumer<Float> onChange) {
        this(label, min, max, step, value, onChange, null);
    }

    public UiSlider(String label, float min, float max, float step, float value, Consumer<Float> onChange,
            Function<Float, String> formatter) {
        this.label = label == null ? "" : label;
        if (!Float.isFinite(min) || !Float.isFinite(max) || max <= min) {
            throw new IllegalArgumentException("Slider range must be finite with max > min");
        }
        if (!Float.isFinite(step) || step <= 0.0f) {
            throw new IllegalArgumentException("Slider step must be finite and positive");
        }
        this.min = min;
        this.max = max;
        this.step = step;
        this.value = snap(value);
        this.onChange = onChange;
        this.formatter = formatter;
        accessibility("slider", this.label);
        grow(1.0f);
    }

    public UiSlider tone(UiTone value) {
        this.tone = Objects.requireNonNull(value, "tone");
        return this;
    }

    /** 替换轨道上方显示的标题（和界面-阅读器标签）。 */
    public UiSlider label(String value) {
        this.label = value == null ? "" : value;
        accessibility("slider", this.label);
        return this;
    }

    public UiSlider showValue(boolean value) {
        this.showValue = value;
        return this;
    }

    public float value() {
        return value;
    }

    public String valueText() {
        if (formatter != null) {
            return formatter.apply(value);
        }
        if (Math.abs(value - Math.round(value)) < 1.0e-4f) {
            return Integer.toString(Math.round(value));
        }
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    private float snap(float raw) {
        float clamped = Math.max(min, Math.min(max, raw));
        float steps = Math.round((clamped - min) / step);
        return Math.max(min, Math.min(max, min + steps * step));
    }

    /** 以编程方式设置值而不触发更改回调。 */
    public UiSlider setValueSilently(float newValue) {
        this.value = snap(newValue);
        return this;
    }

    public void setValue(float newValue) {
        float snapped = snap(newValue);
        if (Math.abs(snapped - value) < 1.0e-5f) {
            return;
        }
        value = snapped;
        if (onChange != null) {
            onChange.accept(value);
        }
    }

    private static final float THUMB_RADIUS = 8.0f;
    private static final float TRACK_HEIGHT = 6.0f;
    private static final float CAPTION_HEIGHT = 18.0f;

    private boolean hasCaption() {
        return !label.isEmpty() || showValue;
    }

    private UiRect trackRect() {
        UiRect rect = bounds();
        float top = hasCaption() ? rect.y() + CAPTION_HEIGHT + 4.0f : rect.y();
        float height = rect.y1() - top;
        float centerY = top + height * 0.5f;
        float x0 = rect.x() + THUMB_RADIUS;
        float x1 = rect.x1() - THUMB_RADIUS;
        return new UiRect(x0, centerY - TRACK_HEIGHT * 0.5f, Math.max(0.0f, x1 - x0), TRACK_HEIGHT);
    }

    private float ratio() {
        return (value - min) / (max - min);
    }

    private float thumbX() {
        UiRect track = trackRect();
        return track.x() + track.width() * ratio();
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
        float height = Math.max(theme.controls().minTouchTarget(), hasCaption() ? CAPTION_HEIGHT + 24.0f : 36.0f);
        float natural = Math.max(160.0f, ctx.textWidth(label, UiTextRole.LABEL) + ctx.textWidth(valueText(), UiTextRole.CAPTION) + 40.0f);
        float width = hasFixedWidth() ? Math.min(preferredWidth(), availableWidth) : Math.min(availableWidth, natural);
        return clampSize(width, height);
    }

    @Override
    public void draw(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        if (hasCaption()) {
            float captionY = rect.y() + (CAPTION_HEIGHT - painter.measureHeight(UiTextRole.CAPTION)) * 0.5f;
            if (!label.isEmpty()) {
                painter.textClipped(label, rect.x(), captionY, rect.width() * 0.72f, UiTextRole.LABEL,
                        enabled() ? palette.text() : palette.disabledText(), 1.0f, TextAlignment.LEFT);
            }
            if (showValue) {
                painter.textClipped(valueText(), rect.x(), captionY, rect.width(), UiTextRole.CAPTION,
                        enabled() ? palette.textMuted() : palette.disabledText(), 1.0f, TextAlignment.RIGHT);
            }
        }
        UiRect track = trackRect();
        float radius = TRACK_HEIGHT * 0.5f;
        float hover = ease(hoverProgress());
        float press = ease(pressProgress());
        painter.fillRound(track, radius, palette.surfaceSunken(), 0.96f);
        painter.strokeRound(track, radius, theme.borders().hairline(), palette.border(), 0.9f);
        float ratio = ratio();
        int fillColor = !enabled() ? palette.disabledText() : UiColors.mix(theme.tone(tone), palette.accentHover(), hover * 0.6f);
        if (ratio > 0.001f) {
            float fillWidth = Math.max(TRACK_HEIGHT, track.width() * ratio);
            painter.fillRound(new UiRect(track.x(), track.y(), Math.min(track.width(), fillWidth), track.height()),
                    radius, fillColor, 1.0f);
        }
        float tx = thumbX();
        float ty = track.centerY();
        float thumbRadius = THUMB_RADIUS + press * 2.0f + hover * 0.75f;
        int thumbColor = enabled() ? palette.text() : palette.disabledText();
        float focus = Math.max(focusProgress(), painter.isFocused(this) ? 1.0f : 0.0f);
        if (focus > 0.0f) {
            painter.circle(tx, ty, thumbRadius + 5.0f, palette.focus(), focus, 20);
        }
        painter.circle(tx, ty, thumbRadius + 2.0f, palette.surface(), 0.95f, 18);
        painter.circle(tx, ty, thumbRadius, thumbColor, 1.0f, 18);
    }

    @Override
    public boolean onPointer(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        if (event.type() == UiPointerEvent.Type.PRESS || event.type() == UiPointerEvent.Type.MOVE) {
            if (event.type() == UiPointerEvent.Type.PRESS && event.button() != UiPointerEvent.Button.LEFT) {
                return false;
            }
            UiRect track = trackRect();
            if (track.width() <= 0.0f) {
                return false;
            }
            float ratio = (event.x() - track.x()) / track.width();
            setValue(min + Math.max(0.0f, Math.min(1.0f, ratio)) * (max - min));
            return true;
        }
        return event.type() == UiPointerEvent.Type.RELEASE;
    }

    @Override
    public boolean onClick(UiPointerEvent event) {
        return enabled();
    }

    @Override
    public boolean onKey(UiKeyEvent event) {
        if (!enabled()) {
            return false;
        }
        float multiplier = event.shift() ? 5.0f : 1.0f;
        return switch (event.key()) {
            case LEFT, DOWN -> {
                setValue(value - step * multiplier);
                yield true;
            }
            case RIGHT, UP -> {
                setValue(value + step * multiplier);
                yield true;
            }
            case PAGE_UP -> {
                setValue(value + step * 10.0f);
                yield true;
            }
            case PAGE_DOWN -> {
                setValue(value - step * 10.0f);
                yield true;
            }
            case HOME -> {
                setValue(min);
                yield true;
            }
            case END -> {
                setValue(max);
                yield true;
            }
            default -> false;
        };
    }
}
