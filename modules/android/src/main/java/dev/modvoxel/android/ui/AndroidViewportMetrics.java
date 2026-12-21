package dev.modvoxel.android.ui;

import dev.modvoxel.client.ui.UiViewport;

/**
 * 与平台无关的 Android 视口数学由 {@link dev.modvoxel.android.client.GameRenderer} 共享、测试和活动的显示指标。使用 Android 显示密度作为 OS
 * 内容比例以及切口/系统栏的安全区域插入，将帧缓冲区像素转换为共享响应式虚拟画布。
 */
public final class AndroidViewportMetrics {

    private AndroidViewportMetrics() {
    }

    /** 验证密度/内容量表并将其归一化为有限正值。 */
    public static float contentScale(float density) {
        return Float.isFinite(density) && density > 0.0f ? density : 1.0f;
    }

    /** 将非有限或负安全区域插入清理为零。 */
    public static float inset(float value) {
        return Float.isFinite(value) && value > 0.0f ? value : 0.0f;
    }

    /**
     * 为实时 Android 帧缓冲区构建共享 {@link UiViewport}。
     *
     * @param framebufferWidth 当前可绘制宽度（以像素为单位），非负
     * @param framebufferHeight 当前可绘制高度（以像素为单位），非负
     * @param userScale 共享 UI 比例首选项（{@link UiViewport#AUTO_SCALE} 表示自动）
     * @param contentScale Android 显示密度（例如 {@code densityDpi / 160f}）
     * @param safeLeft 帧缓冲区像素中的左侧切口/系统栏插入
     * @param safeTop 帧缓冲区像素中的顶部切口/系统栏插入
     * @param safeRight 帧缓冲区像素中的右侧切口/系统栏插入
     * @param safeBottom 帧缓冲区像素中的底部切口/系统栏插入
     */
    public static UiViewport viewport(
            int framebufferWidth,
            int framebufferHeight,
            float userScale,
            float contentScale,
            float safeLeft,
            float safeTop,
            float safeRight,
            float safeBottom) {
        if (framebufferWidth < 0 || framebufferHeight < 0) {
            throw new IllegalArgumentException(
                    "Framebuffer dimensions must not be negative: "
                            + framebufferWidth + "x" + framebufferHeight);
        }
        return UiViewport.auto(
                framebufferWidth,
                framebufferHeight,
                userScale,
                contentScale(contentScale),
                inset(safeLeft),
                inset(safeTop),
                inset(safeRight),
                inset(safeBottom));
    }

    /**
     * 将视图坐标映射到标准化 {@code [0, 1]} 范围，用于从 Android 触摸覆盖层传输到 GL 线程。无效/零视图范围产生 {@code 0}。
     */
    public static float normalizeCoordinate(float coordinate, float extent) {
        if (!Float.isFinite(coordinate) || !Float.isFinite(extent) || extent <= 0.0f) {
            return 0.0f;
        }
        return coordinate / extent;
    }

    /**
     * 将视图空间坐标直接映射到帧缓冲区像素，然后映射到虚拟 UI 单位。用于验证当视图、表面和 UI 比例发生变化时，触摸测试是否保持对齐。
     */
    public static float mapViewToVirtual(
            float coordinate,
            float viewExtent,
            int framebufferExtent,
            float uiScale) {
        if (!Float.isFinite(uiScale) || uiScale <= 0.0f) {
            throw new IllegalArgumentException("uiScale must be finite and positive, got " + uiScale);
        }
        float normalized = normalizeCoordinate(coordinate, viewExtent);
        return (float) ((double) normalized * Math.max(0, framebufferExtent) / uiScale);
    }
}
