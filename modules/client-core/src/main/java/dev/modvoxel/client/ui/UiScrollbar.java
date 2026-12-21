package dev.modvoxel.client.ui;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * 带有比例拇指的垂直滚动条、轨道点击跳转、拇指拖动和键盘步进。{@link UiScrollView} 嵌入一个并镜像其滚动偏移量；它还可以通过提供 {@link #onChange(Consumer)} 独立用于自定义虚拟化视图。
 */
public class UiScrollbar extends UiNode {

    private final boolean vertical;
    private float contentSize;
    private float viewportSize;
    private float value;
    private float maxScroll;
    private Consumer<Float> onChange;
    private boolean dragging;
    private float grabOffset;

    public UiScrollbar() {
        this(true);
    }

    public UiScrollbar(boolean vertical) {
        this.vertical = vertical;
        accessibility("scrollbar", vertical ? "vertical" : "horizontal");
        width(12.0f);
    }

    public UiScrollbar onChange(Consumer<Float> callback) {
        this.onChange = callback;
        return this;
    }

    public boolean vertical() {
        return vertical;
    }

    public float value() {
        return value;
    }

    public float maxScroll() {
        return maxScroll;
    }

    /** 从所属滚动视图更新几何图形，而不触发更改回调。 */
    public void setMetrics(float contentSize, float viewportSize, float value) {
        this.contentSize = Math.max(0.0f, contentSize);
        this.viewportSize = Math.max(0.0f, viewportSize);
        this.maxScroll = Math.max(0.0f, this.contentSize - this.viewportSize);
        this.value = Math.max(0.0f, Math.min(this.maxScroll, value));
    }

    /** 更新值而不触发更改回调。 */
    public void setValueSilently(float newValue) {
        this.value = Math.max(0.0f, Math.min(maxScroll, newValue));
    }

    public void setValue(float newValue) {
        float clamped = Math.max(0.0f, Math.min(maxScroll, newValue));
        if (Math.abs(clamped - value) < 1.0e-4f) {
            return;
        }
        value = clamped;
        if (onChange != null) {
            onChange.accept(value);
        }
    }

    private float thumbLength() {
        float track = trackLength();
        if (contentSize <= 0.0f || viewportSize >= contentSize) {
            return track;
        }
        return Math.min(track, Math.max(24.0f, track * (viewportSize / contentSize)));
    }

    private float trackLength() {
        return vertical ? bounds().height() : bounds().width();
    }

    private float thumbOffset() {
        float travel = trackLength() - thumbLength();
        if (travel <= 0.0f || maxScroll <= 0.0f) {
            return 0.0f;
        }
        return Math.max(0.0f, Math.min(travel, (value / maxScroll) * travel));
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
        UiTheme theme = ctx.theme();
        float thickness = Math.max(10.0f, theme.controls().scrollbarWidth() + 2.0f);
        if (vertical) {
            float height = hasFixedHeight() ? Math.min(preferredHeight(), availableHeight) : availableHeight;
            return clampSize(Math.min(availableWidth, thickness), height);
        }
        float width = hasFixedWidth() ? Math.min(preferredWidth(), availableWidth) : availableWidth;
        return clampSize(width, Math.min(availableHeight, thickness));
    }

    private float pointerPosition(UiPointerEvent event) {
        return vertical ? event.y() : event.x();
    }

    private boolean onThumb(float pointer) {
        float start = (vertical ? bounds().y() : bounds().x()) + thumbOffset();
        return pointer >= start && pointer <= start + thumbLength();
    }

    private void dragTo(float pointer) {
        float trackStart = vertical ? bounds().y() : bounds().x();
        float travel = trackLength() - thumbLength();
        if (travel <= 0.0f || maxScroll <= 0.0f) {
            return;
        }
        float thumbStart = Math.max(0.0f, Math.min(travel, pointer - grabOffset - trackStart));
        setValue((thumbStart / travel) * maxScroll);
    }

    @Override
    public boolean onPointer(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        float pointer = pointerPosition(event);
        if (event.type() == UiPointerEvent.Type.PRESS) {
            if (!bounds().contains(event.x(), event.y())) {
                return false;
            }
            dragging = true;
            if (onThumb(pointer)) {
                float thumbStart = (vertical ? bounds().y() : bounds().x()) + thumbOffset();
                grabOffset = pointer - thumbStart;
            } else {
                grabOffset = thumbLength() * 0.5f;
                dragTo(pointer);
            }
            return true;
        }
        if (event.type() == UiPointerEvent.Type.MOVE) {
            if (dragging) {
                dragTo(pointer);
            }
            return dragging;
        }
        if (event.type() == UiPointerEvent.Type.RELEASE) {
            boolean was = dragging;
            dragging = false;
            return was;
        }
        return false;
    }

    @Override
    public boolean onKey(UiKeyEvent event) {
        if (!enabled()) {
            return false;
        }
        float page = Math.max(40.0f, viewportSize * 0.8f);
        float step = 40.0f;
        switch (event.key()) {
            case UP, LEFT -> {
                setValue(value - (event.shift() ? page : step));
                return true;
            }
            case DOWN, RIGHT -> {
                setValue(value + (event.shift() ? page : step));
                return true;
            }
            case PAGE_UP -> {
                setValue(value - page);
                return true;
            }
            case PAGE_DOWN -> {
                setValue(value + page);
                return true;
            }
            case HOME -> {
                setValue(0.0f);
                return true;
            }
            case END -> {
                setValue(maxScroll);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    @Override
    public void draw(UiPainter painter) {
        UiRect rect = bounds();
        if (rect.isEmpty() || !visible()) {
            return;
        }
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        float radius = theme.radii().pill();
        if (vertical) {
            UiRect track = new UiRect(rect.x() + 2.0f, rect.y(), Math.max(4.0f, rect.width() - 4.0f), rect.height());
            painter.fillRound(track, radius, palette.surfaceSunken(), 0.45f);
            if (contentSize > viewportSize) {
                float thumbLength = thumbLength();
                float top = rect.y() + thumbOffset();
                float hover = ease(hoverProgress());
                float press = ease(pressProgress());
                int thumbColor = UiColors.mix(palette.borderStrong(), palette.accent(), Math.max(hover * 0.5f, press * 0.75f));
                if (painter.isFocused(this)) {
                    thumbColor = palette.focus();
                }
                painter.fillRound(new UiRect(track.x() + 1.0f, top + 1.0f, Math.max(4.0f, track.width() - 2.0f),
                        Math.max(8.0f, thumbLength - 2.0f)), radius, thumbColor, 0.95f);
            }
        } else {
            UiRect track = new UiRect(rect.x(), rect.y() + 2.0f, rect.width(), Math.max(4.0f, rect.height() - 4.0f));
            painter.fillRound(track, radius, palette.surfaceSunken(), 0.45f);
            if (contentSize > viewportSize) {
                float thumbLength = thumbLength();
                float left = rect.x() + thumbOffset();
                int thumbColor = painter.isFocused(this) ? palette.focus() : palette.borderStrong();
                painter.fillRound(new UiRect(left + 1.0f, track.y() + 1.0f, Math.max(8.0f, thumbLength - 2.0f),
                        Math.max(4.0f, track.height() - 2.0f)), radius, thumbColor, 0.95f);
            }
        }
    }
}
