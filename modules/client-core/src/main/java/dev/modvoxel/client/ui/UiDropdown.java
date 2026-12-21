package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;

/**
 * 选择/下拉控件：一个按钮样式的字段，可在下方（或在靠近底部边缘时在上方）打开覆盖选项列表。打开列表由主机在完整的界面树上方进行绘制和命中测试，因此滚动容器和兄弟控件永远不会夹住或覆盖它。选项行是真正的交互式节点，具有列表框/选项可访问性元数据、指针/触摸拖动滚动、滚轮滚动和全键盘导航。
 */
public class UiDropdown extends UiNode {

    private static final float POPUP_GAP = 4.0f;
    private static final float POPUP_MARGIN = 6.0f;
    private static final float DRAG_THRESHOLD = 3.0f;

    private final String label;
    private final List<String> options;
    private int selectedIndex;
    private final IntConsumer onSelect;
    private boolean open;
    private int highlightedIndex;
    private final OptionsPopup popup;
    private final List<UiNode> childView;

    public UiDropdown(String label, List<String> options, int selectedIndex, IntConsumer onSelect) {
        this.label = label == null ? "" : label;
        Objects.requireNonNull(options, "options");
        if (options.isEmpty()) {
            throw new IllegalArgumentException("Dropdown requires at least one option");
        }
        this.options = List.copyOf(options);
        this.selectedIndex = Math.max(-1, Math.min(options.size() - 1, selectedIndex));
        this.highlightedIndex = Math.max(0, this.selectedIndex);
        this.onSelect = onSelect;
        this.popup = new OptionsPopup(this);
        this.popup.visible(false);
        this.popup.setParent(this);
        this.childView = List.of(popup);
        accessibility("combobox", this.label);
    }

    public UiDropdown selected(int index) {
        this.selectedIndex = Math.max(-1, Math.min(options.size() - 1, index));
        if (!open) {
            this.highlightedIndex = Math.max(0, this.selectedIndex);
        }
        return this;
    }

    public int selectedIndex() {
        return selectedIndex;
    }

    public int highlightedIndex() {
        return highlightedIndex;
    }

    public String selectedText() {
        if (selectedIndex >= 0 && selectedIndex < options.size()) {
            return options.get(selectedIndex);
        }
        return label;
    }

    public boolean isOpen() {
        return open;
    }

    /** 界面-打开选项列表的空间边界，或关闭时的空矩形。 */
    public UiRect popupBounds() {
        return open && popup.visible() ? popup.bounds() : UiRect.EMPTY;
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
    public List<UiNode> children() {
        return childView;
    }

    @Override
    public UiNode popupOverlay() {
        return open ? popup : null;
    }

    @Override
    public boolean dismissOverlay() {
        if (!open) {
            return false;
        }
        setOpen(false);
        return true;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        UiTheme theme = ctx.theme();
        float height = Math.max(theme.controls().fieldHeight(), theme.controls().minTouchTarget());
        float widest = 0.0f;
        for (String option : options) {
            widest = Math.max(widest, ctx.textWidth(option, UiTextRole.BODY));
        }
        float width = hasFixedWidth() ? Math.min(preferredWidth(), availableWidth)
                : Math.min(availableWidth, Math.max(160.0f, widest + theme.spacing().xl() * 2.0f));
        return clampSize(width, height);
    }

    @Override
    public void arrange(UiLayoutContext ctx, UiRect bounds) {
        super.arrange(ctx, bounds);
        popup.visible(open);
        if (!open) {
            return;
        }
        UiRect rect = bounds();
        UiTheme theme = ctx.theme();
        float desired = popup.desiredHeight(theme);
        float minimum = popup.minimumHeight(theme);
        float viewportHeight = ctx.height();
        float belowY = rect.y1() + POPUP_GAP;
        float maxBelow = Math.max(0.0f, viewportHeight - POPUP_MARGIN - belowY);
        float maxAbove = Math.max(0.0f, rect.y() - POPUP_GAP - POPUP_MARGIN);
        boolean placeBelow = desired <= maxBelow || maxBelow >= maxAbove;
        float available = placeBelow ? maxBelow : maxAbove;
        float height = Math.min(desired, available);
        if (height < minimum) {
            height = Math.min(desired, Math.max(minimum, viewportHeight - POPUP_MARGIN * 2.0f));
            placeBelow = belowY + height <= viewportHeight - POPUP_MARGIN;
            if (!placeBelow && height > maxAbove) {
                height = Math.max(Math.min(minimum, viewportHeight - POPUP_MARGIN * 2.0f), maxAbove);
            }
        }
        height = Math.min(height, Math.max(1.0f, viewportHeight - POPUP_MARGIN * 2.0f));
        float y = placeBelow ? belowY : rect.y() - POPUP_GAP - height;
        if (y + height > viewportHeight - POPUP_MARGIN) {
            y = viewportHeight - POPUP_MARGIN - height;
        }
        if (y < POPUP_MARGIN) {
            y = POPUP_MARGIN;
        }
        popup.arrange(ctx, new UiRect(rect.x(), y, Math.max(1.0f, rect.width()), height));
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
        int background = palette.surfaceRaised();
        background = UiColors.mix(background, palette.hover(), hover);
        background = UiColors.mix(background, palette.pressed(), press);
        int border = open || painter.isFocused(this) ? palette.focus() : palette.border();
        if (!enabled()) {
            background = palette.disabledSurface();
            border = palette.border();
        }
        painter.fillRound(rect, radius, background, 0.97f);
        painter.strokeRound(rect, radius, theme.borders().regular(), border, 1.0f);
        if (painter.isFocused(this)) {
            painter.strokeRound(new UiRect(rect.x() - 2.0f, rect.y() - 2.0f, rect.width() + 4.0f, rect.height() + 4.0f),
                    radius + 2.0f, theme.controls().focusRingWidth(), palette.focus(), 0.55f);
        }
        float padX = theme.spacing().md();
        String text = selectedText();
        int textColor = !enabled() ? palette.disabledText()
                : (selectedIndex >= 0 ? palette.text() : palette.textMuted());
        painter.textClipped(text, rect.x() + padX, rect.centerY() - painter.measureHeight(UiTextRole.BODY) * 0.5f,
                rect.width() - padX * 2.0f - theme.controls().iconSize(), UiTextRole.BODY, textColor, 1.0f,
                TextAlignment.LEFT);
        float iconX = rect.x1() - padX - 6.0f;
        float iconY = rect.centerY();
        int iconColor = enabled() ? palette.textMuted() : palette.disabledText();
        if (open) {
            painter.triangle(iconX - 5.0f, iconY + 3.0f, iconX + 5.0f, iconY + 3.0f, iconX, iconY - 4.0f, iconColor, 1.0f);
        } else {
            painter.triangle(iconX - 5.0f, iconY - 3.0f, iconX + 5.0f, iconY - 3.0f, iconX, iconY + 4.0f, iconColor, 1.0f);
        }
    }

    private void setOpen(boolean value) {
        if (open == value) {
            return;
        }
        open = value;
        popup.visible(value);
        if (value) {
            highlightedIndex = Math.max(0, selectedIndex);
            popup.reveal(highlightedIndex);
        }
        invalidateLayout();
    }

    private void choose(int index) {
        if (index < 0 || index >= options.size()) {
            return;
        }
        selectedIndex = index;
        highlightedIndex = index;
        setOpen(false);
        if (onSelect != null) {
            onSelect.accept(index);
        }
    }

    private void moveHighlight(int index) {
        int next = Math.max(0, Math.min(options.size() - 1, index));
        if (next != highlightedIndex) {
            highlightedIndex = next;
            popup.reveal(next);
            invalidateLayout();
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
        setOpen(!open);
        return true;
    }

    @Override
    public boolean onActivate() {
        if (!enabled()) {
            return false;
        }
        setOpen(!open);
        return true;
    }

    @Override
    public boolean onKey(UiKeyEvent event) {
        if (!enabled()) {
            return false;
        }
        if (!open) {
            if (event.key() == UiKey.DOWN || event.key() == UiKey.UP) {
                setOpen(true);
                return true;
            }
            return false;
        }
        switch (event.key()) {
            case UP -> {
                moveHighlight(highlightedIndex - 1);
                return true;
            }
            case DOWN -> {
                moveHighlight(highlightedIndex + 1);
                return true;
            }
            case HOME -> {
                moveHighlight(0);
                return true;
            }
            case END -> {
                moveHighlight(options.size() - 1);
                return true;
            }
            case ENTER, SPACE -> {
                choose(highlightedIndex);
                return true;
            }
            case ESCAPE -> {
                setOpen(false);
                return true;
            }
            case TAB -> {
                setOpen(false);
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    private float rowHeight(UiTheme theme) {
        return Math.max(theme.controls().rowHeight(), theme.controls().minTouchTarget());
    }

    /** 覆盖下拉列表拥有和定位的选项列表，绘制在界面树上方。 */
    private static final class OptionsPopup extends UiContainer {

        private final UiDropdown owner;
        private float rowHeight = UiControlsDefaults.ROW_HEIGHT;
        private float padding = UiControlsDefaults.PADDING;
        private float contentHeight;
        private float viewportHeight;
        private float maxScroll;
        private float scrollOffset;
        private int revealIndex = -1;

        private OptionsPopup(UiDropdown owner) {
            this.owner = owner;
            accessibility("listbox", owner.label);
            for (int index = 0; index < owner.options.size(); index++) {
                add(new OptionRow(owner, this, index));
            }
        }

        @Override
        public String id() {
            return owner.id().isEmpty() ? "" : owner.id() + ".popup";
        }

        @Override
        public boolean interactive() {
            return true;
        }

        @Override
        public boolean clipsChildren() {
            return true;
        }

        private float desiredHeight(UiTheme theme) {
            float height = rowHeight(theme);
            return owner.options.size() * height + theme.spacing().xs() * 2.0f;
        }

        private float minimumHeight(UiTheme theme) {
            return rowHeight(theme) + theme.spacing().xs() * 2.0f;
        }

        private float rowHeight(UiTheme theme) {
            return owner.rowHeight(theme);
        }

        private void reveal(int index) {
            revealIndex = index;
            invalidateLayout();
        }

        private void ensureVisible(int index) {
            if (rowHeight <= 0.0f || viewportHeight <= 0.0f) {
                revealIndex = index;
                return;
            }
            float top = index * rowHeight;
            float bottom = top + rowHeight;
            if (top < scrollOffset) {
                scrollOffset = top;
            } else if (bottom > scrollOffset + viewportHeight) {
                scrollOffset = bottom - viewportHeight;
            }
            scrollOffset = Math.max(0.0f, Math.min(maxScroll, scrollOffset));
        }

        private void scrollTo(float offset) {
            float next = Math.max(0.0f, Math.min(maxScroll, offset));
            if (Math.abs(next - scrollOffset) > 1.0e-4f) {
                scrollOffset = next;
                invalidateLayout();
            }
        }

        @Override
        public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
            return clampSize(availableWidth, desiredHeight(ctx.theme()));
        }

        @Override
        public void arrange(UiLayoutContext ctx, UiRect newBounds) {
            super.arrange(ctx, newBounds);
            UiTheme theme = ctx.theme();
            rowHeight = rowHeight(theme);
            padding = theme.spacing().xs();
            contentHeight = owner.options.size() * rowHeight;
            viewportHeight = Math.max(0.0f, bounds().height() - padding * 2.0f);
            maxScroll = Math.max(0.0f, contentHeight - viewportHeight);
            if (revealIndex >= 0) {
                int target = revealIndex;
                revealIndex = -1;
                ensureVisible(target);
            }
            scrollOffset = Math.max(0.0f, Math.min(maxScroll, scrollOffset));
            boolean scrollable = maxScroll > 0.0f;
            float scrollbarWidth = scrollable ? theme.controls().scrollbarWidth() + theme.spacing().xs() : 0.0f;
            float innerX = bounds().x() + padding;
            float innerY = bounds().y() + padding;
            float rowWidth = Math.max(0.0f, bounds().width() - padding * 2.0f - scrollbarWidth);
            for (int index = 0; index < childCount(); index++) {
                UiNode row = child(index);
                row.arrange(ctx, new UiRect(innerX, innerY + index * rowHeight - scrollOffset,
                        rowWidth, rowHeight));
            }
        }

        @Override
        public void draw(UiPainter painter) {
            if (!visible()) {
                return;
            }
            UiRect rect = bounds();
            if (rect.isEmpty()) {
                return;
            }
            UiTheme theme = painter.theme();
            UiTheme.Palette palette = theme.palette();
            float radius = theme.radii().md();
            painter.shadow(rect, radius);
            painter.fillRound(rect, radius, palette.surfaceOverlay(), 1.0f);
            painter.strokeRound(rect, radius, theme.borders().regular(), palette.borderStrong(), 1.0f);
            float pad = theme.spacing().xs();
            UiRect inner = new UiRect(rect.x() + pad, rect.y() + pad,
                    Math.max(0.0f, rect.width() - pad * 2.0f),
                    Math.max(0.0f, rect.height() - pad * 2.0f));
            painter.pushClip(inner);
            try {
                for (int index = 0; index < childCount(); index++) {
                    UiNode row = child(index);
                    UiRect rowBounds = row.bounds();
                    if (rowBounds.y1() < inner.y() || rowBounds.y() > inner.y1()) {
                        continue;
                    }
                    row.draw(painter);
                }
            } finally {
                painter.popClip();
            }
            if (maxScroll > 0.0f && inner.height() > 0.0f && contentHeight > 0.0f) {
                float sbWidth = Math.max(4.0f, theme.controls().scrollbarWidth() * 0.6f);
                float trackX = rect.x1() - pad - sbWidth;
                float thumbHeight = Math.max(24.0f, inner.height() * inner.height() / contentHeight);
                thumbHeight = Math.min(inner.height(), thumbHeight);
                float travel = Math.max(0.0f, inner.height() - thumbHeight);
                float thumbY = inner.y() + travel * (scrollOffset / maxScroll);
                UiRect thumb = new UiRect(trackX, thumbY, sbWidth, thumbHeight);
                painter.fillRound(thumb, theme.radii().pill(), palette.textMuted(), 0.65f);
            }
        }

        @Override
        public boolean onPointer(UiPointerEvent event) {
            if (event.type() == UiPointerEvent.Type.WHEEL) {
                scrollTo(scrollOffset - event.wheel() * rowHeight);
                return true;
            }
            return false;
        }
    }

    private static final class OptionRow extends UiNode {

        private final UiDropdown owner;
        private final int index;
        private boolean dragActive;
        private boolean dragMoved;
        private float dragStartY;
        private float dragStartScroll;

        private OptionRow(UiDropdown owner, OptionsPopup popup, int index) {
            this.owner = owner;
            this.index = index;
            accessibility("option", owner.options.get(index));
        }

        @Override
        public String id() {
            return owner.id().isEmpty() ? "" : owner.id() + ".option." + index;
        }

        @Override
        public boolean interactive() {
            return true;
        }

        @Override
        public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
            return clampSize(availableWidth, owner.rowHeight(ctx.theme()));
        }

        @Override
        public void draw(UiPainter painter) {
            UiRect rect = bounds();
            if (rect.isEmpty()) {
                return;
            }
            UiTheme theme = painter.theme();
            UiTheme.Palette palette = theme.palette();
            UiTheme.Spacing spacing = theme.spacing();
            boolean selected = index == owner.selectedIndex;
            boolean highlighted = index == owner.highlightedIndex;
            boolean hover = rect.contains(painter.pointerX(), painter.pointerY());
            if (selected) {
                painter.fillRound(rect, theme.radii().sm(), palette.selection(), 0.78f);
            }
            if (hover || highlighted) {
                painter.fillRound(rect, theme.radii().sm(), palette.hover(), selected ? 0.45f : 0.82f);
            }
            if (selected) {
                painter.fillRound(new UiRect(rect.x() + 2.0f, rect.y() + 7.0f, 3.0f, rect.height() - 14.0f),
                        theme.radii().pill(), palette.accent(), 1.0f);
            }
            float checkWidth = selected ? 18.0f : 0.0f;
            float textWidth = Math.max(0.0f, rect.width() - spacing.md() * 2.0f - checkWidth);
            float textHeight = painter.measureHeight(UiTextRole.BODY);
            float textY = rect.centerY() - textHeight * 0.5f;
            painter.textClipped(owner.options.get(index), rect.x() + spacing.md(), textY, textWidth,
                    UiTextRole.BODY, selected || highlighted ? palette.text() : palette.textMuted(),
                    1.0f, TextAlignment.LEFT);
            if (selected) {
                painter.textClipped("\u2713", rect.x1() - spacing.md() - checkWidth, textY, checkWidth,
                        UiTextRole.BODY, palette.accent(), 1.0f, TextAlignment.RIGHT);
            }
        }

        @Override
        public boolean onPointer(UiPointerEvent event) {
            if (event.type() == UiPointerEvent.Type.PRESS && event.button() == UiPointerEvent.Button.LEFT) {
                dragActive = true;
                dragMoved = false;
                dragStartY = event.y();
                dragStartScroll = owner.popup.scrollOffset;
                return true;
            }
            if (event.type() == UiPointerEvent.Type.MOVE && dragActive) {
                float delta = dragStartY - event.y();
                if (Math.abs(delta) > DRAG_THRESHOLD) {
                    dragMoved = true;
                }
                if (dragMoved) {
                    owner.popup.scrollTo(dragStartScroll + delta);
                }
                return dragMoved;
            }
            if (event.type() == UiPointerEvent.Type.RELEASE && dragActive) {
                dragActive = false;
                return true;
            }
            return false;
        }

        @Override
        public boolean onClick(UiPointerEvent event) {
            if (dragMoved) {
                dragMoved = false;
                return true;
            }
            owner.choose(index);
            return true;
        }
    }

    /** 在弹出窗口收到第一个主题感知布局传递之前使用的后备指标。 */
    private static final class UiControlsDefaults {
        private static final float ROW_HEIGHT = 44.0f;
        private static final float PADDING = 4.0f;

        private UiControlsDefaults() {
        }
    }
}
