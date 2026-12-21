package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextAlignment;

import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;

/**
 * 带有活动选项卡重音指示器的选项卡条、悬停反馈、键盘左/右/上/下选择和
 * Enter/空格激活。每个选项卡都是一个可聚焦区域；该条带是单个制表位（通过箭头进行巡回选择）。当每个标签的可用宽度都太窄时，条带会换行成确定性的多行布局，不剪切标签，也不重叠内容。
 */
public class UiTabBar extends UiNode {

    private static final float MIN_TAB_WIDTH = 118.0f;
    private static final float ROW_GAP = 2.0f;

    private final List<String> tabs;
    private int selectedIndex;
    private final IntConsumer onSelect;
    private int arrangedColumns = 1;
    private float arrangedRowHeight;
    private float arrangedRowGap;

    public UiTabBar(List<String> tabs, int selectedIndex, IntConsumer onSelect) {
        Objects.requireNonNull(tabs, "tabs");
        if (tabs.isEmpty()) {
            throw new IllegalArgumentException("Tab bar requires at least one tab");
        }
        this.tabs = List.copyOf(tabs);
        this.selectedIndex = Math.max(0, Math.min(tabs.size() - 1, selectedIndex));
        this.onSelect = onSelect;
        accessibility("tablist", String.join(", ", tabs));
    }

    public int selectedIndex() {
        return selectedIndex;
    }

    public List<String> tabs() {
        return tabs;
    }

    @Override
    public boolean focusable() {
        return true;
    }

    @Override
    public boolean interactive() {
        return true;
    }

    private static float rowHeight(UiTheme theme) {
        return Math.max(theme.controls().minTouchTarget(),
                theme.textStyle(UiTextRole.LABEL).pixelSize() + theme.spacing().md() * 2.0f);
    }

    private int columnsFor(float width) {
        if (tabs.size() <= 1) {
            return 1;
        }
        int cols = (int) Math.floor(Math.max(0.0f, width) / MIN_TAB_WIDTH);
        if (cols <= 0) {
            return 1;
        }
        return Math.min(tabs.size(), cols);
    }

    private int rowsFor(int columns) {
        return (tabs.size() + columns - 1) / columns;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        UiTheme theme = ctx.theme();
        int cols = columnsFor(availableWidth);
        int rows = rowsFor(cols);
        float rowH = rowHeight(theme);
        float height = rows * rowH + (rows - 1) * ROW_GAP;
        float natural = 0.0f;
        for (String tab : tabs) {
            natural = Math.max(natural, ctx.textWidth(tab, UiTextRole.LABEL) + theme.spacing().lg() * 2.0f);
        }
        float width = hasFixedWidth() ? Math.min(preferredWidth(), availableWidth)
                : Math.min(availableWidth, Math.max(natural, availableWidth));
        return clampSize(width, height);
    }

    @Override
    public void arrange(UiLayoutContext ctx, UiRect bounds) {
        super.arrange(ctx, bounds);
        arrangedColumns = columnsFor(bounds().width());
        arrangedRowHeight = rowHeight(ctx.theme());
        arrangedRowGap = ROW_GAP;
    }

    private UiRect slotRect(int index, UiRect rect) {
        int cols = Math.max(1, arrangedColumns);
        int col = index % cols;
        int row = index / cols;
        int rows = rowsFor(cols);
        float totalHeight = rows * arrangedRowHeight + (rows - 1) * arrangedRowGap;
        float startY = rect.y() + Math.max(0.0f, (rect.height() - totalHeight) * 0.5f);
        float width = rect.width() / cols;
        return new UiRect(rect.x() + col * width, startY + row * (arrangedRowHeight + arrangedRowGap),
                width, arrangedRowHeight);
    }

    private int tabAt(float x, float y) {
        UiRect rect = bounds();
        if (rect.isEmpty() || !rect.contains(x, y)) {
            return -1;
        }
        int cols = Math.max(1, arrangedColumns);
        int rows = rowsFor(cols);
        float totalHeight = rows * arrangedRowHeight + (rows - 1) * arrangedRowGap;
        float startY = rect.y() + Math.max(0.0f, (rect.height() - totalHeight) * 0.5f);
        float relY = y - startY;
        if (relY < 0.0f) {
            return -1;
        }
        int row = (int) (relY / (arrangedRowHeight + arrangedRowGap));
        if (row < 0 || row >= rows) {
            return -1;
        }
        float colWidth = rect.width() / cols;
        int col = (int) ((x - rect.x()) / colWidth);
        if (col < 0 || col >= cols) {
            return -1;
        }
        int index = row * cols + col;
        return index < tabs.size() ? index : -1;
    }

    @Override
    public void draw(UiPainter painter) {
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        float width = rect.width() / Math.max(1, arrangedColumns);
        UiTextRole textRole = width < 120.0f ? UiTextRole.CAPTION : UiTextRole.LABEL;
        float horizontalTextPad = Math.min(theme.spacing().xs(), 4.0f);
        float textHeight = painter.measureHeight(textRole);
        painter.fill(new UiRect(rect.x(), rect.y1() - 1.0f, rect.width(), 1.0f), palette.border(), 0.9f);
        int hoveredIndex = enabled() ? tabAt(painter.pointerX(), painter.pointerY()) : -1;
        for (int index = 0; index < tabs.size(); index++) {
            UiRect slot = slotRect(index, rect);
            boolean selected = index == selectedIndex;
            if (enabled() && index == hoveredIndex && !selected) {
                painter.fillRound(slot.inset(2.0f), theme.radii().sm(), palette.hover(), 0.75f);
            }
            if (selected) {
                painter.fillRound(new UiRect(slot.x() + 2.0f, slot.y() + 2.0f, slot.width() - 4.0f,
                        slot.height() - 5.0f), theme.radii().sm(), palette.selection(), 0.55f);
                painter.fillRound(new UiRect(slot.x() + theme.spacing().sm(), slot.y1() - 5.0f,
                        Math.max(4.0f, slot.width() - theme.spacing().sm() * 2.0f), 3.0f),
                        theme.radii().pill(), palette.accent(), 1.0f);
            }
            int textColor = !enabled() ? palette.disabledText()
                    : (selected ? palette.text() : palette.textMuted());
            painter.textClipped(tabs.get(index), slot.x() + horizontalTextPad,
                    slot.centerY() - textHeight * 0.5f - 1.0f, slot.width() - horizontalTextPad * 2.0f,
                    textRole, textColor, 1.0f, TextAlignment.CENTER);
        }
        float focus = Math.max(focusProgress(), painter.isFocused(this) ? 1.0f : 0.0f);
        if (focus > 0.0f && selectedIndex >= 0) {
            UiRect slot = slotRect(selectedIndex, rect);
            painter.strokeRound(slot.inset(1.0f), theme.radii().sm(), theme.controls().focusRingWidth(),
                    palette.focus(), focus * 0.9f);
        }
    }

    private void select(int index) {
        if (index < 0 || index >= tabs.size() || index == selectedIndex) {
            return;
        }
        selectedIndex = index;
        if (onSelect != null) {
            onSelect.accept(index);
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
        int index = tabAt(event.x(), event.y());
        if (index >= 0) {
            select(index);
            return true;
        }
        return false;
    }

    @Override
    public boolean onKey(UiKeyEvent event) {
        if (!enabled()) {
            return false;
        }
        switch (event.key()) {
            case LEFT -> {
                select(Math.max(0, selectedIndex - 1));
                return true;
            }
            case RIGHT -> {
                select(Math.min(tabs.size() - 1, selectedIndex + 1));
                return true;
            }
            case UP -> {
                select(Math.max(0, selectedIndex - Math.max(1, arrangedColumns)));
                return true;
            }
            case DOWN -> {
                select(Math.min(tabs.size() - 1, selectedIndex + Math.max(1, arrangedColumns)));
                return true;
            }
            case ENTER, SPACE -> {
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
        select((selectedIndex + 1) % tabs.size());
        return true;
    }
}
