package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.client.text.TextAlignment;
import dev.modvoxel.client.ui.UiColors;
import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiLayoutContext;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiPainter;
import dev.modvoxel.client.ui.UiPointerEvent;
import dev.modvoxel.client.ui.UiRect;
import dev.modvoxel.client.ui.UiSize;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTheme;

/**
 * 一个可点击的配方书行：结果图标、本地化名称、结果计数和焦点/悬停轮廓。单击可从库存中填充制作网格；双击也可以制作全部。没有可用成分的行会因明确原因被禁用，不会静默无操作。
 */
public final class InventoryRecipeRow extends UiNode {

    private final UiIcon icon;
    private final String name;
    private final int resultCount;
    private final boolean craftable;
    private final Runnable onFill;
    private final Runnable onCraftAll;

    public InventoryRecipeRow(UiIcon icon, String name, int resultCount, boolean craftable,
            String disabledReason, Runnable onFill, Runnable onCraftAll) {
        this.icon = icon;
        this.name = name == null ? "" : name;
        this.resultCount = Math.max(1, resultCount);
        this.craftable = craftable;
        this.onFill = onFill;
        this.onCraftAll = onCraftAll;
        enabled(craftable, disabledReason);
        accessibility("button", this.name + " x" + this.resultCount);
    }

    @Override
    public boolean focusable() {
        return craftable;
    }

    @Override
    public boolean interactive() {
        return craftable;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float height = Math.max(ctx.theme().controls().minTouchTarget(), 42.0f);
        return clampSize(Math.min(availableWidth, 360.0f), height);
    }

    @Override
    public void draw(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        float hover = ease(hoverProgress());
        float press = ease(pressProgress());
        int background = UiColors.mix(palette.inputSurface(), palette.hover(), hover * 0.85f);
        background = UiColors.mix(background, palette.pressed(), press * 0.6f);
        if (!craftable) {
            background = palette.disabledSurface();
        }
        painter.fillRound(rect, theme.radii().sm(), background, 1.0f);
        int border = painter.isFocused(this) ? palette.focus()
                : (hover > 0.3f ? palette.accent() : palette.border());
        painter.strokeRound(rect, theme.radii().sm(), theme.borders().regular(), border, 1.0f);
        float iconSize = Math.min(rect.height() - 8.0f, 28.0f);
        UiRect iconRect = new UiRect(rect.x() + 7.0f, rect.centerY() - iconSize * 0.5f, iconSize, iconSize);
        if (icon != null) {
            icon.draw(painter, iconRect, craftable ? 1.0f : 0.55f);
        }
        float textX = iconRect.x1() + 7.0f;
        float countWidth = 44.0f;
        painter.textClipped(name, textX, rect.centerY() - painter.measureHeight(UiTextRole.BODY) * 0.5f,
                Math.max(0.0f, rect.x1() - textX - countWidth - 8.0f), UiTextRole.BODY,
                craftable ? palette.text() : palette.disabledText(), 1.0f, TextAlignment.LEFT);
        if (resultCount > 1) {
            painter.textRight("x" + resultCount, rect.x1() - 8.0f, rect.centerY(),
                    UiTextRole.CAPTION, craftable ? palette.success() : palette.disabledText(), 1.0f);
        }
        float focus = Math.max(focusProgress(), painter.isFocused(this) ? 1.0f : 0.0f);
        if (focus > 0.0f) {
            painter.strokeRound(new UiRect(rect.x() - 2.0f, rect.y() - 2.0f, rect.width() + 4.0f, rect.height() + 4.0f),
                    theme.radii().sm() + 2.0f, theme.controls().focusRingWidth(), palette.focus(), focus * 0.7f);
        }
    }

    @Override
    public boolean onPointer(UiPointerEvent event) {
        return enabled() && event.type() == UiPointerEvent.Type.PRESS
                && event.button() == UiPointerEvent.Button.LEFT;
    }

    @Override
    public boolean onClick(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        if (onFill != null) {
            onFill.run();
        }
        return true;
    }

    @Override
    public boolean onDoubleClick(UiPointerEvent event) {
        if (!enabled() || onCraftAll == null) {
            return false;
        }
        onCraftAll.run();
        return true;
    }

    @Override
    public boolean onActivate() {
        return onClick(UiPointerEvent.press(bounds().centerX(), bounds().centerY(),
                UiPointerEvent.Button.LEFT, false, false, false));
    }
}
