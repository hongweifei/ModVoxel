package dev.modvoxel.client.ui;

import java.util.Objects;

/** 重叠堆栈容器（每个轴对齐；STRETCH 填充堆栈）。 */
public class UiStack extends UiContainer {

    private UiInsets padding = UiInsets.ZERO;
    private UiAlign horizontal = UiAlign.STRETCH;
    private UiAlign vertical = UiAlign.STRETCH;

    public UiStack() {
    }

    public UiStack padding(UiInsets value) {
        this.padding = Objects.requireNonNull(value, "padding");
        return this;
    }

    public UiStack align(UiAlign horizontalAlign, UiAlign verticalAlign) {
        this.horizontal = Objects.requireNonNull(horizontalAlign, "horizontalAlign");
        this.vertical = Objects.requireNonNull(verticalAlign, "verticalAlign");
        return this;
    }

    public UiInsets padding() {
        return padding;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float innerWidth = Math.max(0.0f, availableWidth - padding.horizontal());
        float innerHeight = Math.max(0.0f, availableHeight - padding.vertical());
        float maxWidth = 0.0f;
        float maxHeight = 0.0f;
        for (UiNode child : children()) {
            if (!child.visible()) {
                continue;
            }
            UiSize size = child.measure(ctx, innerWidth, innerHeight);
            maxWidth = Math.max(maxWidth, size.width());
            maxHeight = Math.max(maxHeight, size.height());
        }
        return clampSize(maxWidth + padding.horizontal(), maxHeight + padding.vertical());
    }

    @Override
    public void arrange(UiLayoutContext ctx, UiRect bounds) {
        setBounds(applySizeConstraints(ctx, bounds));
        UiRect inner = bounds().inset(padding);
        for (UiNode child : children) {
            if (!child.visible()) {
                continue;
            }
            UiSize size = child.measure(ctx, inner.width(), inner.height());
            float width = horizontal == UiAlign.STRETCH && !child.hasFixedWidth()
                    ? inner.width() : Math.min(inner.width(), size.width());
            float height = vertical == UiAlign.STRETCH && !child.hasFixedHeight()
                    ? inner.height() : Math.min(inner.height(), size.height());
            // STRETCH 当孩子灵活时填充；固定大小的子项居中，因此对话框
            // 面板位于视口中间，不紧靠左上角。
            float x = switch (horizontal) {
                case CENTER -> inner.x() + (inner.width() - width) * 0.5f;
                case END -> inner.x() + inner.width() - width;
                default -> inner.x() + (inner.width() - width) * 0.5f;
            };
            float y = switch (vertical) {
                case CENTER -> inner.y() + (inner.height() - height) * 0.5f;
                case END -> inner.y() + inner.height() - height;
                default -> inner.y() + (inner.height() - height) * 0.5f;
            };
            child.arrange(ctx, new UiRect(x, y, width, height));
        }
    }
}
