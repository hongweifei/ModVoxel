package dev.modvoxel.desktop.session;

import dev.modvoxel.client.ui.UiCursorShape;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.Map;

/**
 * 为 UI 主机创建缓存并应用 OS 光标形状。必须在渲染线程上调用；所有 GLFW 游标句柄都会在会话关闭期间被销毁。
 */
final class CursorManager {

    private final SessionContext ctx;
    private final Map<UiCursorShape, Long> cursors = new EnumMap<>(UiCursorShape.class);
    private UiCursorShape lastCursorShape;

    CursorManager(SessionContext ctx) {
        this.ctx = ctx;
    }

    void registerDefaultCursor() {
        long arrow = GLFW.glfwCreateStandardCursor(GLFW.GLFW_ARROW_CURSOR);
        if (arrow != 0L) {
            cursors.put(UiCursorShape.ARROW, arrow);
        }
    }

    void updateCursorShape() {
        if (ctx.window == null) {
            return;
        }
        UiCursorShape shape = ctx.uiHost == null || ctx.uiHost.topScreen() == null
                ? UiCursorShape.ARROW : ctx.uiHost.cursorShape();
        if (shape == lastCursorShape) {
            return;
        }
        lastCursorShape = shape;
        long glfw = ctx.window.handle();
        long handle = cursorHandle(shape);
        if (glfw != 0L) {
            GLFW.glfwSetCursor(glfw, handle);
        }
    }

    private long cursorHandle(UiCursorShape shape) {
        Long existing = cursors.get(shape);
        if (existing != null) {
            return existing;
        }
        int glfwShape = switch (shape) {
            case HAND -> GLFW.GLFW_POINTING_HAND_CURSOR;
            case TEXT -> GLFW.GLFW_IBEAM_CURSOR;
            case CROSSHAIR -> GLFW.GLFW_CROSSHAIR_CURSOR;
            case RESIZE_HORIZONTAL -> GLFW.GLFW_HRESIZE_CURSOR;
            case RESIZE_VERTICAL -> GLFW.GLFW_VRESIZE_CURSOR;
            case GRAB, GRABBING -> GLFW.GLFW_HAND_CURSOR;
            case NOT_ALLOWED -> GLFW.GLFW_NOT_ALLOWED_CURSOR;
            default -> GLFW.GLFW_ARROW_CURSOR;
        };
        long created = GLFW.glfwCreateStandardCursor(glfwShape);
        if (created == 0L) {
            return cursors.getOrDefault(UiCursorShape.ARROW, 0L);
        }
        cursors.put(shape, created);
        return created;
    }

    void destroyCursors() {
        for (long handle : cursors.values()) {
            if (handle != 0L) {
                GLFW.glfwDestroyCursor(handle);
            }
        }
        cursors.clear();
        lastCursorShape = null;
    }
}
