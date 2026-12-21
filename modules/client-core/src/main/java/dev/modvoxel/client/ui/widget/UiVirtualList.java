package dev.modvoxel.client.ui.widget;

import dev.modvoxel.client.ui.UiKey;
import dev.modvoxel.client.ui.UiKeyEvent;
import dev.modvoxel.client.ui.UiLayoutContext;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiPainter;
import dev.modvoxel.client.ui.UiPointerEvent;
import dev.modvoxel.client.ui.UiRect;
import dev.modvoxel.client.ui.UiScrollView;
import dev.modvoxel.client.ui.UiSize;

import java.util.Objects;
import java.util.function.IntConsumer;

/**
 * {@link dev.modvoxel.client.ui.UiScrollView} 内的长模组/注册表列表的固定行高虚拟化列表。仅绘制与画家当前剪辑相交的行，行绘制是基于回调的（没有每行节点分配），并且指针/键盘选择由行索引解析。节点将其完整内容高度报告给滚动视图，以便滚轮、拇指、触摸拖动和键盘滚动保持同步。
 *
 * <p>典型用途：{@code scroll.setContent(new UiVirtualList(count, 44.0f, (painter, index, rect, hovered, selected) -> ...).onItemActivated(this::open).onItemSecondary(this::menu))}。</p>
 */
public final class UiVirtualList extends UiNode {

    /** 绘制一个可见行。仅调用与当前剪辑相交的行。 */
    @FunctionalInterface
    public interface RowRenderer {
        void drawRow(UiPainter painter, int index, UiRect rowRect, boolean hovered, boolean selected);
    }

    public static final float DEFAULT_ROW_HEIGHT = 44.0f;
    private static final int OVERSCAN_ROWS = 1;

    private final int itemCount;
    private final float rowHeight;
    private final RowRenderer renderer;
    private IntConsumer onItemActivated;
    private IntConsumer onItemSecondary;
    private IntConsumer onSelectionChanged;
    private UiScrollView boundScroll;
    private int selectedIndex = -1;
    private int firstVisibleIndex;
    private int visibleRowCount;

    public UiVirtualList(int itemCount, RowRenderer renderer) {
        this(itemCount, DEFAULT_ROW_HEIGHT, renderer);
    }

    public UiVirtualList(int itemCount, float rowHeight, RowRenderer renderer) {
        if (itemCount < 0) {
            throw new IllegalArgumentException("Item count must not be negative");
        }
        if (!Float.isFinite(rowHeight) || rowHeight <= 0.0f) {
            throw new IllegalArgumentException("Row height must be finite and positive");
        }
        this.itemCount = itemCount;
        this.rowHeight = rowHeight;
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        accessibility("list", "");
    }

    public int itemCount() {
        return itemCount;
    }

    public float rowHeight() {
        return rowHeight;
    }

    public UiVirtualList onItemActivated(IntConsumer action) {
        this.onItemActivated = action;
        return this;
    }

    public UiVirtualList onItemSecondary(IntConsumer action) {
        this.onItemSecondary = action;
        return this;
    }

    public UiVirtualList onSelectionChanged(IntConsumer listener) {
        this.onSelectionChanged = listener;
        return this;
    }

    /** 绑定包含此列表的滚动视图，以便键盘选择保留在视图中。 */
    public UiVirtualList bindScroll(UiScrollView scroll) {
        this.boundScroll = scroll;
        return this;
    }

    public UiVirtualList selectedIndex(int index) {
        if (index < -1 || index >= itemCount) {
            throw new IndexOutOfBoundsException("Selected index " + index + " outside [0, " + itemCount + ")");
        }
        this.selectedIndex = index;
        return this;
    }

    public int selectedIndex() {
        return selectedIndex;
    }

    /** 虚拟坐标下的行索引，或在列表边界之外时为 -1。 */
    public int indexAt(float x, float y) {
        UiRect area = bounds();
        if (itemCount == 0 || area.isEmpty() || !area.contains(x, y)) {
            return -1;
        }
        int index = (int) Math.floor((y - area.y()) / rowHeight);
        return index >= 0 && index < itemCount ? index : -1;
    }

    /** 在最近一次抽奖期间绘制的第一行（暴露用于无头验证）。 */
    public int firstVisibleIndex() {
        return firstVisibleIndex;
    }

    /** 最近一次绘制期间绘制的行数。 */
    public int visibleRowCount() {
        return visibleRowCount;
    }

    @Override
    public boolean focusable() {
        return enabled() && itemCount > 0;
    }

    @Override
    public boolean interactive() {
        return enabled() && itemCount > 0;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float width = hasFixedWidth() ? Math.min(preferredWidth(), availableWidth) : availableWidth;
        return clampSize(Math.max(0.0f, width), itemCount * rowHeight);
    }

    @Override
    public void draw(UiPainter painter) {
        UiRect area = bounds();
        firstVisibleIndex = 0;
        visibleRowCount = 0;
        if (itemCount == 0 || area.isEmpty()) {
            return;
        }
        UiRect clip = painter.currentClip();
        if (clip == null || clip.isEmpty()) {
            return;
        }
        int first = Math.max(0, (int) Math.floor((clip.y() - area.y()) / rowHeight) - OVERSCAN_ROWS);
        int last = Math.min(itemCount - 1,
                (int) Math.ceil((clip.y1() - area.y()) / rowHeight) - 1 + OVERSCAN_ROWS);
        if (last < first) {
            return;
        }
        firstVisibleIndex = first;
        visibleRowCount = last - first + 1;
        int hovered = indexAt(painter.pointerX(), painter.pointerY());
        for (int index = first; index <= last; index++) {
            UiRect rowRect = new UiRect(area.x(), area.y() + index * rowHeight, area.width(), rowHeight);
            renderer.drawRow(painter, index, rowRect, index == hovered, index == selectedIndex);
        }
    }

    @Override
    public boolean onPointer(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        if (event.type() == UiPointerEvent.Type.PRESS && event.button() == UiPointerEvent.Button.RIGHT) {
            int index = indexAt(event.x(), event.y());
            if (index >= 0) {
                select(index);
                if (onItemSecondary != null) {
                    onItemSecondary.accept(index);
                }
                return true;
            }
            return false;
        }
        // 捕获像 UiListRow 这样的左键按下，因此包含的滚动视图不会处理
        // 点击作为背景拖动并抑制点击。轮子事件仍然在滚动中冒泡。
        return event.type() == UiPointerEvent.Type.PRESS && event.button() == UiPointerEvent.Button.LEFT
                && indexAt(event.x(), event.y()) >= 0;
    }

    @Override
    public boolean onClick(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        int index = indexAt(event.x(), event.y());
        if (index < 0) {
            return false;
        }
        select(index);
        if (onItemActivated != null) {
            onItemActivated.accept(index);
        }
        return true;
    }

    @Override
    public boolean onKey(UiKeyEvent event) {
        if (!enabled() || itemCount == 0) {
            return false;
        }
        return switch (event.key()) {
            case UP -> moveSelection(-1);
            case DOWN -> moveSelection(1);
            case PAGE_UP -> moveSelection(-pageStep());
            case PAGE_DOWN -> moveSelection(pageStep());
            case HOME -> {
                select(0);
                yield true;
            }
            case END -> {
                select(itemCount - 1);
                yield true;
            }
            default -> false;
        };
    }

    @Override
    public boolean onActivate() {
        if (!enabled() || itemCount == 0) {
            return false;
        }
        if (selectedIndex < 0) {
            select(0);
            return true;
        }
        if (onItemActivated != null) {
            onItemActivated.accept(selectedIndex);
        }
        return true;
    }

    private int pageStep() {
        return Math.max(1, visibleRowCount - 1);
    }

    private boolean moveSelection(int delta) {
        int base = selectedIndex < 0 ? (delta > 0 ? -1 : itemCount) : selectedIndex;
        return select(Math.max(0, Math.min(itemCount - 1, base + delta)));
    }

    private boolean select(int index) {
        if (index < 0 || index >= itemCount) {
            return false;
        }
        if (index != selectedIndex) {
            selectedIndex = index;
            revealSelection();
            if (onSelectionChanged != null) {
                onSelectionChanged.accept(index);
            }
        }
        return true;
    }

    private void revealSelection() {
        if (boundScroll == null || selectedIndex < 0) {
            return;
        }
        float viewport = boundScroll.viewportHeight();
        if (viewport <= 0.0f) {
            return;
        }
        float rowTop = selectedIndex * rowHeight;
        float rowBottom = rowTop + rowHeight;
        float viewTop = boundScroll.scrollOffset();
        float viewBottom = viewTop + viewport;
        if (rowTop < viewTop) {
            boundScroll.scrollTo(rowTop);
        } else if (rowBottom > viewBottom) {
            boundScroll.scrollTo(rowBottom - viewport);
        }
    }
}
