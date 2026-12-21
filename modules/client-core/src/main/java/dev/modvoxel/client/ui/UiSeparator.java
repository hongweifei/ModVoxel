package dev.modvoxel.client.ui;

/** 使用边框标记绘制的水平或垂直分隔线。 */
public class UiSeparator extends UiNode {

    private boolean vertical;

    public UiSeparator() {
        height(1.0f);
    }

    public static UiSeparator horizontal() {
        return new UiSeparator();
    }

    public static UiSeparator vertical() {
        UiSeparator separator = new UiSeparator();
        separator.vertical = true;
        separator.width(1.0f);
        return separator;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        if (vertical) {
            return clampSize(ctx.snap(1.0f), Math.min(availableHeight, 24.0f));
        }
        return clampSize(availableWidth, ctx.snap(1.0f));
    }

    @Override
    public void draw(UiPainter painter) {
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        if (vertical) {
            painter.fill(new UiRect(rect.centerX() - 0.5f, rect.y(), 1.0f, rect.height()), painter.theme().tone(UiTone.BORDER), 0.9f);
        } else {
            painter.fill(new UiRect(rect.x(), rect.centerY() - 0.5f, rect.width(), 1.0f), painter.theme().tone(UiTone.BORDER), 0.9f);
        }
    }
}
