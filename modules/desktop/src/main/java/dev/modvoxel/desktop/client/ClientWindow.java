package dev.modvoxel.desktop.client;

import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiWindowCapabilities;
import dev.modvoxel.desktop.input.InputState;
import dev.modvoxel.render.RenderException;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFWCursorPosCallbackI;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWFramebufferSizeCallbackI;
import org.lwjgl.glfw.GLFWKeyCallbackI;
import org.lwjgl.glfw.GLFWMouseButtonCallbackI;
import org.lwjgl.glfw.GLFWScrollCallbackI;
import org.lwjgl.glfw.GLFWWindowContentScaleCallbackI;
import org.lwjgl.glfw.GLFWWindowMaximizeCallbackI;
import org.lwjgl.glfw.GLFWWindowPosCallbackI;
import org.lwjgl.glfw.GLFWWindowSizeCallbackI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;

import static org.lwjgl.glfw.GLFW.GLFW_CLIENT_API;
import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_CREATION_API;
import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_VERSION_MAJOR;
import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_VERSION_MINOR;
import static org.lwjgl.glfw.GLFW.GLFW_CURSOR;
import static org.lwjgl.glfw.GLFW.GLFW_CURSOR_DISABLED;
import static org.lwjgl.glfw.GLFW.GLFW_CURSOR_NORMAL;
import static org.lwjgl.glfw.GLFW.GLFW_EGL_CONTEXT_API;
import static org.lwjgl.glfw.GLFW.GLFW_FALSE;
import static org.lwjgl.glfw.GLFW.GLFW_FOCUSED;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_API;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_CORE_PROFILE;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_ES_API;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_FORWARD_COMPAT;
import static org.lwjgl.glfw.GLFW.GLFW_OPENGL_PROFILE;
import static org.lwjgl.glfw.GLFW.GLFW_NO_API;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;
import static org.lwjgl.glfw.GLFW.GLFW_RAW_MOUSE_MOTION;
import static org.lwjgl.glfw.GLFW.GLFW_RELEASE;
import static org.lwjgl.glfw.GLFW.GLFW_REPEAT;
import static org.lwjgl.glfw.GLFW.GLFW_RESIZABLE;
import static org.lwjgl.glfw.GLFW.GLFW_TRUE;
import static org.lwjgl.glfw.GLFW.GLFW_VISIBLE;
import static org.lwjgl.glfw.GLFW.glfwCreateWindow;
import static org.lwjgl.glfw.GLFW.glfwDefaultWindowHints;
import static org.lwjgl.glfw.GLFW.glfwDestroyWindow;
import static org.lwjgl.glfw.GLFW.glfwGetClipboardString;
import static org.lwjgl.glfw.GLFW.glfwGetError;
import static org.lwjgl.glfw.GLFW.glfwFocusWindow;
import static org.lwjgl.glfw.GLFW.glfwGetFramebufferSize;
import static org.lwjgl.glfw.GLFW.glfwGetKey;
import static org.lwjgl.glfw.GLFW.glfwGetWindowAttrib;
import static org.lwjgl.glfw.GLFW.glfwGetWindowSize;
import static org.lwjgl.glfw.GLFW.glfwInit;
import static org.lwjgl.glfw.GLFW.glfwMakeContextCurrent;
import static org.lwjgl.glfw.GLFW.glfwPollEvents;
import static org.lwjgl.glfw.GLFW.glfwRawMouseMotionSupported;
import static org.lwjgl.glfw.GLFW.glfwRequestWindowAttention;
import static org.lwjgl.glfw.GLFW.glfwSetClipboardString;
import static org.lwjgl.glfw.GLFW.glfwSetCursorPosCallback;
import static org.lwjgl.glfw.GLFW.glfwSetInputMode;
import static org.lwjgl.glfw.GLFW.glfwSetKeyCallback;
import static org.lwjgl.glfw.GLFW.glfwSetMouseButtonCallback;
import static org.lwjgl.glfw.GLFW.glfwSetScrollCallback;
import static org.lwjgl.glfw.GLFW.glfwSetFramebufferSizeCallback;
import static org.lwjgl.glfw.GLFW.glfwSetWindowContentScaleCallback;
import static org.lwjgl.glfw.GLFW.glfwSetWindowMaximizeCallback;
import static org.lwjgl.glfw.GLFW.glfwSetWindowPos;
import static org.lwjgl.glfw.GLFW.glfwSetWindowPosCallback;
import static org.lwjgl.glfw.GLFW.glfwSetWindowShouldClose;
import static org.lwjgl.glfw.GLFW.glfwSetWindowSizeCallback;
import static org.lwjgl.glfw.GLFW.glfwShowWindow;
import static org.lwjgl.glfw.GLFW.glfwSwapBuffers;
import static org.lwjgl.glfw.GLFW.glfwSwapInterval;
import static org.lwjgl.glfw.GLFW.glfwTerminate;
import static org.lwjgl.glfw.GLFW.glfwWindowHint;
import static org.lwjgl.glfw.GLFW.glfwWindowShouldClose;

/**
 * GLFW 窗口和输入主机。OpenGL 和 OpenGL ES 窗口拥有一个上下文；Vulkan 窗口是在没有客户端 API 的情况下创建的，因此 Vulkan 后端可以创建自己的表面。
 *
 * <p><b>IME 所有权：</b> GLFW 3.5+ 创建窗口时默认启用 {@code GLFW_IME}。ModVoxel 在创建窗口时显式禁用它，并且仅在文本字段拥有键盘焦点并且窗口获得焦点时才启用它（{@link #syncTextInputFocus(boolean)}）。游戏键（包括
 * Windows IME 用于切换中文/英文输入的 Shift）永远不会触及 IME 模式，因此正常的游戏玩法永远不会被组合候选窗口拦截。</p>
 */
public final class ClientWindow implements AutoCloseable {

    private static int liveWindows;
    private static boolean glfwInitialized;
    private static GLFWErrorCallback errorCallback;

    final long handle;
    final WindowMetrics metrics;
    final WindowModeController modeController;
    private final InputState input = new InputState();
    private final GlfwImeBinding ime;
    private final StartupActivation startupActivation;
    // LWJGL 3.4.3 将函数回调作为本机上行调用传递；对每一个都保持强有力的参考
    // lambda 用于窗口的生命周期，因此 GC 无法收集它，而 GLFW 仍然使用它。
    private GLFWKeyCallbackI keyCallback;
    private GLFWMouseButtonCallbackI mouseButtonCallback;
    private GLFWCursorPosCallbackI cursorPosCallback;
    private GLFWScrollCallbackI scrollCallback;
    private GLFWFramebufferSizeCallbackI framebufferSizeCallback;
    private GLFWWindowSizeCallbackI windowSizeCallback;
    private GLFWWindowContentScaleCallbackI contentScaleCallback;
    private GLFWWindowMaximizeCallbackI maximizeCallback;
    private GLFWWindowPosCallbackI windowPosCallback;
    private Runnable resizeListener;
    UiSettings.WindowMode windowMode = UiSettings.WindowMode.WINDOWED;
    private int metricRefreshCountdown;
    boolean closed;

    /** 实时窗口模式/分辨率更改请求的结果。 */
    public record WindowChangeResult(boolean success, String message) {
        public WindowChangeResult {
            message = message == null ? "" : message;
        }

        public static WindowChangeResult ok() {
            return new WindowChangeResult(true, "");
        }

        public static WindowChangeResult error(String message) {
            return new WindowChangeResult(false, message);
        }
    }

    private ClientWindow(long handle, int framebufferWidth, int framebufferHeight,
            int windowWidth, int windowHeight) {
        this.handle = handle;
        this.metrics = new WindowMetrics(framebufferWidth, framebufferHeight, windowWidth, windowHeight);
        this.modeController = new WindowModeController(this);
        this.ime = new GlfwImeBinding(this, input);
        this.startupActivation = new StartupActivation(new StartupWindowOps());
        metrics.queryWindowedPosition(handle);
        refreshMetrics(false);
        placeStartupWindow();
        installCallbacks();
    }

    public static ClientWindow createOpenGl(String title, int width, int height) {
        ensureGlfw();
        try {
            glfwDefaultWindowHints();
            glfwWindowHint(GLFW_CLIENT_API, GLFW_OPENGL_API);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
            glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE);
            glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);
            glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
            ClientWindow window = create(title, width, height, "OpenGL 3.3 core");
            glfwMakeContextCurrent(window.handle);
            glfwSwapInterval(1);
            return window;
        } catch (RenderException failure) {
            releaseGlfwIfUnused();
            throw failure;
        }
    }

    public static ClientWindow createOpenGlEs(String title, int width, int height) {
        ensureGlfw();
        try {
            glfwDefaultWindowHints();
            glfwWindowHint(GLFW_CLIENT_API, GLFW_OPENGL_ES_API);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 0);
            glfwWindowHint(GLFW_CONTEXT_CREATION_API, GLFW_EGL_CONTEXT_API);
            glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);
            glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
            ClientWindow window = create(title, width, height, "OpenGL ES 3.0 via EGL");
            glfwMakeContextCurrent(window.handle);
            glfwSwapInterval(1);
            return window;
        } catch (RenderException failure) {
            releaseGlfwIfUnused();
            throw failure;
        }
    }

    public static ClientWindow createVulkan(String title, int width, int height) {
        ensureGlfw();
        try {
            glfwDefaultWindowHints();
            glfwWindowHint(GLFW_CLIENT_API, GLFW_NO_API);
            glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);
            glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
            return create(title, width, height, "Vulkan");
        } catch (RenderException failure) {
            releaseGlfwIfUnused();
            throw failure;
        }
    }

    private static synchronized void ensureGlfw() {
        if (glfwInitialized) {
            return;
        }
        if (errorCallback == null) {
            errorCallback = GLFWErrorCallback.createPrint(System.err);
        }
        errorCallback.set();
        if (!glfwInit()) {
            String error = lastGlfwError();
            releaseGlfwIfUnused();
            throw new RenderException("GLFW initialization failed: " + error);
        }
        glfwInitialized = true;
    }

    private static synchronized void releaseGlfwIfUnused() {
        if (glfwInitialized && liveWindows == 0) {
            glfwTerminate();
            glfwInitialized = false;
        }
    }

    private static ClientWindow create(String title, int width, int height, String label) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Window title must not be blank");
        }
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("Window dimensions must be positive, got " + width + "x" + height);
        }
        long handle = glfwCreateWindow(width, height, title, 0L, 0L);
        if (handle == 0L) {
            throw new RenderException("GLFW " + label + " window creation failed: " + lastGlfwError());
        }
        liveWindows++;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            glfwGetFramebufferSize(handle, w, h);
            int fbWidth = Math.max(1, w.get(0));
            int fbHeight = Math.max(1, h.get(0));
            IntBuffer ww = stack.mallocInt(1);
            IntBuffer wh = stack.mallocInt(1);
            glfwGetWindowSize(handle, ww, wh);
            int initialWindowWidth = Math.max(1, ww.get(0) > 0 ? ww.get(0) : width);
            int initialWindowHeight = Math.max(1, wh.get(0) > 0 ? wh.get(0) : height);
            return new ClientWindow(handle, fbWidth, fbHeight, initialWindowWidth, initialWindowHeight);
        } catch (RuntimeException | Error failure) {
            glfwDestroyWindow(handle);
            liveWindows--;
            throw failure;
        }
    }

    private void installCallbacks() {
        keyCallback = (window, key, scancode, action, mods) -> {
            if (action == GLFW_PRESS || action == GLFW_RELEASE || action == GLFW_REPEAT) {
                input.onKey(key, action);
            }
        };
        glfwSetKeyCallback(handle, keyCallback);
        mouseButtonCallback = (window, button, action, mods) -> input.onMouseButton(button, action);
        glfwSetMouseButtonCallback(handle, mouseButtonCallback);
        cursorPosCallback = (window, x, y) -> {
            if (metrics.windowWidth() <= 0 || metrics.framebufferWidth() <= 0) {
                refreshMetrics(false);
            }
            double scaleX = metrics.windowWidth() > 0
                    ? metrics.framebufferWidth() / (double) metrics.windowWidth() : 1.0;
            double scaleY = metrics.windowHeight() > 0
                    ? metrics.framebufferHeight() / (double) metrics.windowHeight() : 1.0;
            input.onCursorPos(x * scaleX, y * scaleY);
        };
        glfwSetCursorPosCallback(handle, cursorPosCallback);
        scrollCallback = (window, xOffset, yOffset) -> input.onScroll(yOffset);
        glfwSetScrollCallback(handle, scrollCallback);
        ime.installCallbacks();

        framebufferSizeCallback = (window, width, height) -> {
            if (closed) {
                return;
            }
            metrics.onFramebufferSize(width, height);
            notifyResize();
        };
        glfwSetFramebufferSizeCallback(handle, framebufferSizeCallback);
        windowSizeCallback = (window, width, height) -> {
            if (closed || width <= 0 || height <= 0) {
                return;
            }
            metrics.onWindowSize(width, height, windowMode);
            notifyResize();
        };
        glfwSetWindowSizeCallback(handle, windowSizeCallback);
        contentScaleCallback = (window, xScale, yScale) -> {
            if (closed) {
                return;
            }
            metrics.onContentScale(xScale, yScale);
            notifyResize();
        };
        glfwSetWindowContentScaleCallback(handle, contentScaleCallback);
        maximizeCallback = (window, isMaximized) -> {
            if (closed) {
                return;
            }
            metrics.onMaximized(isMaximized);
            notifyResize();
        };
        glfwSetWindowMaximizeCallback(handle, maximizeCallback);
        windowPosCallback = (window, x, y) -> {
            if (closed) {
                return;
            }
            metrics.onWindowPos(x, y, windowMode);
        };
        glfwSetWindowPosCallback(handle, windowPosCallback);

        ime.initializeMode();
        captureCursor(false);
    }

    /**
     * 显示隐藏的启动窗口，将其置于可见的主监视器工作区域的中心并请求焦点一次。渲染设备/表面和 UI 初始化后可以安全调用。
     */
    public void requestStartupActivation() {
        if (closed) {
            return;
        }
        placeStartupWindow();
        startupActivation.activate();
    }

    /**
     * 在第一个帧出现后调用一次：如果窗口仍然未获得焦点（例如，因为 Windows 拒绝了初始前台请求），则再次请求焦点和用户注意。以后帧不再重复这个。
     */
    public void confirmFirstFramePresented() {
        if (!closed) {
            startupActivation.confirmPresented();
        }
    }

    private void placeStartupWindow() {
        if (closed || windowMode != UiSettings.WindowMode.WINDOWED) {
            return;
        }
        int[] area = WindowPlacement.primaryWorkArea();
        if (area[2] <= 0 || area[3] <= 0) {
            return;
        }
        int[] position = WindowPlacement.centerInWorkArea(
                metrics.windowWidth(), metrics.windowHeight(),
                area[0], area[1], area[2], area[3]);
        glfwSetWindowPos(handle, position[0], position[1]);
        metrics.setWindowedPosition(position[0], position[1]);
    }

    private final class StartupWindowOps implements StartupActivation.WindowOps {
        @Override
        public void show() {
            if (!closed) {
                glfwShowWindow(handle);
            }
        }

        @Override
        public void focus() {
            if (!closed) {
                glfwFocusWindow(handle);
            }
        }

        @Override
        public void requestAttention() {
            if (!closed) {
                glfwRequestWindowAttention(handle);
            }
        }

        @Override
        public boolean isFocused() {
            return !closed && glfwGetWindowAttrib(handle, GLFW_FOCUSED) != 0;
        }
    }

    private static String lastGlfwError() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer description = stack.mallocPointer(1);
            int code = glfwGetError(description);
            if (code == 0) {
                return "no GLFW error code";
            }
            long address = description.get(0);
            String text = address == 0L ? "" : MemoryUtil.memUTF8(address);
            return "GLFW error 0x" + Integer.toHexString(code) + (text.isEmpty() ? "" : ": " + text);
        }
    }

    public long handle() {
        return handle;
    }

    public InputState input() {
        return input;
    }

    public int windowWidth() {
        return metrics.windowWidth();
    }

    public int windowHeight() {
        return metrics.windowHeight();
    }

    /** 启用或禁用标准输出（{@code --ime-debug}）上的详细 IME 诊断。 */
    public void setImeDebug(boolean enabled) {
        ime.setDebug(enabled);
    }

    public boolean isImeDebug() {
        return ime.isDebug();
    }

    /**
     * 幂等地记录文本字段是否拥有输入焦点并应用有效的 {@code GLFW_IME} 模式（仅在请求且窗口获得焦点时启用）。游戏调用者总是通过 {@code false}；Shift 和其他游戏键从来不会调用此键。
     *
     * @return true 当有效 GLFW_IME 模式改变时
     */
    public boolean syncTextInputFocus(boolean textFieldFocused) {
        return ime.syncTextInputFocus(textFieldFocused);
    }

    /** 当前启用 GLFW_IME 时为真（文本字段聚焦和窗口聚焦）。 */
    public boolean isTextInputActive() {
        return ime.isTextInputActive();
    }

    /** 当文本字段请求输入焦点（独立于窗口焦点）时为 true。 */
    public boolean isTextInputRequested() {
        return ime.isTextInputRequested();
    }

    /** 重置活动的 IME 组合（退出/取消/字段开关）。 */
    public void resetPreedit() {
        ime.resetPreedit();
    }

    /** 设置窗口内容区域坐标中的 IME 候选锚点（去重/钳位）。 */
    public void setPreeditCursorRectangle(int x, int y, int width, int height) {
        ime.setPreeditCursorRectangle(x, y, width, height);
    }

    /**
     * 从帧缓冲区像素设置候选锚点，将 HiDPI 帧缓冲区坐标转换为窗口内容区域坐标。重复的相同矩形不会调用 GLFW。
     */
    public void setPreeditCursorRectangleFramebuffer(int x, int y, int width, int height) {
        ime.setPreeditCursorRectangleFramebuffer(x, y, width, height);
    }

    /** 忘记最后一个候选矩形，因此始终发送下一个更新（字段切换/关闭）。 */
    public void resetPreeditCursorRectangle() {
        ime.resetPreeditCursorRectangle();
    }

    public String getClipboardText() {
        if (closed) {
            return "";
        }
        String text = glfwGetClipboardString(handle);
        return text == null ? "" : text;
    }

    public void setClipboardText(String text) {
        if (!closed) {
            glfwSetClipboardString(handle, text == null ? "" : text);
        }
    }

    public boolean isCaptured() {
        return input.isCaptured();
    }

    public void captureCursor(boolean capture) {
        if (closed) {
            return;
        }
        input.setCaptured(capture);
        glfwSetInputMode(handle, GLFW_CURSOR, capture ? GLFW_CURSOR_DISABLED : GLFW_CURSOR_NORMAL);
        if (glfwRawMouseMotionSupported()) {
            glfwSetInputMode(handle, GLFW_RAW_MOUSE_MOTION, capture ? GLFW_TRUE : GLFW_FALSE);
        }
    }

    public boolean isKeyDown(int key) {
        if (closed) {
            return false;
        }
        return glfwGetKey(handle, key) == GLFW_PRESS || input.isKeyDown(key);
    }

    public boolean shouldClose() {
        return closed || glfwWindowShouldClose(handle);
    }

    public void requestClose() {
        if (!closed) {
            glfwSetWindowShouldClose(handle, true);
        }
    }

    public void pollEvents() {
        glfwPollEvents();
        if (++metricRefreshCountdown >= 60) {
            metricRefreshCountdown = 0;
            refreshMetrics(true);
        }
        input.clearInputs();
    }

    /** 注册从 GLFW 回调和轮询调用的单个调整大小/DPI/maximize 监听器。 */
    public void setResizeListener(Runnable listener) {
        this.resizeListener = listener;
    }

    void notifyResize() {
        if (!closed && resizeListener != null) {
            resizeListener.run();
        }
    }

    /** 轮询帧缓冲区/窗口/内容规模指标并通知更改（回退路径）。 */
    public boolean refreshMetrics(boolean notify) {
        if (closed) {
            return false;
        }
        boolean changed = metrics.refresh(handle, windowMode);
        if (changed && notify) {
            notifyResize();
        }
        return changed;
    }

    public float contentScaleX() {
        return metrics.contentScaleX();
    }

    public float contentScaleY() {
        return metrics.contentScaleY();
    }

    public float contentScale() {
        return metrics.contentScale();
    }

    public boolean isMaximized() {
        return metrics.isMaximized();
    }

    public UiSettings.WindowMode windowMode() {
        return windowMode;
    }

    public int windowedWidth() {
        return metrics.windowedWidth();
    }

    public int windowedHeight() {
        return metrics.windowedHeight();
    }

    /** 设置 &gt; 视频选项和禁用原因的主要显示器信息。 */
    public UiWindowCapabilities windowCapabilities() {
        return modeController.windowCapabilities();
    }

    /** 调整窗口大小；全屏模式首先退出到窗口模式。 */
    public WindowChangeResult setWindowSize(int width, int height) {
        return modeController.setWindowSize(width, height);
    }

    /** 实时应用窗口、无边框全屏或独占全屏模式。 */
    public WindowChangeResult applyWindowMode(UiSettings.WindowMode mode, int requestedWidth,
            int requestedHeight) {
        return modeController.applyWindowMode(mode, requestedWidth, requestedHeight);
    }

    /** F11 快捷键：在窗口模式和首选全屏模式之间切换。 */
    public WindowChangeResult toggleFullscreen(int windowedResolutionWidth, int windowedResolutionHeight) {
        return modeController.toggleFullscreen(windowedResolutionWidth, windowedResolutionHeight);
    }

    public int framebufferWidth() {
        return metrics.framebufferWidth();
    }

    public int framebufferHeight() {
        return metrics.framebufferHeight();
    }

    public void setVsync(boolean vsync) {
        if (!closed) {
            glfwSwapInterval(vsync ? 1 : 0);
        }
    }

    public void swapBuffers() {
        if (!closed) {
            glfwSwapBuffers(handle);
        }
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        // 确保没有 IME 组合在窗户被破坏后幸存下来。
        ime.shutdown();
        closed = true;
        glfwDestroyWindow(handle);
        // 回调是 LWJGL 的回调注册表拥有的上行调用；放弃我们的强参考
        // 窗口销毁后，可以在不释放外部指针的情况下收集它们。
        keyCallback = null;
        mouseButtonCallback = null;
        cursorPosCallback = null;
        scrollCallback = null;
        ime.clearCallbacks();
        framebufferSizeCallback = null;
        windowSizeCallback = null;
        contentScaleCallback = null;
        maximizeCallback = null;
        windowPosCallback = null;
        resizeListener = null;
        liveWindows--;
        releaseGlfwIfUnused();
    }
}
