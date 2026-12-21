package dev.modvoxel.desktop.input;

/**
 * 对 IME 候选窗口矩形进行重复数据删除，并将帧缓冲区像素坐标转换为窗口内容区域坐标（GLFW 的 {@code glfwSetPreeditCursorRectangle} 需要窗口坐标，这与 HiDPI 显示器上的帧缓冲区像素不同）。
 *
 * <p>陈旧或退化的矩形将被忽略，并且重复的相同矩形不会产生另一个本机调用，因此每次帧刷新是无害的。</p>
 */
public final class PreeditCursorTracker {

    private boolean valid;
    private int x;
    private int y;
    private int width;
    private int height;
    private int updates;

    /**
     * 记录窗口坐标中的候选矩形。仅当应进行本机 {@code glfwSetPreeditCursorRectangle} 调用（有效和更改）时才返回 true。
     */
    public boolean update(int candidateX, int candidateY, int candidateWidth, int candidateHeight) {
        if (candidateWidth <= 0 || candidateHeight <= 0) {
            return false;
        }
        int clampedX = Math.max(0, candidateX);
        int clampedY = Math.max(0, candidateY);
        if (valid && clampedX == x && clampedY == y
                && candidateWidth == width && candidateHeight == height) {
            return false;
        }
        this.x = clampedX;
        this.y = clampedY;
        this.width = candidateWidth;
        this.height = candidateHeight;
        this.valid = true;
        this.updates++;
        return true;
    }

    /** 忘记最后一个矩形，因此始终发送下一个有效更新（字段切换/关闭）。 */
    public void reset() {
        valid = false;
        x = 0;
        y = 0;
        width = 0;
        height = 0;
    }

    public boolean valid() {
        return valid;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** 自构建以来接受（更改）的矩形数量。 */
    public int updates() {
        return updates;
    }

    /**
     * 将帧缓冲区空间矩形转换为非负窗口内容区域坐标。当任何大小为非正数时，返回 {@code null}。
     */
    public static int[] fromFramebuffer(
            int fbX, int fbY, int fbWidth, int fbHeight,
            int framebufferPixelWidth, int framebufferPixelHeight,
            int windowWidth, int windowHeight) {
        if (fbWidth <= 0 || fbHeight <= 0 || framebufferPixelWidth <= 0 || framebufferPixelHeight <= 0
                || windowWidth <= 0 || windowHeight <= 0) {
            return null;
        }
        double scaleX = windowWidth / (double) framebufferPixelWidth;
        double scaleY = windowHeight / (double) framebufferPixelHeight;
        int wx = (int) Math.round(fbX * scaleX);
        int wy = (int) Math.round(fbY * scaleY);
        int ww = Math.max(1, (int) Math.round(fbWidth * scaleX));
        int wh = Math.max(1, (int) Math.round(fbHeight * scaleY));
        wx = Math.max(0, Math.min(windowWidth - 1, wx));
        wy = Math.max(0, Math.min(windowHeight - 1, wy));
        return new int[] {wx, wy, ww, wh};
    }
}
