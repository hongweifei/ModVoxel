package dev.modvoxel.desktop.client;

import dev.modvoxel.client.ui.UiSettings;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * GLFW 窗口几何形状和内容比例缓存：帧缓冲区/窗口大小、HiDPI 比例、最大化状态以及离开全屏时恢复的窗口边界。通过 GLFW 回调和定期指标刷新回退进行更新。
 */
final class WindowMetrics {

    private int framebufferWidth;
    private int framebufferHeight;
    private int windowWidth;
    private int windowHeight;
    private float contentScaleX = 1.0f;
    private float contentScaleY = 1.0f;
    private boolean maximized;
    private int windowedX;
    private int windowedY;
    private int windowedWidth;
    private int windowedHeight;

    WindowMetrics(int framebufferWidth, int framebufferHeight, int windowWidth, int windowHeight) {
        this.framebufferWidth = framebufferWidth;
        this.framebufferHeight = framebufferHeight;
        this.windowWidth = Math.max(1, windowWidth);
        this.windowHeight = Math.max(1, windowHeight);
        this.windowedWidth = this.windowWidth;
        this.windowedHeight = this.windowHeight;
    }

    int framebufferWidth() {
        return framebufferWidth;
    }

    int framebufferHeight() {
        return framebufferHeight;
    }

    int windowWidth() {
        return windowWidth;
    }

    int windowHeight() {
        return windowHeight;
    }

    float contentScaleX() {
        return contentScaleX;
    }

    float contentScaleY() {
        return contentScaleY;
    }

    float contentScale() {
        return Math.max(contentScaleX, contentScaleY);
    }

    boolean isMaximized() {
        return maximized;
    }

    int windowedX() {
        return windowedX;
    }

    int windowedY() {
        return windowedY;
    }

    int windowedWidth() {
        return windowedWidth;
    }

    int windowedHeight() {
        return windowedHeight;
    }

    void onFramebufferSize(int width, int height) {
        framebufferWidth = Math.max(0, width);
        framebufferHeight = Math.max(0, height);
    }

    void onWindowSize(int width, int height, UiSettings.WindowMode mode) {
        if (width <= 0 || height <= 0) {
            return;
        }
        windowWidth = width;
        windowHeight = height;
        if (mode == UiSettings.WindowMode.WINDOWED && !maximized) {
            windowedWidth = width;
            windowedHeight = height;
        }
    }

    void onContentScale(float scaleX, float scaleY) {
        if (Float.isFinite(scaleX) && scaleX > 0.0f) {
            contentScaleX = scaleX;
        }
        if (Float.isFinite(scaleY) && scaleY > 0.0f) {
            contentScaleY = scaleY;
        }
    }

    void onMaximized(boolean maximized) {
        this.maximized = maximized;
    }

    void onWindowPos(int x, int y, UiSettings.WindowMode mode) {
        if (mode == UiSettings.WindowMode.WINDOWED && !maximized) {
            windowedX = x;
            windowedY = y;
        }
    }

    void setWindowedSize(int width, int height) {
        windowedWidth = width;
        windowedHeight = height;
    }

    void setWindowedPosition(int x, int y) {
        windowedX = x;
        windowedY = y;
    }

    void queryWindowedPosition(long handle) {
        if (handle == 0L) {
            return;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer x = stack.mallocInt(1);
            IntBuffer y = stack.mallocInt(1);
            GLFW.glfwGetWindowPos(handle, x, y);
            windowedX = x.get(0);
            windowedY = y.get(0);
        }
    }

    void saveWindowedBounds(long handle) {
        queryWindowedPosition(handle);
        if (windowWidth > 0 && windowHeight > 0) {
            windowedWidth = windowWidth;
            windowedHeight = windowHeight;
        }
    }

    /** 轮询帧缓冲区/窗口/内容规模指标并报告是否有任何更改。 */
    boolean refresh(long handle, UiSettings.WindowMode mode) {
        int oldFramebufferWidth = framebufferWidth;
        int oldFramebufferHeight = framebufferHeight;
        int oldWindowWidth = windowWidth;
        int oldWindowHeight = windowHeight;
        float oldScaleX = contentScaleX;
        float oldScaleY = contentScaleY;
        if (handle != 0L) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer w = stack.mallocInt(1);
                IntBuffer h = stack.mallocInt(1);
                GLFW.glfwGetFramebufferSize(handle, w, h);
                framebufferWidth = Math.max(0, w.get(0));
                framebufferHeight = Math.max(0, h.get(0));
                IntBuffer ww = stack.mallocInt(1);
                IntBuffer wh = stack.mallocInt(1);
                GLFW.glfwGetWindowSize(handle, ww, wh);
                int width = ww.get(0);
                int height = wh.get(0);
                if (width > 0) {
                    windowWidth = width;
                    if (mode == UiSettings.WindowMode.WINDOWED && !maximized) {
                        windowedWidth = width;
                    }
                }
                if (height > 0) {
                    windowHeight = height;
                    if (mode == UiSettings.WindowMode.WINDOWED && !maximized) {
                        windowedHeight = height;
                    }
                }
                FloatBuffer sx = stack.mallocFloat(1);
                FloatBuffer sy = stack.mallocFloat(1);
                GLFW.glfwGetWindowContentScale(handle, sx, sy);
                float scaleX = sx.get(0);
                float scaleY = sy.get(0);
                if (Float.isFinite(scaleX) && scaleX > 0.0f) {
                    contentScaleX = scaleX;
                }
                if (Float.isFinite(scaleY) && scaleY > 0.0f) {
                    contentScaleY = scaleY;
                }
            }
        }
        maximized = handle != 0L && GLFW.glfwGetWindowAttrib(handle, GLFW.GLFW_MAXIMIZED) != 0;
        return oldFramebufferWidth != framebufferWidth
                || oldFramebufferHeight != framebufferHeight
                || oldWindowWidth != windowWidth || oldWindowHeight != windowHeight
                || Math.abs(oldScaleX - contentScaleX) > 1.0e-4f
                || Math.abs(oldScaleY - contentScaleY) > 1.0e-4f;
    }
}
