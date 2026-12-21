package dev.modvoxel.client.ui;

import java.util.Objects;

/**
 * 大小相同的单元的统一网格。列数是显式的或从最小单元格宽度自动得出，这可以在手机和桌面尺寸上提供响应式库存/设置布局。
 */
public class UiGrid extends UiContainer {

    private int columns;
    private float minCellWidth = 120.0f;
    private float gap = 8.0f;
    private UiInsets padding = UiInsets.ZERO;

    public UiGrid(int columns, float gap) {
        this.columns = Math.max(0, columns);
        this.gap = Math.max(0.0f, gap);
    }

    public UiGrid columns(int value) {
        this.columns = Math.max(0, value);
        return this;
    }

    public UiGrid minCellWidth(float value) {
        this.minCellWidth = Math.max(1.0f, value);
        return this;
    }

    public UiGrid gap(float value) {
        this.gap = Math.max(0.0f, value);
        return this;
    }

    public UiGrid padding(UiInsets value) {
        this.padding = Objects.requireNonNull(value, "padding");
        return this;
    }

    /** 给定内部宽度的有效列数。 */
    public int resolveColumns(float innerWidth) {
        if (columns > 0) {
            return columns;
        }
        return Math.max(1, (int) Math.floor((innerWidth + gap) / (minCellWidth + gap)));
    }

    private float cellWidth(float innerWidth, int cols) {
        return Math.max(0.0f, (innerWidth - gap * (cols - 1)) / cols);
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float innerWidth = Math.max(0.0f, availableWidth - padding.horizontal());
        int cols = resolveColumns(innerWidth);
        float cellW = cellWidth(innerWidth, cols);
        float totalHeight = 0.0f;
        int index = 0;
        float rowHeight = 0.0f;
        for (UiNode child : children()) {
            if (!child.visible()) {
                continue;
            }
            UiSize size = child.measure(ctx, cellW, Float.MAX_VALUE);
            rowHeight = Math.max(rowHeight, size.height());
            index++;
            if (index % cols == 0) {
                totalHeight += rowHeight + gap;
                rowHeight = 0.0f;
            }
        }
        if (index % cols != 0) {
            totalHeight += rowHeight + gap;
        }
        if (!children.isEmpty() && totalHeight > 0.0f) {
            totalHeight -= gap;
        }
        float width = Math.min(availableWidth, innerWidth + padding.horizontal());
        return clampSize(width, totalHeight + padding.vertical());
    }

    @Override
    public void arrange(UiLayoutContext ctx, UiRect bounds) {
        setBounds(applySizeConstraints(ctx, bounds));
        UiRect inner = bounds().inset(padding);
        int cols = resolveColumns(inner.width());
        float cellW = cellWidth(inner.width(), cols);
        int index = 0;
        float y = inner.y();
        while (true) {
            // 收集下一行可见的孩子。
            UiNode[] row = new UiNode[cols];
            UiSize[] sizes = new UiSize[cols];
            int count = 0;
            float rowHeight = 0.0f;
            while (index < children.size() && count < cols) {
                UiNode child = children.get(index++);
                if (!child.visible()) {
                    continue;
                }
                UiSize size = child.measure(ctx, cellW, Float.MAX_VALUE);
                row[count] = child;
                sizes[count] = size;
                rowHeight = Math.max(rowHeight, size.height());
                count++;
            }
            if (count == 0) {
                break;
            }
            for (int column = 0; column < count; column++) {
                UiNode child = row[column];
                float x = inner.x() + column * (cellW + gap);
                float height = child.hasFixedHeight() ? Math.min(child.preferredHeight(), rowHeight) : rowHeight;
                child.arrange(ctx, new UiRect(x, y, cellW, height));
            }
            y += rowHeight + gap;
        }
    }
}
