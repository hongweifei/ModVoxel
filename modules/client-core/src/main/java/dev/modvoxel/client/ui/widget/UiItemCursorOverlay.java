package dev.modvoxel.client.ui.widget;

import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiLayoutContext;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiPainter;
import dev.modvoxel.client.ui.UiRect;
import dev.modvoxel.client.ui.UiSize;
import dev.modvoxel.client.ui.UiTextRole;
import dev.modvoxel.client.ui.UiTheme;

/**
 * 在清单/容器拖动期间，幽灵物品跟随指针。绘制阴影图标加上堆栈计数，并且从不参与命中测试（它是界面堆栈的最后一个子级）。
 */
public final class UiItemCursorOverlay extends UiNode {

    private final UiIcon icon;
    private final int count;
    private final boolean dragging;

    public UiItemCursorOverlay(UiIcon icon, int count, boolean dragging) {
        this.icon = icon;
        this.count = count;
        this.dragging = dragging;
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        return new UiSize(availableWidth, availableHeight);
    }

    @Override
    public void draw(UiPainter painter) {
        float px = painter.pointerX();
        float py = painter.pointerY();
        if (px < 0.0f || py < 0.0f) {
            return;
        }
        UiTheme theme = painter.theme();
        float size = 36.0f;
        UiRect rect = new UiRect(px - size * 0.5f, py - size * 0.5f, size, size);
        painter.fillRound(new UiRect(rect.x() - 3.0f, rect.y() - 3.0f, rect.width() + 6.0f, rect.height() + 6.0f),
                theme.radii().sm(), theme.palette().shadow(), 0.55f);
        if (icon != null) {
            icon.draw(painter, rect, dragging ? 0.9f : 1.0f);
        }
        if (count > 1) {
            String text = Integer.toString(count);
            float w = painter.measureWidth(text, UiTextRole.CAPTION);
            float h = painter.measureHeight(UiTextRole.CAPTION);
            painter.fillRound(new UiRect(rect.x1() - w - 6.0f, rect.y1() - h - 4.0f, w + 6.0f, h + 3.0f),
                    theme.radii().sm(), theme.palette().surface(), 0.82f);
            painter.text(text, rect.x1() - 3.0f - w, rect.y1() - h - 2.0f, UiTextRole.CAPTION,
                    theme.palette().text(), 1.0f, dev.modvoxel.client.text.TextAlignment.LEFT);
        }
    }
}
