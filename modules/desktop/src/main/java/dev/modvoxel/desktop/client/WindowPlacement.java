package dev.modvoxel.desktop.client;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

/**
 * 主显示器工作区域的可见区域放置助手。纯位置数学与 GLFW 查询分开，因此可以在不创建真实窗口的情况下测试启动居中和离屏恢复夹紧。
 */
final class WindowPlacement {

    private WindowPlacement() {
    }

    /**
     * 将主监视器工作区域返回为 {@code {x, y, width, height}}，当工作区域查询不可用时返回到完整视频模式，或者当没有监视器可用时返回 {@code {0, 0, 0, 0}}。
     */
    static int[] primaryWorkArea() {
        long monitor = GLFW.glfwGetPrimaryMonitor();
        if (monitor == 0L) {
            return new int[] {0, 0, 0, 0};
        }
        int[] x = new int[1];
        int[] y = new int[1];
        int[] width = new int[1];
        int[] height = new int[1];
        GLFW.glfwGetMonitorWorkarea(monitor, x, y, width, height);
        if (width[0] > 0 && height[0] > 0) {
            return new int[] {x[0], y[0], width[0], height[0]};
        }
        GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);
        if (mode == null) {
            return new int[] {0, 0, 0, 0};
        }
        GLFW.glfwGetMonitorPos(monitor, x, y);
        return new int[] {x[0], y[0], mode.width(), mode.height()};
    }

    /**
     * 将窗口置于工作区域的中心。大于工作区域的窗口被固定到工作区域原点，因此它们的标题栏仍然可以访问。
     */
    static int[] centerInWorkArea(int windowWidth, int windowHeight,
            int workX, int workY, int workWidth, int workHeight) {
        if (workWidth <= 0 || workHeight <= 0) {
            return new int[] {workX, workY};
        }
        int width = Math.max(1, windowWidth);
        int height = Math.max(1, windowHeight);
        int x = workX + Math.max(0, (workWidth - width) / 2);
        int y = workY + Math.max(0, (workHeight - height) / 2);
        return new int[] {x, y};
    }

    /**
     * 固定窗口位置，使其保持在工作区域内。大于工作区域的窗口被固定到工作区域原点；零大小的工作区域使位置保持不变。
     */
    static int[] clampToWorkArea(int x, int y, int windowWidth, int windowHeight,
            int workX, int workY, int workWidth, int workHeight) {
        if (workWidth <= 0 || workHeight <= 0) {
            return new int[] {x, y};
        }
        int width = Math.max(1, windowWidth);
        int height = Math.max(1, windowHeight);
        int maxX = workX + Math.max(0, workWidth - width);
        int maxY = workY + Math.max(0, workHeight - height);
        int clampedX = Math.max(workX, Math.min(maxX, x));
        int clampedY = Math.max(workY, Math.min(maxY, y));
        return new int[] {clampedX, clampedY};
    }
}
