package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.Objects;
import java.util.function.Consumer;

/** 复选框/切换行：带有标签和可选描述的方形检查指示器。 */
public class UiCheckbox extends UiNode {

    private final String label;
    private final String description;
    private boolean checked;
    private final Consumer<Boolean> onChange;
    private UiTone tone = UiTone.DEFAULT;

    public UiCheckbox(String label, boolean checked, Consumer<Boolean> onChange) {
        this(label, "", checked, onChange);
    }

    public UiCheckbox(String label, String description, boolean checked, Consumer<Boolean> onChange) {
        this.label = label == null ? "" : label;
        this.description = description == null ? "" : description;
        this.checked = checked;
        this.onChange = onChange;
        accessibility("checkbox", this.label);
    }

    public UiCheckbox tone(UiTone value) {
        this.tone = Objects.requireNonNull(value, "tone");
        return this;
    }

    public boolean checked() {
        return checked;
    }

    /** 设置选中的状态而不触发更改回调。 */
    public UiCheckbox checked(boolean value) {
        this.checked = value;
        return this;
    }

    private float boxSize(UiTheme theme) {
        return Math.max(20.0f, theme.controls().iconSize());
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
        float box = boxSize(theme);
        float gap = theme.spacing().sm();
        float textWidth = Math.max(ctx.textWidth(label, UiTextRole.BODY),
                description.isEmpty() ? 0.0f : ctx.textWidth(description, UiTextRole.CAPTION));
        float height = Math.max(theme.controls().minTouchTarget(), box);
        float textHeight = ctx.textHeight(UiTextRole.BODY);
        if (!description.isEmpty()) {
            textHeight += theme.spacing().xxs() + ctx.textHeight(UiTextRole.CAPTION);
        }
        height = Math.max(height, textHeight + theme.spacing().sm() * 2.0f);
        float width = Math.min(availableWidth, box + gap + textWidth + theme.spacing().sm());
        return clampSize(width, height);
    }

    @Override
    public void draw(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiRect rect = bounds();
        float box = boxSize(theme);
        float gap = theme.spacing().sm();
        UiRect boxRect = new UiRect(rect.x() + theme.spacing().xs(), rect.centerY() - box * 0.5f, box, box);
        float hover = ease(hoverProgress());
        int boxBackground = checked ? theme.tone(tone == UiTone.DEFAULT ? UiTone.ACCENT : tone) : theme.palette().inputSurface();
        if (!checked && hover > 0.0f) {
            boxBackground = UiColors.mix(boxBackground, theme.tone(UiTone.HOVER), hover);
        }
        float radius = theme.radii().sm();
        if (!enabled()) {
            boxBackground = theme.tone(UiTone.DISABLED_SURFACE);
        }
        painter.fillRound(boxRect, radius, boxBackground, 0.98f);
        painter.strokeRound(boxRect, radius, theme.borders().regular(),
                painter.isFocused(this) ? theme.tone(UiTone.FOCUS) : (checked ? boxBackground : theme.tone(UiTone.BORDER_STRONG)),
                1.0f);
        if (checked) {
            int checkColor = theme.tone(tone == UiTone.DEFAULT ? UiTone.ON_ACCENT : UiTone.INVERSE);
            if (!enabled()) {
                checkColor = theme.tone(UiTone.DISABLED);
            }
            float cx = boxRect.centerX();
            float cy = boxRect.centerY();
            float mark = box * 0.68f;
            UiGlyphs.draw(painter, UiGlyph.CHECK,
                    new UiRect(cx - mark * 0.5f, cy - mark * 0.5f, mark, mark), checkColor, 1.0f);
        }
        float textX = boxRect.x1() + gap;
        float textWidth = Math.max(0.0f, rect.x1() - textX - theme.spacing().xs());
        int textColor = enabled() ? theme.tone(UiTone.DEFAULT) : theme.tone(UiTone.DISABLED);
        if (description.isEmpty()) {
            painter.textClipped(label, textX, rect.centerY() - painter.measureHeight(UiTextRole.BODY) * 0.5f,
                    textWidth, UiTextRole.BODY, textColor, 1.0f, TextAlignment.LEFT);
        } else {
            float bodyHeight = painter.measureHeight(UiTextRole.BODY);
            float captionHeight = painter.measureHeight(UiTextRole.CAPTION);
            float total = bodyHeight + theme.spacing().xxs() + captionHeight;
            float top = rect.centerY() - total * 0.5f;
            painter.textClipped(label, textX, top, textWidth, UiTextRole.BODY, textColor, 1.0f, TextAlignment.LEFT);
            painter.textClipped(description, textX, top + bodyHeight + theme.spacing().xxs(), textWidth,
                    UiTextRole.CAPTION, theme.tone(enabled() ? UiTone.MUTED : UiTone.DISABLED), 1.0f, TextAlignment.LEFT);
        }
        float focus = Math.max(focusProgress(), painter.isFocused(this) ? 1.0f : 0.0f);
        if (focus > 0.0f) {
            painter.strokeRound(rect, theme.radii().md(), theme.controls().focusRingWidth(),
                    theme.tone(UiTone.FOCUS), focus * 0.9f);
        }
    }

    private void toggle() {
        if (!enabled()) {
            return;
        }
        checked = !checked;
        if (onChange != null) {
            onChange.accept(checked);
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
        toggle();
        return true;
    }

    @Override
    public boolean onActivate() {
        if (!enabled()) {
            return false;
        }
        toggle();
        return true;
    }
}
