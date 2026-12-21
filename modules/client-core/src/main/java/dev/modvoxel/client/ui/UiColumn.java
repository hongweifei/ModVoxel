package dev.modvoxel.client.ui;

import java.util.Objects;

/** 垂直布局容器具有填充、间隙、交叉/主对齐和增长权重。 */
public class UiColumn extends UiContainer {

    private float gap;
    private UiInsets padding = UiInsets.ZERO;
    private UiAlign crossAlign = UiAlign.STRETCH;
    private UiAlign mainAlign = UiAlign.START;

    public UiColumn() {
        this(0.0f);
    }

    public UiColumn(float gap) {
        this.gap = Math.max(0.0f, gap);
    }

    public UiColumn gap(float value) {
        this.gap = Math.max(0.0f, value);
        return this;
    }

    public UiColumn padding(UiInsets value) {
        this.padding = Objects.requireNonNull(value, "padding");
        return this;
    }

    public UiColumn padding(float all) {
        this.padding = UiInsets.all(all);
        return this;
    }

    public UiColumn crossAlign(UiAlign value) {
        this.crossAlign = Objects.requireNonNull(value, "crossAlign");
        return this;
    }

    public UiColumn mainAlign(UiAlign value) {
        this.mainAlign = Objects.requireNonNull(value, "mainAlign");
        return this;
    }

    public float gap() {
        return gap;
    }

    public UiInsets padding() {
        return padding;
    }

    public UiAlign crossAlign() {
        return crossAlign;
    }

    public UiAlign mainAlign() {
        return mainAlign;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float innerWidth = Math.max(0.0f, availableWidth - padding.horizontal());
        float totalHeight = 0.0f;
        float maxWidth = 0.0f;
        int visible = 0;
        for (UiNode child : children()) {
            if (!child.visible()) {
                continue;
            }
            UiSize size = child.measure(ctx, innerWidth, Float.MAX_VALUE);
            totalHeight += size.height();
            maxWidth = Math.max(maxWidth, size.width());
            visible++;
        }
        if (visible > 1) {
            totalHeight += gap * (visible - 1);
        }
        float width = Math.min(availableWidth, maxWidth + padding.horizontal());
        float height = totalHeight + padding.vertical();
        return clampSize(width, height);
    }

    @Override
    public void arrange(UiLayoutContext ctx, UiRect bounds) {
        setBounds(applySizeConstraints(ctx, bounds));
        UiRect inner = bounds().inset(padding);
        float innerWidth = inner.width();
        int visible = 0;
        float baseHeight = 0.0f;
        float growSum = 0.0f;
        for (UiNode child : children) {
            if (!child.visible()) {
                continue;
            }
            UiSize size = child.measure(ctx, innerWidth, Float.MAX_VALUE);
            baseHeight += size.height();
            growSum += child.grow();
            visible++;
        }
        if (visible > 1) {
            baseHeight += gap * (visible - 1);
        }
        float extra = inner.height() - baseHeight;
        if (growSum <= 0.0f) {
            extra = 0.0f;
        }
        float usedHeight = baseHeight + extra;
        float offsetY = switch (mainAlign) {
            case CENTER -> Math.max(0.0f, (inner.height() - usedHeight) * 0.5f);
            case END -> Math.max(0.0f, inner.height() - usedHeight);
            default -> 0.0f;
        };
        float cursorY = inner.y() + offsetY;
        for (UiNode child : children) {
            if (!child.visible()) {
                continue;
            }
            UiSize size = child.measure(ctx, innerWidth, Float.MAX_VALUE);
            float growExtra = growSum > 0.0f && child.grow() > 0.0f ? extra * (child.grow() / growSum) : 0.0f;
            float height = Math.max(0.0f, size.height() + growExtra);
            float width = alignedCrossSize(child, size.width(), innerWidth, crossAlign);
            float x = switch (crossAlign) {
                case CENTER -> inner.x() + (innerWidth - width) * 0.5f;
                case END -> inner.x() + innerWidth - width;
                default -> inner.x();
            };
            child.arrange(ctx, new UiRect(x, cursorY, width, height));
            cursorY += height + gap;
        }
    }
}
