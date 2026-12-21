package dev.modvoxel.client.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 水平布局容器可选择包裹、增加权重、填充和对齐。 */
public class UiRow extends UiContainer {

    private float gap;
    private UiInsets padding = UiInsets.ZERO;
    private UiAlign crossAlign = UiAlign.CENTER;
    private UiAlign mainAlign = UiAlign.START;
    private boolean wrap;

    public UiRow() {
        this(0.0f);
    }

    public UiRow(float gap) {
        this.gap = Math.max(0.0f, gap);
    }

    public UiRow gap(float value) {
        this.gap = Math.max(0.0f, value);
        return this;
    }

    public UiRow padding(UiInsets value) {
        this.padding = Objects.requireNonNull(value, "padding");
        return this;
    }

    public UiRow crossAlign(UiAlign value) {
        this.crossAlign = Objects.requireNonNull(value, "crossAlign");
        return this;
    }

    public UiRow mainAlign(UiAlign value) {
        this.mainAlign = Objects.requireNonNull(value, "mainAlign");
        return this;
    }

    public UiRow wrap(boolean value) {
        this.wrap = value;
        return this;
    }

    public UiRow wrap() {
        return wrap(true);
    }

    public boolean wraps() {
        return wrap;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float innerWidth = Math.max(0.0f, availableWidth - padding.horizontal());
        if (wrap) {
            float lineWidth = 0.0f;
            float lineHeight = 0.0f;
            float widest = 0.0f;
            float totalHeight = 0.0f;
            int lines = 0;
            int itemsInLine = 0;
            for (UiNode child : children()) {
                if (!child.visible()) {
                    continue;
                }
                UiSize size = child.measure(ctx, innerWidth, Float.MAX_VALUE);
                float childWidth = Math.min(innerWidth, size.width());
                if (itemsInLine > 0 && lineWidth + gap + childWidth > innerWidth) {
                    widest = Math.max(widest, lineWidth);
                    totalHeight += lineHeight;
                    lines++;
                    lineWidth = 0.0f;
                    lineHeight = 0.0f;
                    itemsInLine = 0;
                }
                lineWidth += (itemsInLine > 0 ? gap : 0.0f) + childWidth;
                lineHeight = Math.max(lineHeight, size.height());
                itemsInLine++;
            }
            if (itemsInLine > 0) {
                widest = Math.max(widest, lineWidth);
                totalHeight += lineHeight;
                lines++;
            }
            if (lines > 1) {
                totalHeight += gap * (lines - 1);
            }
            return clampSize(Math.min(availableWidth, widest + padding.horizontal()),
                    totalHeight + padding.vertical());
        }
        float totalWidth = 0.0f;
        float maxHeight = 0.0f;
        float growSum = 0.0f;
        int visible = 0;
        List<UiNode> flow = new ArrayList<>();
        List<UiSize> sizes = new ArrayList<>();
        for (UiNode child : children()) {
            if (!child.visible()) {
                continue;
            }
            UiSize size = child.measure(ctx, innerWidth, availableHeight);
            flow.add(child);
            sizes.add(size);
            totalWidth += size.width();
            growSum += child.grow();
            visible++;
        }
        if (visible > 1) {
            totalWidth += gap * (visible - 1);
        }
        float extra = innerWidth - totalWidth;
        if (growSum <= 0.0f) {
            extra = 0.0f;
        }
        for (int index = 0; index < flow.size(); index++) {
            UiNode child = flow.get(index);
            UiSize size = sizes.get(index);
            float growExtra = growSum > 0.0f && child.grow() > 0.0f
                    ? extra * (child.grow() / growSum) : 0.0f;
            float width = Math.max(0.0f, size.width() + growExtra);
            float childHeight = growExtra == 0.0f
                    ? size.height()
                    : child.measure(ctx, width, availableHeight).height();
            maxHeight = Math.max(maxHeight, childHeight);
        }
        return clampSize(Math.min(availableWidth, totalWidth + padding.horizontal()),
                maxHeight + padding.vertical());
    }

    @Override
    public void arrange(UiLayoutContext ctx, UiRect bounds) {
        setBounds(applySizeConstraints(ctx, bounds));
        UiRect inner = bounds().inset(padding);
        if (wrap) {
            arrangeWrapped(ctx, inner);
            return;
        }
        float innerWidth = inner.width();
        List<UiNode> flow = new ArrayList<>();
        List<UiSize> sizes = new ArrayList<>();
        float baseWidth = 0.0f;
        float growSum = 0.0f;
        float maxHeight = 0.0f;
        for (UiNode child : children) {
            if (!child.visible()) {
                continue;
            }
            UiSize size = child.measure(ctx, innerWidth, inner.height());
            flow.add(child);
            sizes.add(size);
            baseWidth += size.width();
            growSum += child.grow();
            maxHeight = Math.max(maxHeight, size.height());
        }
        if (flow.size() > 1) {
            baseWidth += gap * (flow.size() - 1);
        }
        float extra = innerWidth - baseWidth;
        if (growSum <= 0.0f) {
            extra = 0.0f;
        }
        float usedWidth = baseWidth + extra;
        float offsetX = switch (mainAlign) {
            case CENTER -> Math.max(0.0f, (innerWidth - usedWidth) * 0.5f);
            case END -> Math.max(0.0f, innerWidth - usedWidth);
            default -> 0.0f;
        };
        float cursorX = inner.x() + offsetX;
        for (int index = 0; index < flow.size(); index++) {
            UiNode child = flow.get(index);
            UiSize size = sizes.get(index);
            float growExtra = growSum > 0.0f && child.grow() > 0.0f ? extra * (child.grow() / growSum) : 0.0f;
            float width = Math.max(0.0f, size.width() + growExtra);
            UiSize measured = growExtra == 0.0f ? size : child.measure(ctx, width, inner.height());
            float height = crossAlign == UiAlign.STRETCH || child.isStretch()
                    ? inner.height()
                    : Math.min(inner.height(), measured.height());
            float y = switch (crossAlign) {
                case CENTER -> inner.y() + (inner.height() - height) * 0.5f;
                case END -> inner.y() + inner.height() - height;
                default -> inner.y();
            };
            child.arrange(ctx, new UiRect(cursorX, y, width, height));
            cursorX += width + gap;
        }
    }

    private void arrangeWrapped(UiLayoutContext ctx, UiRect inner) {
        float innerWidth = inner.width();
        List<UiNode> flow = new ArrayList<>();
        List<UiSize> sizes = new ArrayList<>();
        float lineWidth = 0.0f;
        float lineHeight = 0.0f;
        float cursorY = inner.y();
        for (UiNode child : children) {
            if (!child.visible()) {
                continue;
            }
            UiSize size = child.measure(ctx, innerWidth, Float.MAX_VALUE);
            float childWidth = Math.min(innerWidth, child.hasFixedWidth() ? child.preferredWidth() : size.width());
            if (!flow.isEmpty() && lineWidth + gap + childWidth > innerWidth) {
                placeWrappedLine(ctx, flow, sizes, inner.x(), cursorY, lineWidth, lineHeight);
                cursorY += lineHeight + gap;
                flow.clear();
                sizes.clear();
                lineWidth = 0.0f;
                lineHeight = 0.0f;
            }
            float width = child.hasFixedWidth() ? child.preferredWidth() : childWidth;
            flow.add(child);
            sizes.add(new UiSize(width, size.height()));
            lineWidth += (flow.size() > 1 ? gap : 0.0f) + width;
            lineHeight = Math.max(lineHeight, size.height());
        }
        if (!flow.isEmpty()) {
            placeWrappedLine(ctx, flow, sizes, inner.x(), cursorY, lineWidth, lineHeight);
        }
    }

    private void placeWrappedLine(UiLayoutContext ctx, List<UiNode> flow, List<UiSize> sizes,
            float startX, float y, float lineWidth, float lineHeight) {
        float x = startX;
        for (int index = 0; index < flow.size(); index++) {
            UiNode child = flow.get(index);
            UiSize size = sizes.get(index);
            child.arrange(ctx, new UiRect(x, y, size.width(), size.height()));
            x += size.width() + gap;
        }
    }
}
