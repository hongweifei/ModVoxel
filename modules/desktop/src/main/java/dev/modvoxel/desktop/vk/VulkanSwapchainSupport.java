package dev.modvoxel.desktop.vk;

/** 纯交换链范围/娱乐策略助手，与本机 Vulkan 调用分开。 */
final class VulkanSwapchainSupport {

    /** 解决了正交换链范围，或当表面最小化/零大小时的 null。 */
    record Extent(int width, int height) {
    }

    private VulkanSwapchainSupport() {
    }

    /**
     * 根据表面功能和窗口帧缓冲区大小解析交换链范围。
     *
     * @param currentWidth 表面报告的当前范围宽度（未定义时可能为 -1，或 0）
     * @param currentHeight 表面报告的当前范围高度
     * @param minWidth 最小图像范围宽度
     * @param minHeight 最小图像范围高度
     * @param maxWidth 最大图像范围宽度
     * @param maxHeight 最大图像范围高度
     * @param framebufferWidth 当前窗口帧缓冲区宽度
     * @param framebufferHeight 当前窗口帧缓冲区高度
     * @return 正夹紧范围，或当表面的范围为零时为 {@code null}
     */
    static Extent resolveExtent(
            int currentWidth,
            int currentHeight,
            int minWidth,
            int minHeight,
            int maxWidth,
            int maxHeight,
            int framebufferWidth,
            int framebufferHeight) {
        if (currentWidth > 0 && currentHeight > 0) {
            return new Extent(currentWidth, currentHeight);
        }
        if (currentWidth == 0 || currentHeight == 0) {
            return null;
        }
        if (framebufferWidth <= 0 || framebufferHeight <= 0) {
            return null;
        }
        int width = Math.max(minWidth, Math.min(maxWidth, framebufferWidth));
        int height = Math.max(minHeight, Math.min(maxHeight, framebufferHeight));
        if (width <= 0 || height <= 0) {
            return null;
        }
        return new Extent(width, height);
    }

    /** 当在获取下一个图像之前必须重新创建交换链时，则为 true。 */
    static boolean needsRecreation(
            long swapchain,
            boolean recreateRequested,
            int windowWidth,
            int windowHeight,
            int swapchainWidth,
            int swapchainHeight) {
        return swapchain == 0L
                || recreateRequested
                || windowWidth != swapchainWidth
                || windowHeight != swapchainHeight;
    }
}
