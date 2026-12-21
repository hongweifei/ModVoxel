package dev.modvoxel.client.ui;

import dev.modvoxel.client.ui.internal.host.UiNodeNavigator;

import java.util.Objects;

/**
 * 垂直可滚动视口包裹单个内容节点（通常是一列）。将滚动偏移固定到 {@code [0, contentHeight - viewportHeight]}，将绘制的内容剪辑到视口，并支持鼠标滚轮、滚动条拇指拖动/轨迹跳转、触摸拖动和滚动条键盘步进。仅绘制可见剪辑区域；内容中的子控件仍然接受剪辑到视口的命中测试。
 *
 * <p>对于长列表，调用者应使用虚拟化的行回调 {@link dev.modvoxel.client.ui.widget.UiVirtualList} 作为内容，无需实例化数千行节点。</p>
 */
public class UiScrollView extends UiContainer {

    private UiNode content;
    private final UiScrollbar scrollbar;
    private UiInsets padding = UiInsets.ZERO;
    private float scrollOffset;
    private float contentHeight;
    private float viewportHeight;
    private float maxScroll;
    private boolean dragging;
    private float dragStartY;
    private float dragStartOffset;
    private boolean pinToBottomPending;
    private boolean pendingScrollTo;
    private float pendingScrollOffset;
    private String pendingRevealId = "";

    public UiScrollView() {
        this(null);
    }

    public UiScrollView(UiNode content) {
        this.scrollbar = new UiScrollbar();
        this.scrollbar.onChange(this::onScrollbarChanged);
        if (content != null) {
            setContent(content);
        }
        grow(1.0f);
    }

    public UiScrollView padding(UiInsets value) {
        this.padding = Objects.requireNonNull(value, "padding");
        return this;
    }

    /** 替换单个可滚动内容节点。 */
    public UiScrollView setContent(UiNode newContent) {
        clear();
        this.content = newContent;
        if (newContent != null) {
            add(newContent);
        }
        scrollbar.setParent(null);
        add(scrollbar);
        scrollOffset = 0.0f;
        invalidateLayout();
        return this;
    }

    public UiNode content() {
        return content;
    }

    public UiScrollbar scrollbar() {
        return scrollbar;
    }

    public float scrollOffset() {
        return scrollOffset;
    }

    public float maxScroll() {
        return maxScroll;
    }

    public float contentHeight() {
        return contentHeight;
    }

    /** 内部剪裁的高度视口（填充后），在布局之后可用。 */
    public float viewportHeight() {
        return viewportHeight;
    }

    @Override
    public boolean clipsChildren() {
        return true;
    }

    @Override
    public boolean scrollable() {
        return true;
    }

    /** 设置滚动偏移量，固定到当前内容边界。 */
    public UiScrollView scrollTo(float offset) {
        pendingScrollTo = false;
        float clamped = Math.max(0.0f, Math.min(maxScroll, offset));
        if (Math.abs(clamped - scrollOffset) > 1.0e-4f) {
            scrollOffset = clamped;
            scrollbar.setValueSilently(clamped);
            invalidateLayout();
        }
        return this;
    }

    /**
     * 请求一个滚动偏移量，该偏移量在下一个布局传递时固定在内容边界上。被界面用来重建他们的控件树以保持读取位置稳定。
     */
    public UiScrollView scrollToPending(float offset) {
        pendingScrollTo = true;
        pendingScrollOffset = offset;
        pinToBottomPending = false;
        invalidateLayout();
        return this;
    }

    /**
     * 确保具有提供的稳定 ID 的节点在下一次布局传递后在视口中最低程度可见（用于在重建过程中保持寻呼机控件可见）。
     */
    public UiScrollView revealPending(String nodeId) {
        pendingRevealId = nodeId == null ? "" : nodeId;
        invalidateLayout();
        return this;
    }

    public UiScrollView scrollBy(float delta) {
        return scrollTo(scrollOffset + delta);
    }

    /** 请求在下一个布局通道（聊天日志）中将滚动偏移捕捉到底部。 */
    public UiScrollView pinToBottom() {
        pendingScrollTo = false;
        pinToBottomPending = true;
        invalidateLayout();
        return this;
    }

    private float reserveWidth(UiTheme theme) {
        return theme.controls().scrollbarWidth() + theme.spacing().xs();
    }

    private void onScrollbarChanged(float newValue) {
        scrollOffset = Math.max(0.0f, Math.min(maxScroll, newValue));
        scrollbar.setValueSilently(scrollOffset);
        invalidateLayout();
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        UiTheme theme = ctx.theme();
        float innerWidth = Math.max(0.0f, availableWidth - padding.horizontal());
        float contentWidth = Math.max(0.0f, innerWidth - reserveWidth(theme));
        UiSize contentSize = content == null ? UiSize.ZERO : content.measure(ctx, contentWidth, Float.MAX_VALUE);
        contentHeight = contentSize.height();
        float height = hasFixedHeight()
                ? preferredHeight()
                : Math.min(availableHeight, contentHeight + padding.vertical());
        float width = hasFixedWidth()
                ? preferredWidth()
                : Math.min(availableWidth, Math.max(120.0f, contentSize.width() + reserveWidth(theme) + padding.horizontal()));
        return clampSize(width, height);
    }

    @Override
    public void arrange(UiLayoutContext ctx, UiRect bounds) {
        super.arrange(ctx, bounds);
        UiTheme theme = ctx.theme();
        UiRect inner = bounds().inset(padding);
        float contentWidth = Math.max(0.0f, inner.width() - reserveWidth(theme));
        UiSize contentSize = content == null ? UiSize.ZERO : content.measure(ctx, contentWidth, Float.MAX_VALUE);
        contentHeight = contentSize.height();
        viewportHeight = inner.height();
        maxScroll = Math.max(0.0f, contentHeight - viewportHeight);
        if (pinToBottomPending) {
            pinToBottomPending = false;
            scrollOffset = maxScroll;
        } else if (pendingScrollTo) {
            pendingScrollTo = false;
            scrollOffset = Math.max(0.0f, Math.min(maxScroll, pendingScrollOffset));
        }
        scrollOffset = Math.max(0.0f, Math.min(maxScroll, scrollOffset));
        if (content != null) {
            content.arrange(ctx, new UiRect(inner.x(), inner.y() - scrollOffset, contentWidth,
                    Math.max(contentHeight, viewportHeight)));
            String revealId = pendingRevealId;
            pendingRevealId = "";
            if (!revealId.isEmpty()) {
                UiNode target = UiNodeNavigator.findById(content, revealId);
                if (target != null) {
                    UiRect viewport = new UiRect(inner.x(), inner.y(), contentWidth, viewportHeight);
                    UiRect targetBounds = target.bounds();
                    float delta = 0.0f;
                    if (targetBounds.y() < viewport.y()) {
                        delta = targetBounds.y() - viewport.y();
                    } else if (targetBounds.y1() > viewport.y1()) {
                        delta = targetBounds.y1() - viewport.y1();
                    }
                    if (delta != 0.0f) {
                        scrollOffset = Math.max(0.0f, Math.min(maxScroll, scrollOffset + delta));
                        content.arrange(ctx, new UiRect(inner.x(), inner.y() - scrollOffset, contentWidth,
                                Math.max(contentHeight, viewportHeight)));
                    }
                }
            }
        }
        scrollbar.visible(maxScroll > 0.0f);
        scrollbar.setMetrics(contentHeight, viewportHeight, scrollOffset);
        float scrollbarWidth = Math.max(10.0f, theme.controls().scrollbarWidth());
        scrollbar.arrange(ctx, new UiRect(bounds().x1() - scrollbarWidth - 1.0f, inner.y(), scrollbarWidth, inner.height()));
    }

    @Override
    public void draw(UiPainter painter) {
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        UiRect inner = rect.inset(padding);
        painter.pushClip(inner);
        try {
            if (content != null) {
                content.draw(painter);
            }
        } finally {
            painter.popClip();
        }
        if (scrollbar.visible()) {
            scrollbar.draw(painter);
        }
    }

    @Override
    public boolean onPointer(UiPointerEvent event) {
        if (!enabled()) {
            return false;
        }
        switch (event.type()) {
            case WHEEL -> {
                if (maxScroll <= 0.0f) {
                    return false;
                }
                scrollTo(scrollOffset - event.wheel() * 44.0f);
                return true;
            }
            case PRESS -> {
                if (event.button() != UiPointerEvent.Button.LEFT || !bounds().contains(event.x(), event.y())) {
                    return false;
                }
                dragging = true;
                dragStartY = event.y();
                dragStartOffset = scrollOffset;
                return true;
            }
            case MOVE -> {
                if (!dragging) {
                    return false;
                }
                scrollTo(dragStartOffset + (dragStartY - event.y()));
                return true;
            }
            case RELEASE -> {
                boolean was = dragging;
                dragging = false;
                return was;
            }
            default -> {
                return false;
            }
        }
    }
}
