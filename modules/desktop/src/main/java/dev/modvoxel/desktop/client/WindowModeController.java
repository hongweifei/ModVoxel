package dev.modvoxel.desktop.client;

import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiWindowCapabilities;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

/**
 * 应用实时窗口模式/分辨率更改（窗口、无边框全屏、独占全屏）并计算设置 &gt; 视频的显示器功能。
 */
final class WindowModeController {

    private final ClientWindow window;

    WindowModeController(ClientWindow window) {
        this.window = window;
    }

    /** 设置 &gt; 视频选项和禁用原因的主要显示器信息。 */
    UiWindowCapabilities windowCapabilities() {
        long monitor = GLFW.glfwGetPrimaryMonitor();
        GLFWVidMode mode = monitor == 0L ? null : GLFW.glfwGetVideoMode(monitor);
        if (monitor == 0L || mode == null) {
            return new UiWindowCapabilities(0, 0, false, false, false,
                    "No monitor video mode is available");
        }
        return new UiWindowCapabilities(mode.width(), mode.height(), true, true, true, "");
    }

    /** 调整窗口大小；全屏模式首先退出到窗口模式。 */
    ClientWindow.WindowChangeResult setWindowSize(int width, int height) {
        if (window.closed || window.handle == 0L) {
            return ClientWindow.WindowChangeResult.error("Window is closed");
        }
        if (width < 1 || height < 1) {
            return ClientWindow.WindowChangeResult.error("Window dimensions must be positive");
        }
        if (window.windowMode != UiSettings.WindowMode.WINDOWED) {
            return applyWindowMode(UiSettings.WindowMode.WINDOWED, width, height);
        }
        try {
            window.metrics.setWindowedSize(width, height);
            GLFW.glfwSetWindowSize(window.handle, width, height);
            clampWindowPosition(width, height);
            window.refreshMetrics(false);
            window.notifyResize();
            return ClientWindow.WindowChangeResult.ok();
        } catch (RuntimeException failure) {
            return ClientWindow.WindowChangeResult.error(failure.getMessage() == null
                    ? "Could not resize window" : failure.getMessage());
        }
    }

    /** 实时应用窗口、无边框全屏或独占全屏模式。 */
    ClientWindow.WindowChangeResult applyWindowMode(UiSettings.WindowMode mode, int requestedWidth,
            int requestedHeight) {
        if (window.closed || window.handle == 0L) {
            return ClientWindow.WindowChangeResult.error("Window is closed");
        }
        UiSettings.WindowMode target = mode == null ? UiSettings.WindowMode.WINDOWED : mode;
        try {
            switch (target) {
                case WINDOWED -> {
                    int width = requestedWidth > 0 ? requestedWidth
                            : (window.metrics.windowedWidth() > 0 ? window.metrics.windowedWidth()
                                    : Math.max(1, window.metrics.windowWidth()));
                    int height = requestedHeight > 0 ? requestedHeight
                            : (window.metrics.windowedHeight() > 0 ? window.metrics.windowedHeight()
                                    : Math.max(1, window.metrics.windowHeight()));
                    int[] area = WindowPlacement.primaryWorkArea();
                    int[] position = WindowPlacement.clampToWorkArea(
                            window.metrics.windowedX(), window.metrics.windowedY(), width, height,
                            area[0], area[1], area[2], area[3]);
                    if (window.windowMode != UiSettings.WindowMode.WINDOWED) {
                        GLFW.glfwSetWindowAttrib(window.handle, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
                        GLFW.glfwSetWindowMonitor(window.handle, 0L,
                                position[0], position[1], width, height, 0);
                    } else {
                        if (width != window.metrics.windowWidth()
                                || height != window.metrics.windowHeight()) {
                            GLFW.glfwSetWindowSize(window.handle, width, height);
                        }
                        if (position[0] != window.metrics.windowedX()
                                || position[1] != window.metrics.windowedY()) {
                            GLFW.glfwSetWindowPos(window.handle, position[0], position[1]);
                        }
                    }
                    window.windowMode = UiSettings.WindowMode.WINDOWED;
                    window.metrics.setWindowedSize(width, height);
                    window.metrics.setWindowedPosition(position[0], position[1]);
                }
                case BORDERLESS -> {
                    long monitor = GLFW.glfwGetPrimaryMonitor();
                    GLFWVidMode video = monitor == 0L ? null : GLFW.glfwGetVideoMode(monitor);
                    if (monitor == 0L || video == null) {
                        return ClientWindow.WindowChangeResult.error(
                                "No monitor is available for borderless fullscreen");
                    }
                    if (window.windowMode == UiSettings.WindowMode.WINDOWED) {
                        window.metrics.saveWindowedBounds(window.handle);
                    }
                    int[] monitorX = new int[1];
                    int[] monitorY = new int[1];
                    GLFW.glfwGetMonitorPos(monitor, monitorX, monitorY);
                    GLFW.glfwSetWindowAttrib(window.handle, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
                    GLFW.glfwSetWindowMonitor(window.handle, 0L, monitorX[0], monitorY[0],
                            video.width(), video.height(), 0);
                    GLFW.glfwSetWindowSize(window.handle, video.width(), video.height());
                    window.windowMode = UiSettings.WindowMode.BORDERLESS;
                }
                case FULLSCREEN -> {
                    long monitor = GLFW.glfwGetPrimaryMonitor();
                    GLFWVidMode video = monitor == 0L ? null : GLFW.glfwGetVideoMode(monitor);
                    if (monitor == 0L || video == null) {
                        return ClientWindow.WindowChangeResult.error(
                                "No monitor video mode is available for fullscreen");
                    }
                    if (window.windowMode == UiSettings.WindowMode.WINDOWED) {
                        window.metrics.saveWindowedBounds(window.handle);
                    }
                    GLFWVidMode chosen = chooseVideoMode(monitor, requestedWidth, requestedHeight, video);
                    GLFW.glfwSetWindowAttrib(window.handle, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
                    GLFW.glfwSetWindowMonitor(window.handle, monitor, 0, 0, chosen.width(), chosen.height(),
                            chosen.refreshRate());
                    window.windowMode = UiSettings.WindowMode.FULLSCREEN;
                }
                default -> {
                }
            }
            window.refreshMetrics(false);
            window.notifyResize();
            return ClientWindow.WindowChangeResult.ok();
        } catch (RuntimeException failure) {
            window.refreshMetrics(false);
            return ClientWindow.WindowChangeResult.error(failure.getMessage() == null
                    ? "Could not change window mode" : failure.getMessage());
        }
    }

    private void clampWindowPosition(int width, int height) {
        int[] area = WindowPlacement.primaryWorkArea();
        int[] position = WindowPlacement.clampToWorkArea(
                window.metrics.windowedX(), window.metrics.windowedY(), width, height,
                area[0], area[1], area[2], area[3]);
        if (position[0] != window.metrics.windowedX() || position[1] != window.metrics.windowedY()) {
            GLFW.glfwSetWindowPos(window.handle, position[0], position[1]);
            window.metrics.setWindowedPosition(position[0], position[1]);
        }
    }

    /** F11 快捷键：在窗口模式和首选全屏模式之间切换。 */
    ClientWindow.WindowChangeResult toggleFullscreen(int windowedResolutionWidth,
            int windowedResolutionHeight) {
        if (window.windowMode != UiSettings.WindowMode.WINDOWED) {
            return applyWindowMode(UiSettings.WindowMode.WINDOWED,
                    windowedResolutionWidth, windowedResolutionHeight);
        }
        UiWindowCapabilities caps = windowCapabilities();
        if (!caps.fullscreenSupported()) {
            return ClientWindow.WindowChangeResult.error(caps.unavailableReason().isEmpty()
                    ? "Fullscreen is unavailable" : caps.unavailableReason());
        }
        return applyWindowMode(UiSettings.WindowMode.FULLSCREEN,
                windowedResolutionWidth, windowedResolutionHeight);
    }

    private static GLFWVidMode chooseVideoMode(long monitor, int requestedWidth, int requestedHeight,
            GLFWVidMode fallback) {
        if (requestedWidth <= 0 || requestedHeight <= 0) {
            return fallback;
        }
        GLFWVidMode.Buffer modes = GLFW.glfwGetVideoModes(monitor);
        if (modes == null || modes.capacity() == 0) {
            return fallback;
        }
        GLFWVidMode best = fallback;
        long bestScore = Long.MAX_VALUE;
        for (int index = 0; index < modes.capacity(); index++) {
            GLFWVidMode candidate = modes.get(index);
            long dx = Math.abs((long) candidate.width() - requestedWidth);
            long dy = Math.abs((long) candidate.height() - requestedHeight);
            long score = dx * 1000L + dy + (candidate.refreshRate() == fallback.refreshRate() ? 0 : 1);
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }
}
