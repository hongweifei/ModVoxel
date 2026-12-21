package dev.modvoxel.client.ui;

/**
 * 库存/容器槽位控件：绘制程序物品图标（来自图集派生的颜色）、堆栈计数、耐久性栏和可选占位符字形，并报告左键单击、右键单击和双击操作。所属的界面将这些回调映射到现有的 {@link InventoryScreen}
 * 单击语义（拾取/放置、拆分/一个、快速移动）。
 */
public class UiInventorySlot extends UiNode {

    private int iconColor;
    private UiIcon iconItem;
    private String countText = "";
    private float durability = -1.0f;
    private String placeholder = "";
    private boolean occupied;
    private boolean selected;
    private boolean dropTarget;
    private Runnable onLeft;
    private Runnable onRight;
    private Runnable onDouble;
    private java.util.function.Predicate<UiPointerEvent> onPress;
    private java.util.function.Predicate<UiPointerEvent> onDragMove;
    private java.util.function.Predicate<UiPointerEvent> onDragEnd;
    private boolean pressHandled;
    private boolean suppressClick;

    public UiInventorySlot() {
        accessibility("button", "slot");
        width(48.0f);
        height(48.0f);
    }

    public UiInventorySlot icon(int rgb, String count, float durabilityFraction, boolean occupied) {
        this.iconColor = rgb & 0xFFFFFF;
        this.iconItem = null;
        this.countText = count == null ? "" : count;
        this.durability = durabilityFraction;
        this.occupied = occupied;
        return this;
    }

    /** 设置为此槽位堆栈显示的缓存程序图标位图。 */
    public UiInventorySlot icon(UiIcon icon, String count, float durabilityFraction, boolean occupied) {
        this.iconItem = icon;
        this.iconColor = icon == null ? 0 : icon.dominantColor();
        this.countText = count == null ? "" : count;
        this.durability = durabilityFraction;
        this.occupied = occupied;
        return this;
    }

    public UiInventorySlot dropTarget(boolean value) {
        this.dropTarget = value;
        return this;
    }

    public UiInventorySlot onPress(java.util.function.Predicate<UiPointerEvent> action) {
        this.onPress = action;
        return this;
    }

    public UiInventorySlot onDragMove(java.util.function.Predicate<UiPointerEvent> action) {
        this.onDragMove = action;
        return this;
    }

    public UiInventorySlot onDragEnd(java.util.function.Predicate<UiPointerEvent> action) {
        this.onDragEnd = action;
        return this;
    }

    public UiInventorySlot placeholder(String glyph) {
        this.placeholder = glyph == null ? "" : glyph;
        return this;
    }

    public UiInventorySlot selected(boolean value) {
        this.selected = value;
        return this;
    }

    public UiInventorySlot onLeft(Runnable action) {
        this.onLeft = action;
        return this;
    }

    public UiInventorySlot onRight(Runnable action) {
        this.onRight = action;
        return this;
    }

    public UiInventorySlot onDouble(Runnable action) {
        this.onDouble = action;
        return this;
    }

    public boolean occupied() {
        return occupied;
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
        float size = hasFixedWidth() ? Math.min(preferredWidth(), availableWidth)
                : Math.min(availableWidth, Math.max(40.0f, ctx.theme().controls().minTouchTarget()));
        return clampSize(size, size);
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
        int background = palette.surfaceSunken();
        background = UiColors.mix(background, palette.hover(), hover * 0.85f);
        background = UiColors.mix(background, palette.pressed(), press * 0.6f);
        if (selected) {
            background = UiColors.mix(background, palette.selection(), 0.35f);
        }
        if (!enabled()) {
            background = palette.disabledSurface();
        }
        painter.fillRound(rect, radius, background, 0.96f);
        if (hover > 0.15f) {
            painter.fillRound(rect, radius, palette.hover(), hover * 0.28f);
        }
        if (selected) {
            painter.fillRound(new UiRect(rect.x() + 3.0f, rect.y() + 2.0f, rect.width() - 6.0f, 2.0f),
                    theme.radii().pill(), palette.accent(), 0.95f);
        }
        int border = dropTarget ? palette.success() : (selected || hover > 0.3f ? palette.accent() : palette.border());
        if (painter.isFocused(this)) {
            border = palette.focus();
        }
        painter.strokeRound(rect, radius, dropTarget ? theme.borders().strong() : theme.borders().regular(), border,
                selected || dropTarget || painter.isFocused(this) || hover > 0.3f ? 1.0f : 0.75f);
        if (occupied) {
            float inset = Math.max(1.5f, Math.min(rect.width(), rect.height()) * 0.04f);
            UiRect iconRect = rect.inset(inset);
            if (iconItem != null) {
                if (enabled()) {
                    iconItem.draw(painter, iconRect, 1.0f);
                } else {
                    iconItem.draw(painter, iconRect, 0.4f);
                }
            } else {
                int base = enabled() ? iconColor : UiColors.mix(iconColor, palette.surfaceSunken(), 0.55f);
                painter.fillRound(iconRect, theme.radii().sm(), base, 1.0f);
                painter.fillRound(new UiRect(iconRect.x(), iconRect.y(), iconRect.width(), iconRect.height() * 0.22f),
                        theme.radii().sm(), UiColors.mix(base, 0xFFFFFF, 0.25f), 0.85f);
            }
            if (durability >= 0.0f && durability < 0.999f) {
                float barY = rect.y1() - 5.0f;
                float barWidth = rect.width() - 10.0f;
                painter.fill(new UiRect(rect.x() + 5.0f, barY, barWidth, 3.0f), 0x1C1F25, 0.95f);
                int barColor = durability > 0.5f ? palette.success() : (durability > 0.25f ? palette.warning() : palette.danger());
                painter.fill(new UiRect(rect.x() + 5.0f, barY, Math.max(1.0f, barWidth * durability), 3.0f),
                        barColor, 1.0f);
            }
            if (!countText.isEmpty() && !"1".equals(countText)) {
                float captionHeight = painter.measureHeight(UiTextRole.CAPTION);
                float textWidth = painter.measureWidth(countText, UiTextRole.CAPTION);
                float tx = rect.x1() - 3.0f - textWidth;
                float ty = rect.y1() - 2.0f - captionHeight;
                painter.fillRound(new UiRect(tx - 2.0f, ty - 1.0f, textWidth + 4.0f, captionHeight + 2.0f),
                        theme.radii().sm(), palette.surface(), 0.78f);
                painter.text(countText, tx, ty, UiTextRole.CAPTION, palette.text(), 1.0f,
                        dev.modvoxel.client.text.TextAlignment.LEFT);
            }
        } else if (!placeholder.isEmpty()) {
            painter.textInRect(placeholder, rect, UiTextRole.CAPTION, palette.disabledText(), 0.85f);
        }
        float focus = Math.max(focusProgress(), painter.isFocused(this) ? 1.0f : 0.0f);
        if (focus > 0.0f) {
            painter.strokeRound(new UiRect(rect.x() - 2.0f, rect.y() - 2.0f, rect.width() + 4.0f, rect.height() + 4.0f),
                    radius + 2.0f, theme.controls().focusRingWidth(), palette.focus(), focus * 0.8f);
        }
    }

    @Override
    public boolean onPointer(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        switch (event.type()) {
            case PRESS -> {
                suppressClick = false;
                if (onPress != null && onPress.test(event)) {
                    pressHandled = true;
                    suppressClick = true;
                    return true;
                }
                if (event.button() == UiPointerEvent.Button.RIGHT) {
                    if (onRight != null) {
                        onRight.run();
                    }
                    return true;
                }
                return event.button() == UiPointerEvent.Button.LEFT;
            }
            case MOVE -> {
                boolean handled = onDragMove != null && onDragMove.test(event);
                return handled || pressHandled;
            }
            case RELEASE -> {
                boolean wasHandled = pressHandled;
                pressHandled = false;
                boolean handled = onDragEnd != null && onDragEnd.test(event);
                if (wasHandled || handled) {
                    suppressClick = true;
                    return true;
                }
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    @Override
    public boolean onClick(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        if (suppressClick) {
            suppressClick = false;
            return true;
        }
        if (onLeft != null) {
            onLeft.run();
        }
        return true;
    }

    @Override
    public boolean onDoubleClick(UiPointerEvent event) {
        if (!enabled() || onDouble == null) {
            return false;
        }
        onDouble.run();
        return true;
    }

    @Override
    public boolean onActivate() {
        if (!enabled()) {
            return false;
        }
        if (onLeft != null) {
            onLeft.run();
        }
        return true;
    }
}
