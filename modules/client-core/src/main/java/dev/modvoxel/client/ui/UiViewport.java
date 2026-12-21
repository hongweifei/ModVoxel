package dev.modvoxel.client.ui;

import java.util.Objects;

/**
 * 响应式视口将帧缓冲区像素映射到虚拟 UI 单元。
 *
 * <p>布局发生在虚拟单元中。{@link #scale} 是画家使用的换算系数；所有物理坐标均舍入为整个帧缓冲区像素，因此边框和文本保持清晰。安全区域保留交互内容避免的平台剪切/插入空间（以帧缓冲区像素为单位）。断点源自虚拟尺寸，不依赖原始像素，因此相同的布局服务于 960x540、1280x720、1920x1080 和手机宽高比。</p>
 */
public record UiViewport(
        int framebufferWidth,
        int framebufferHeight,
        float scale,
        float safeLeft,
        float safeTop,
        float safeRight,
        float safeBottom) {

    private static final UiLayoutData.Viewport LAYOUT = UiLayoutData.data().viewport();

    /** 最小的虚拟画布，因此布局永远不会在微小的帧缓冲区上崩溃。 */
    public static final float MIN_VIRTUAL_WIDTH = LAYOUT.minVirtualWidth();
    public static final float MIN_VIRTUAL_HEIGHT = LAYOUT.minVirtualHeight();
    /** 虚拟像素的断点阈值。 */
    public static final float COMPACT_MAX_WIDTH = LAYOUT.compactMaxWidth();
    public static final float REGULAR_MAX_WIDTH = LAYOUT.regularMaxWidth();
    public static final float MAX_SCALE = LAYOUT.maxScale();
    /** Sentinel 的意思是“从帧缓冲区分辨率和 DPI 自动导出比例”。 */
    public static final float AUTO_SCALE = 0.0f;
    /** 自动缩放的目标虚拟画布（大约 1280x720 逻辑布局）。 */
    public static final float TARGET_VIRTUAL_WIDTH = LAYOUT.targetVirtualWidth();
    public static final float TARGET_VIRTUAL_HEIGHT = LAYOUT.targetVirtualHeight();

    public enum Breakpoint {
        /** 电话和小窗户。 */
        COMPACT,
        /** 默认桌面窗口。 */
        REGULAR,
        /** 大显示器和 1080p+ 虚拟画布。 */
        EXPANDED
    }

    public UiViewport {
        if (framebufferWidth < 0 || framebufferHeight < 0) {
            throw new IllegalArgumentException("Framebuffer dimensions must not be negative");
        }
        if (!Float.isFinite(scale) || scale <= 0.0f) {
            throw new IllegalArgumentException("UI scale must be finite and positive");
        }
        scale = Math.max(0.25f, Math.min(MAX_SCALE, scale));
        safeLeft = sanitizeInset(safeLeft, framebufferWidth);
        safeTop = sanitizeInset(safeTop, framebufferHeight);
        safeRight = sanitizeInset(safeRight, framebufferWidth);
        safeBottom = sanitizeInset(safeBottom, framebufferHeight);
        if (safeLeft + safeRight > framebufferWidth) {
            float half = framebufferWidth * 0.5f;
            safeLeft = Math.min(safeLeft, half);
            safeRight = Math.min(safeRight, half);
        }
        if (safeTop + safeBottom > framebufferHeight) {
            float half = framebufferHeight * 0.5f;
            safeTop = Math.min(safeTop, half);
            safeBottom = Math.min(safeBottom, half);
        }
    }

    private static float sanitizeInset(float value, int limit) {
        if (!Float.isFinite(value) || value < 0.0f) {
            return 0.0f;
        }
        return Math.min(value, limit);
    }

    /** 视口没有安全区域插图和提供的虚拟比例。 */
    public static UiViewport of(int framebufferWidth, int framebufferHeight, float scale) {
        return new UiViewport(framebufferWidth, framebufferHeight, scale, 0.0f, 0.0f, 0.0f, 0.0f);
    }

    /**
     * 自动视口秤。{@link #AUTO_SCALE} 派生出一个 DPI 感知的默认值，目标是大约 1280x720 的虚拟画布（捕捉到 0.25 步长，永远不会低于 1x）；正值是明确的用户比例（1x/1.5x/2x/3x）。两者都有上限，因此虚拟画布永远不会低于
     * {@link #MIN_VIRTUAL_WIDTH}x{@link #MIN_VIRTUAL_HEIGHT}。
     */
    public static UiViewport auto(int framebufferWidth, int framebufferHeight, float userScale) {
        return auto(framebufferWidth, framebufferHeight, userScale, 1.0f, 0.0f, 0.0f, 0.0f, 0.0f);
    }

    public static UiViewport auto(
            int framebufferWidth,
            int framebufferHeight,
            float userScale,
            float safeLeft,
            float safeTop,
            float safeRight,
            float safeBottom) {
        return auto(framebufferWidth, framebufferHeight, userScale, 1.0f,
                safeLeft, safeTop, safeRight, safeBottom);
    }

    /** 自动视口还接收 OS 窗口内容比例，以实现 DPI 感知默认值。 */
    public static UiViewport auto(
            int framebufferWidth,
            int framebufferHeight,
            float userScale,
            float contentScale,
            float safeLeft,
            float safeTop,
            float safeRight,
            float safeBottom) {
        if (!Float.isFinite(userScale) || userScale < 0.0f) {
            throw new IllegalArgumentException("UI scale must be finite and non-negative (0 = Auto)");
        }
        float effective = userScale == AUTO_SCALE
                ? suggestedAutoScale(framebufferWidth, framebufferHeight, contentScale)
                : Math.max(0.25f, Math.min(MAX_SCALE, userScale));
        if (framebufferWidth > 0 && framebufferHeight > 0) {
            float fit = Math.min(framebufferWidth / MIN_VIRTUAL_WIDTH, framebufferHeight / MIN_VIRTUAL_HEIGHT);
            effective = Math.min(effective, fit);
        }
        return new UiViewport(framebufferWidth, framebufferHeight, effective,
                safeLeft, safeTop, safeRight, safeBottom);
    }

    /** 针对帧缓冲区大小和 OS 内容缩放的确定性自动缩放建议。 */
    public static float suggestedAutoScale(int framebufferWidth, int framebufferHeight, float contentScale) {
        if (framebufferWidth <= 0 || framebufferHeight <= 0) {
            return 1.0f;
        }
        float fit = Math.min(framebufferWidth / TARGET_VIRTUAL_WIDTH,
                framebufferHeight / TARGET_VIRTUAL_HEIGHT);
        float dpi = Float.isFinite(contentScale) && contentScale > 0.0f
                ? Math.min(MAX_SCALE, contentScale) : 1.0f;
        float scale = Math.max(1.0f, Math.max(fit, dpi));
        scale = Math.round(scale * 4.0f) / 4.0f;
        float minFit = Math.min(framebufferWidth / MIN_VIRTUAL_WIDTH,
                framebufferHeight / MIN_VIRTUAL_HEIGHT);
        return Math.max(0.25f, Math.min(MAX_SCALE, Math.min(scale, minFit)));
    }

    /** 虚拟画布宽度。 */
    public float virtualWidth() {
        return framebufferWidth / scale;
    }

    /** 虚拟画布高度。 */
    public float virtualHeight() {
        return framebufferHeight / scale;
    }

    /** 虚拟画布边界。 */
    public UiRect canvas() {
        return new UiRect(0.0f, 0.0f, virtualWidth(), virtualHeight());
    }

    /** 虚拟单元中的安全区域。 */
    public UiRect safeRect() {
        float x = safeLeft / scale;
        float y = safeTop / scale;
        float w = Math.max(0.0f, (framebufferWidth - safeLeft - safeRight) / scale);
        float h = Math.max(0.0f, (framebufferHeight - safeTop - safeBottom) / scale);
        return new UiRect(x, y, w, h);
    }

    public Breakpoint breakpoint() {
        float width = virtualWidth();
        if (width < COMPACT_MAX_WIDTH) {
            return Breakpoint.COMPACT;
        }
        if (width < REGULAR_MAX_WIDTH) {
            return Breakpoint.REGULAR;
        }
        return Breakpoint.EXPANDED;
    }

    public boolean isCompact() {
        return breakpoint() == Breakpoint.COMPACT;
    }

    /** 将虚拟坐标向外舍入到整个物理像素，然后返回到虚拟单位。 */
    public float snap(float virtual) {
        return Math.round(virtual * scale) / scale;
    }

    /** 将虚拟长度捕捉到至少一个物理像素。 */
    public float snapLength(float virtualLength) {
        float physical = Math.max(1.0f, Math.round(virtualLength * scale));
        return physical / scale;
    }

    /** 虚拟 x 坐标的帧缓冲区像素 x。 */
    public float toPhysicalX(float virtualX) {
        return Math.round(virtualX * scale);
    }

    /** 虚拟 y 坐标的帧缓冲区像素 y。 */
    public float toPhysicalY(float virtualY) {
        return Math.round(virtualY * scale);
    }

    /** 将物理指针坐标转换为虚拟单位。 */
    public float toVirtualX(float physicalX) {
        return physicalX / scale;
    }

    public float toVirtualY(float physicalY) {
        return physicalY / scale;
    }

    /** 将矩形夹入虚拟画布，尽可能保留大小。 */
    public UiRect clamp(UiRect rect) {
        Objects.requireNonNull(rect, "rect");
        float maxX = Math.max(0.0f, virtualWidth() - rect.width());
        float maxY = Math.max(0.0f, virtualHeight() - rect.height());
        float x = Math.max(0.0f, Math.min(maxX, rect.x()));
        float y = Math.max(0.0f, Math.min(maxY, rect.y()));
        return rect.withPosition(x, y);
    }
}
