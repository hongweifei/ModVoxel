package dev.modvoxel.client.ui;

import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;

/**
 * 具有移动键盘焦点的单选单选组：该组是一个制表位，向上/向左和向下/向右移动选择，Enter/空格或单击选择一个选项。选项共享相等的槽位（垂直时全宽行，水平时相等列），因此绘制和命中测试始终一致。
 */
public class UiRadioGroup extends UiNode {

    private final List<String> options;
    private int selectedIndex;
    private final IntConsumer onSelect;
    private boolean horizontal;

    public UiRadioGroup(List<String> options, int selectedIndex, IntConsumer onSelect) {
        Objects.requireNonNull(options, "options");
        if (options.isEmpty()) {
            throw new IllegalArgumentException("Radio group requires at least one option");
        }
        this.options = List.copyOf(options);
        this.selectedIndex = Math.max(0, Math.min(options.size() - 1, selectedIndex));
        this.onSelect = onSelect;
        accessibility("radiogroup", String.join(", ", options));
    }

    public UiRadioGroup horizontal(boolean value) {
        this.horizontal = value;
        return this;
    }

    public int selectedIndex() {
        return selectedIndex;
    }

    public List<String> options() {
        return options;
    }

    @Override
    public boolean focusable() {
        return true;
    }

    @Override
    public boolean interactive() {
        return true;
    }

    private float rowHeight(UiTheme theme) {
        return Math.max(theme.controls().rowHeight(), theme.controls().minTouchTarget());
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        UiTheme theme = ctx.theme();
        float row = rowHeight(theme);
        float indicator = theme.controls().iconSize();
        float gap = theme.spacing().sm();
        float maxText = 0.0f;
        for (String option : options) {
            maxText = Math.max(maxText, ctx.textWidth(option, UiTextRole.BODY));
        }
        float optionWidth = indicator + gap * 0.5f + maxText + theme.spacing().lg();
        if (horizontal) {
            return clampSize(Math.min(availableWidth, optionWidth * options.size()), row);
        }
        return clampSize(Math.min(availableWidth, optionWidth + theme.spacing().sm()), row * options.size());
    }

    private UiRect slotRect(int index) {
        UiRect rect = bounds();
        if (horizontal) {
            float slotWidth = rect.width() / options.size();
            return new UiRect(rect.x() + index * slotWidth, rect.y(), slotWidth, rect.height());
        }
        float slotHeight = rect.height() / options.size();
        return new UiRect(rect.x(), rect.y() + index * slotHeight, rect.width(), slotHeight);
    }

    @Override
    public void draw(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        float indicator = theme.controls().iconSize();
        float gap = theme.spacing().sm();
        for (int index = 0; index < options.size(); index++) {
            UiRect slot = slotRect(index);
            boolean selected = index == selectedIndex;
            boolean optionHover = enabled() && slot.contains(painter.pointerX(), painter.pointerY());
            if (optionHover) {
                painter.fillRound(slot.inset(1.0f), theme.radii().sm(), palette.hover(), 0.7f);
            }
            float cx = slot.x() + gap + indicator * 0.5f;
            float cy = slot.centerY();
            float radius = indicator * 0.42f;
            int ringColor = !enabled() ? palette.disabledText()
                    : (selected ? palette.accent() : palette.borderStrong());
            if (painter.isFocused(this) && selected) {
                ringColor = palette.focus();
            }
            painter.circle(cx, cy, radius, ringColor, 0.96f, 18);
            painter.circle(cx, cy, Math.max(1.0f, radius - theme.borders().regular() * 1.4f),
                    palette.inputSurface(), 0.98f, 18);
            if (selected) {
                int dotColor = enabled() ? palette.accent() : palette.disabledText();
                painter.circle(cx, cy, Math.max(2.0f, radius * 0.48f), dotColor, 1.0f, 14);
            }
            int textColor = !enabled() ? palette.disabledText()
                    : (selected ? palette.text() : palette.textMuted());
            float textX = slot.x() + gap + indicator + gap * 0.5f;
            float textWidth = Math.max(0.0f, slot.x1() - textX - theme.spacing().xs());
            painter.textClipped(options.get(index), textX,
                    slot.centerY() - painter.measureHeight(UiTextRole.BODY) * 0.5f,
                    textWidth, UiTextRole.BODY, textColor, 1.0f, dev.modvoxel.client.text.TextAlignment.LEFT);
        }
        float focus = Math.max(focusProgress(), painter.isFocused(this) ? 1.0f : 0.0f);
        if (focus > 0.0f) {
            painter.strokeRound(bounds(), theme.radii().md(), theme.controls().focusRingWidth(),
                    palette.focus(), focus * 0.8f);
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
        for (int index = 0; index < options.size(); index++) {
            if (slotRect(index).contains(event.x(), event.y())) {
                select(index);
                return true;
            }
        }
        return false;
    }

    private void select(int index) {
        if (index < 0 || index >= options.size() || index == selectedIndex) {
            return;
        }
        selectedIndex = index;
        if (onSelect != null) {
            onSelect.accept(index);
        }
    }

    @Override
    public boolean onKey(UiKeyEvent event) {
        if (!enabled()) {
            return false;
        }
        switch (event.key()) {
            case UP, LEFT -> {
                select(Math.max(0, selectedIndex - 1));
                return true;
            }
            case DOWN, RIGHT -> {
                select(Math.min(options.size() - 1, selectedIndex + 1));
                return true;
            }
            case SPACE, ENTER -> {
                return onActivate();
            }
            default -> {
                return false;
            }
        }
    }

    @Override
    public boolean onActivate() {
        if (!enabled()) {
            return false;
        }
        select((selectedIndex + 1) % options.size());
        return true;
    }
}
